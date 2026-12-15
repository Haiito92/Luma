package com.example.luma.data.local.guardian

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.luma.MainActivity
import com.example.luma.R
import java.util.concurrent.ConcurrentHashMap

internal fun detectRemovedLinks(
    previous: Map<String, String>,
    current: Map<String, String>,
    locallyRemovedLinkIds: Set<String>
): List<Pair<String, String>> =
    previous.entries
        .filter { (linkId, _) -> linkId !in current && linkId !in locallyRemovedLinkIds }
        .map { it.key to it.value }

data class InvitationAlert(
    val id: String,
    val title: String,
    val message: String,
    val invitationType: String
)

class InvitationNotificationHelper(private val context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val locallyRemovedLinkIds = ConcurrentHashMap.newKeySet<String>()

    init {
        createNotificationChannel()
    }

    fun onPendingRequestsSnapshot(userId: String, requests: List<GuardianRequest>): InvitationAlert? {
        val notified = getNotifiedKeys()
        var latestAlert: InvitationAlert? = null

        for (request in requests) {
            val key = "$userId:pending:${request.linkId}"
            if (key !in notified) {
                notified.add(key)
                val alert = InvitationAlert(
                    id = key,
                    title = "New Guardian Invitation",
                    message = "${request.walkerFullName} invited you to become their Guardian.",
                    invitationType = "Guardian"
                )
                postSystemNotification(key.hashCode(), alert)
                latestAlert = alert
            }
        }

        saveNotifiedKeys(notified)
        return latestAlert
    }

    fun markLinkRemovedLocally(linkId: String) {
        locallyRemovedLinkIds.add(linkId)
    }

    fun unmarkLinkRemovedLocally(linkId: String) {
        locallyRemovedLinkIds.remove(linkId)
    }

    fun onAcceptedGuardedSnapshot(userId: String, guarded: List<Guarded>): InvitationAlert? {
        val snapshotKey = "$userId:guarded:accepted_links"
        val seededKey = "$userId:guarded:seeded_accepted_links"
        val current = guarded.associate { it.linkId to it.fullName }

        if (!prefs.getBoolean(seededKey, false)) {
            prefs.edit()
                .putStringSet(snapshotKey, current.map { "${it.key}|${it.value}" }.toSet())
                .putBoolean(seededKey, true)
                .apply()
            return null
        }

        val previous = prefs.getStringSet(snapshotKey, emptySet()).orEmpty().mapNotNull { entry ->
            val split = entry.split('|', limit = 2)
            if (split.size == 2) split[0] to split[1] else null
        }.toMap()

        prefs.edit()
            .putStringSet(snapshotKey, current.map { "${it.key}|${it.value}" }.toSet())
            .apply()

        val removedByOther = detectRemovedLinks(previous, current, locallyRemovedLinkIds)
        val disappearedLinkIds = previous.keys - current.keys
        locallyRemovedLinkIds.removeAll(disappearedLinkIds)

        if (removedByOther.isEmpty()) return null

        val notified = getNotifiedKeys()
        var latestAlert: InvitationAlert? = null

        for ((linkId, walkerName) in removedByOther) {
            notified.remove("$userId:pending:$linkId")
            val displayName = walkerName.ifBlank { "A user" }
            val alert = InvitationAlert(
                id = "$userId:removed:$linkId:${System.currentTimeMillis()}",
                title = "Removed as Guardian",
                message = "$displayName removed you from their guardians.",
                invitationType = "Guardian"
            )
            postSystemNotification(alert.id.hashCode(), alert)
            latestAlert = alert
        }

        saveNotifiedKeys(notified)
        return latestAlert
    }

    private fun getNotifiedKeys(): MutableSet<String> =
        prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()

    private fun saveNotifiedKeys(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_NOTIFIED_IDS, HashSet(keys)).apply()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Guardian Invitations",
            NotificationManager.IMPORTANCE_HIGH
        )
        appContext.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun postSystemNotification(notificationId: Int, alert: InvitationAlert) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = ACTION_OPEN_GUARDIANS
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(alert.title)
            .setContentText(alert.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(appContext).notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_ID = "guardian_invitations_high"
        const val ACTION_OPEN_GUARDIANS = "com.example.luma.ACTION_OPEN_GUARDIANS"
        private const val PREFS_NAME = "luma_invitation_notifications"
        private const val KEY_NOTIFIED_IDS = "notified_ids"
    }
}
