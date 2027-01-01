package com.eagleeye.sound.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.eagleeye.sound.MainActivity

@Composable
fun TurnOffDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Turn off Eagle Eye?") },
        text = {
            Text(
                "Seat belt and speed reminders, music from this app and the speaker connection will stop. " +
                    "It stays off until you open the app again.",
            )
        },
        confirmButton = { TextButton(onClick = { (context as? MainActivity)?.turnOff() }) { Text("Turn off") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}
