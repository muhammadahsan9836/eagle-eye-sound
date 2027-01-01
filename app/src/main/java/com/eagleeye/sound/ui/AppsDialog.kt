package com.eagleeye.sound.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Opens any other app on the phone without leaving the car screen to look for it. */
@Composable
fun AppsDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState(emptyList<Pair<String, String>>()) {
        value = withContext(Dispatchers.IO) {
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            context.packageManager.queryIntentActivities(main, 0)
                .map { it.loadLabel(context.packageManager).toString() to it.activityInfo.packageName }
                .filter { it.second != context.packageName }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Apps") },
        text = {
            LazyColumn {
                items(apps) { (label, name) ->
                    Text(
                        label,
                        Modifier.fillMaxWidth().clickable {
                            runCatching { context.packageManager.getLaunchIntentForPackage(name)?.let { context.startActivity(it) } }
                            onClose()
                        }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}
