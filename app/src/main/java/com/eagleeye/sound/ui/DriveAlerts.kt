package com.eagleeye.sound.ui

import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.eagleeye.sound.data.Store
import com.eagleeye.sound.drive.DriveMonitor
import kotlinx.coroutines.delay

/** Speaks and shows the seat belt and speed reminders. The app cannot sense the belt itself. */
@Composable
fun DriveAlerts(drive: Drive, store: Store, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val monitor = remember { DriveMonitor() }
    val voice = remember { TextToSpeech(context.applicationContext) {} }
    DisposableEffect(Unit) { onDispose { voice.shutdown() } }
    val speed by rememberUpdatedState(drive.speed)
    var belt by remember { mutableStateOf(false) }

    fun say(text: String) {
        tune(voice, store.voiceName)
        voice.speak(text, TextToSpeech.QUEUE_ADD, null, text)
    }

    LaunchedEffect(Unit) {
        while (true) {
            speed?.let { kmh ->
                monitor.update(kmh, store.speedLimit, SystemClock.elapsedRealtime()).forEach {
                    when (it) {
                        DriveMonitor.Alert.SEAT_BELT -> if (store.beltReminder) {
                            belt = true
                            say("Please fasten your seat belt.")
                        }
                        DriveMonitor.Alert.SPEED -> if (store.speedVoice) {
                            say("Drive carefully. You are above ${store.speedLimit} kilometres per hour.")
                        }
                    }
                }
            }
            delay(1000)
        }
    }
    LaunchedEffect(belt) {
        if (belt) {
            delay(15_000)
            belt = false
        }
    }

    val over = (drive.speed ?: 0) > store.speedLimit
    if (over || belt) {
        Card(
            modifier.fillMaxWidth().padding(12.dp),
            colors = CardDefaults.cardColors(containerColor = EagleRed, contentColor = GlossWhite),
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (over) "Drive carefully! ${drive.speed} km/h" else "Please fasten your seat belt",
                    Modifier.weight(1f).padding(vertical = 8.dp),
                )
                if (!over) TextButton(onClick = { belt = false }) { Text("Done", color = GlossWhite) }
            }
        }
    }
}
