package com.example.luma.data.local.walk

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.example.luma.data.LumaApplication
import com.example.luma.MainActivity
import com.example.luma.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class WalkService : Service() {

    private val walkRepository by lazy { (application as LumaApplication).container.walkRepository }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var stopService: Job? = null
    private var observeWalk: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when(intent?.action){
            WALK_ACTION_SOS -> {
                serviceScope.launch {
                    val result = walkRepository.sendSos()

                    if (result == SendSosResult.Success ||
                        result == SendSosResult.AlreadySent
                    ) {
                        updateNotification()
                    }
                }
            }
            WALK_ACTION_DISMISS_NOTIFICATION -> {
                if (walkRepository.walkActive.value) {
                    startForeground()
                }
            }
            WALK_ACTION_UPDATE_NOTIFICATION -> {
                if (walkRepository.walkActive.value) {
                    updateNotification()
                }
            }
            else -> { // Start
                startForeground()
            }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createChannel(){
        val channel = NotificationChannel(CHANNEL_ID, "Walks", NotificationManager.IMPORTANCE_LOW)
            .apply { lockscreenVisibility = Notification.VISIBILITY_PUBLIC }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {

        val sosActive = walkRepository.activeWalk.value?.sosActive == true

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Walk in progress")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .setDeleteIntent(servicePendingIntent(WALK_ACTION_DISMISS_NOTIFICATION,4))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "Cancel", cancelWalkPendingIntent())
            .addAction(0, "Finish", finishWalkPendingIntent())

        if (sosActive) {
            builder.addAction(
                0,
                "Cancel SOS",
                cancelSosPendingIntent()
            )
        } else {
            builder.addAction(
                0,
                "SOS",
                servicePendingIntent(WALK_ACTION_SOS, 3)
            )
        }

        return builder.build()
    }

    private fun updateNotification(){
        NotificationManagerCompat.from(this)
            .notify(NOTIFICATION_ID, buildNotification())
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, WalkService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,                      // must differ per action
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun cancelSosPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = WALK_ACTION_CANCEL_SOS
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        return PendingIntent.getActivity(
            this, 5, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancelWalkPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = WALK_ACTION_CANCEL_WALK
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        return PendingIntent.getActivity(
            this, 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun finishWalkPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = WALK_ACTION_FINISH_WALK
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        return PendingIntent.getActivity(
            this, 2, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE
    )

    private fun startForeground(){
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        )

        observeWalk?.cancel()

        observeWalk = serviceScope.launch {
            walkRepository.activeWalk
                .map { it?.sosActive }
                .distinctUntilChanged()
                .collect {
                    if (walkRepository.walkActive.value) {
                        updateNotification()
                    }
                }
        }

        stopService?.cancel()
        stopService = serviceScope.launch {
            walkRepository.walkActive.first{ !it }

            stopForeground()
        }
    }

    private fun stopForeground(){

        ServiceCompat.stopForeground(this@WalkService, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object{
        private const val CHANNEL_ID = "walk"
        private const val NOTIFICATION_ID = 1

        const val WALK_ACTION_CANCEL_WALK = "com.example.luma.WALK_ACTION_CANCEL_WALK"
        const val WALK_ACTION_FINISH_WALK = "com.example.luma.WALK_ACTION_FINISH_WALK"
        const val WALK_ACTION_SOS = "com.example.luma.WALK_ACTION_SOS"
        const val WALK_ACTION_DISMISS_NOTIFICATION = "com.example.luma.WALK_ACTION_DISMISS_NOTIFICATION"
        const val WALK_ACTION_CANCEL_SOS = "com.example.luma.WALK_ACTION_CANCEL_SOS"
        const val WALK_ACTION_UPDATE_NOTIFICATION = "com.example.luma.WALK_ACTION_UPDATE_NOTIFICATION"
    }
}