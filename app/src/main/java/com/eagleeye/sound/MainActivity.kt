package com.eagleeye.sound

import android.Manifest
import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import com.eagleeye.sound.ui.WelcomeScreen
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.eagleeye.sound.drive.DriveService
import com.eagleeye.sound.media.MusicPlayer
import com.eagleeye.sound.ui.AppRoot
import com.eagleeye.sound.ui.StartScreen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var welcome by mutableStateOf(false)
    private var leftAt = 0L

    /** Stops everything the app is running and closes it. */
    fun turnOff() {
        val app = application as EagleApp
        app.store.paused = true
        DriveService.stop(this)
        MusicPlayer.release()
        app.ble.stopScan()
        app.ble.state.value.speakers.map { it.address }.forEach(app.ble::disconnect)
        finishAndRemoveTask()
    }

    fun showWelcome() {
        welcome = true
    }

    override fun onStart() {
        super.onStart()
        val away = SystemClock.elapsedRealtime() - leftAt
        if (leftAt != 0L && away > 10 * 60_000L && (application as EagleApp).store.greeting) welcome = true
    }

    override fun onStop() {
        leftAt = SystemClock.elapsedRealtime()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_WELCOME, false)) welcome = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EagleApp
        app.store.paused = false
        applyKeepScreenOn(app.store.keepScreenOn)
        if (savedInstanceState == null) welcome = app.store.greeting
        setContent {
            var started by rememberSaveable { mutableStateOf(app.store.setupDone) }
            if (!started) {
                StartScreen(app.store) {
                    app.store.setupDone = true
                    welcome = app.store.greeting
                    started = true
                }
            } else {
                Box {
                    AppRoot(
                        ble = app.ble,
                        store = app.store,
                        permissions = app.ble.requiredPermissions() +
                            if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS)
                            else emptyArray(),
                        onKeepScreenOn = ::applyKeepScreenOn,
                    )
                    if (welcome) WelcomeScreen(app.store) { welcome = false }
                }
            }
        }
    }

    private fun applyKeepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        const val EXTRA_WELCOME = "welcome"
    }
}
