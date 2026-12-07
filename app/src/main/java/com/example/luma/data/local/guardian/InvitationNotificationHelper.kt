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

data class InvitationAlert(
    val id: String,
    val title: String,
    val message: String,
    val invitationType: String
)

class InvitationNotificationHelper(private val context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    fun onAcceptedGuardiansSnapshot(userId: String, guardians: List<Guardian>): InvitationAlert? {
        val notified = getNotifiedKeys()
        val seededKey = "$userId:seeded_accepted"
        if (!prefs.getBoolean(seededKey, false)) {
            guardians.forEach { guardian ->
                notified.add("$userId:accepted:${guardian.linkId}")
            }
            saveNotifiedKeys(notified)
            prefs.edit().putBoolean(seededKey, true).apply()
            return null
        }

        var latestAlert: InvitationAlert? = null
        for (guardian in guardians) {
            val key = "$userId:accepted:${guardian.linkId}"
            if (key !in notified) {
                notified.add(key)
                val alert = InvitationAlert(
                    id = key,
                    title = "Guarded Invitation Accepted",
                    message = "${guardian.fullName} accepted your invitation — you are now Guarded.",
                    invitationType = "Guarded"
                )
                postSystemNotification(key.hashCode(), alert)
                latestAlert = alert
            }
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
            NotificationManager.IMPORTANCE_DEFAULT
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
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(appContext).notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_ID = "guardian_invitations"
        const val ACTION_OPEN_GUARDIANS = "com.example.luma.ACTION_OPEN_GUARDIANS"
        private const val PREFS_NAME = "luma_invitation_notifications"
        private const val KEY_NOTIFIED_IDS = "notified_ids"
    }
}
