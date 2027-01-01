package com.eagleeye.sound.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.eagleeye.sound.data.Store
import com.eagleeye.sound.drive.DriveService
import com.eagleeye.sound.drive.DriveState

/** Starts the reminder service and shows its warnings on screen. */
@Composable
fun DriveAlerts(drive: Drive, store: Store, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(drive.granted) {
        if (drive.granted && (store.beltReminder || store.speedVoice)) DriveService.start(context)
    }

    val over = (drive.speed ?: 0) > store.speedLimit
    val belt = DriveState.beltPending
    if (over || belt) {
        Card(
            modifier.fillMaxWidth().padding(12.dp),
            colors = CardDefaults.cardColors(containerColor = EagleRed, contentColor = GlossWhite),
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    listOfNotNull(
                        if (belt) "Please fasten your seat belt" else null,
                        if (over) "Drive carefully! ${drive.speed} km/h" else null,
                    ).joinToString("  \u2022  "),
                    Modifier.weight(1f).padding(vertical = 8.dp),
                )
                if (belt) {
                    Button(
                        onClick = DriveState::confirmBelt,
                        colors = ButtonDefaults.buttonColors(containerColor = GlossWhite, contentColor = DeepBlack),
                    ) { Text("Belt is on") }
                }
            }
        }
    }
}
