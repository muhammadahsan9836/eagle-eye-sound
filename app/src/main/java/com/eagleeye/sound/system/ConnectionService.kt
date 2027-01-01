package com.eagleeye.sound.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.eagleeye.sound.EagleApp
import com.eagleeye.sound.MainActivity
import com.eagleeye.sound.R
import com.eagleeye.sound.ble.HubState

/** Keeps the app alive (and the heartbeat running) while a speaker is connected. */
class ConnectionService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Speaker connection", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_eagle)
            .setContentTitle("Eagle Eye Sound")
            .setContentText("Speaker connected")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else {
                startForeground(1, notification)
            }
        }.isSuccess
        running = started
        if (!started || (application as EagleApp).ble.state.value.connected.isEmpty()) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "connection"
        private var running = false

        fun sync(context: Context, state: HubState) {
            val intent = Intent(context, ConnectionService::class.java)
            if (state.connected.isNotEmpty() && !running) {
                // Android may refuse this from the background; the app still works in the foreground.
                runCatching { context.startForegroundService(intent) }
            } else if (state.connected.isEmpty() && running) {
                context.stopService(intent)
            }
        }
    }
}
