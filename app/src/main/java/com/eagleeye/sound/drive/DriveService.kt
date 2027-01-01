package com.eagleeye.sound.drive

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.eagleeye.sound.MainActivity
import com.eagleeye.sound.R
import com.eagleeye.sound.data.Store
import com.eagleeye.sound.ui.tune
import kotlin.math.roundToInt

/** What the screen shows about the reminders. */
object DriveState {
    var beltPending by mutableStateOf(false)
    val monitor = DriveMonitor()

    fun confirmBelt() {
        monitor.confirmBelt()
        beltPending = false
    }
}

class DriveService : Service(), LocationListener {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private var voice: TextToSpeech? = null
    private var voiceReady = false
    private var speed: Int? = null
    private var fixedAt = 0L
    private var listening = false

    private val tick = object : Runnable {
        override fun run() {
            if (!store.beltReminder && !store.speedVoice) {
                stopSelf()
                return
            }
            val now = SystemClock.elapsedRealtime()
            // An old reading says nothing about whether the car is moving now.
            speed?.takeIf { now - fixedAt < 5000 }?.let { kmh ->
                DriveState.monitor.update(kmh, store.speedLimit, now).forEach {
                    when (it) {
                        DriveMonitor.Alert.SEAT_BELT ->
                            if (store.beltReminder) say("Please fasten your seat belt.")
                        DriveMonitor.Alert.SPEED ->
                            if (store.speedVoice) say("Drive carefully. You are above ${store.speedLimit} kilometres per hour.")
                    }
                }
                DriveState.beltPending = store.beltReminder && DriveState.monitor.beltPending
            }
            handler.postDelayed(this, 1000)
        }
    }

    private fun say(text: String) {
        val engine = voice
        if (engine != null && voiceReady) {
            tune(engine, store.voiceName)
            engine.speak(text, TextToSpeech.QUEUE_ADD, null, text)
        } else {
            // Some car screens have no voice installed, so at least beep.
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
                tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 600)
                handler.postDelayed({ tone.release() }, 800)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        voice = TextToSpeech(applicationContext) { voiceReady = it == TextToSpeech.SUCCESS }
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val allowed = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (intent?.action == STOP || !allowed) {
            stopSelf()
            return START_NOT_STICKY
        }
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(ID, notification())
            }
        }.isSuccess
        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!listening) {
            val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            if (LocationManager.GPS_PROVIDER in manager.allProviders) {
                manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this)
                listening = true
            }
            handler.post(tick)
        }
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Driving reminders", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, DriveService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_eagle)
            .setContentTitle("Seat belt and speed reminders are on")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .setOngoing(true)
            .build()
    }

    override fun onLocationChanged(location: Location) {
        speed = if (location.hasSpeed()) (location.speed * 3.6f).roundToInt() else 0
        fixedAt = SystemClock.elapsedRealtime()
    }

    @Deprecated("Needed below Android 10")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) {
        speed = null
    }

    override fun onTaskRemoved(rootIntent: Intent?) = stopSelf()

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        (getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(this)
        voice?.shutdown()
        DriveState.beltPending = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "drive"
        private const val ID = 7
        private const val STOP = "stop"

        fun stop(context: Context) {
            context.stopService(Intent(context, DriveService::class.java))
        }

        fun start(context: Context) {
            // Starting the service without location access would crash the app.
            if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
            runCatching { context.startForegroundService(Intent(context, DriveService::class.java)) }
        }
    }
}
