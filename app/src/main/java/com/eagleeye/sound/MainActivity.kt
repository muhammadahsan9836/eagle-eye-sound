package com.eagleeye.sound

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.eagleeye.sound.ui.AppRoot
import com.eagleeye.sound.ui.StartScreen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var voice: TextToSpeech? = null

    /** Greets the driver with the phone's own offline voice. */
    private fun greet(name: String) {
        voice = TextToSpeech(applicationContext) { result ->
            if (result == TextToSpeech.SUCCESS) {
                voice?.speak("Welcome $name. Eagle eye is ready.", TextToSpeech.QUEUE_FLUSH, null, "hello")
            }
        }
    }

    override fun onDestroy() {
        voice?.shutdown()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EagleApp
        applyKeepScreenOn(app.store.keepScreenOn)
        setContent {
            var started by rememberSaveable { mutableStateOf(false) }
            if (!started) {
                StartScreen(app.store) { name ->
                    if (app.store.greeting) greet(name)
                    started = true
                }
            } else AppRoot(
                ble = app.ble,
                store = app.store,
                permissions = app.ble.requiredPermissions() +
                    if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS)
                    else emptyArray(),
                onKeepScreenOn = ::applyKeepScreenOn,
            )
        }
    }

    private fun applyKeepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
