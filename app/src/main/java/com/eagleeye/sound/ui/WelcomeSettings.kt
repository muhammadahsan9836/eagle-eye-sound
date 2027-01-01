package com.eagleeye.sound.ui

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.eagleeye.sound.MainActivity
import com.eagleeye.sound.data.Store
import java.io.File

private fun copy(context: Context, uri: Uri, to: File) {
    runCatching {
        context.contentResolver.openInputStream(uri)!!.use { input -> to.outputStream().use { input.copyTo(it) } }
    }.onSuccess { Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show() }
        .onFailure { Toast.makeText(context, "Could not read that file", Toast.LENGTH_SHORT).show() }
}

@Composable
private fun Option(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@SuppressLint("MissingPermission")
@Composable
fun WelcomeSettings(store: Store) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(store.greeting) }
    var name by remember { mutableStateOf(store.driverName) }
    var text by remember { mutableStateOf(store.welcomeText) }
    var withCar by remember { mutableStateOf(store.startWithCar) }
    var carName by remember { mutableStateOf(store.carDeviceName) }
    var devices by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var voiceIndex by remember { mutableIntStateOf(-1) }
    var startSound by remember { mutableStateOf(store.startSound) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }

    fun startRecording() {
        @Suppress("DEPRECATION")
        val next = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        runCatching {
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setOutputFile(welcomeAudioFile(context).path)
            next.prepare()
            next.start()
        }.onSuccess { recorder = next }
            .onFailure {
                next.release()
                Toast.makeText(context, "Could not start recording", Toast.LENGTH_SHORT).show()
            }
    }
    fun stopRecording() {
        recorder?.let { active ->
            // stop() throws if almost nothing was recorded.
            runCatching { active.stop() }.onFailure { welcomeAudioFile(context).delete() }
            active.release()
        }
        recorder = null
    }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) startRecording()
    }
    DisposableEffect(Unit) { onDispose { stopRecording() } }

    val voice = remember { TextToSpeech(context.applicationContext) {} }
    DisposableEffect(Unit) { onDispose { voice.shutdown() } }

    val badge = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copy(context, uri, badgeFile(context))
    }
    val audio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copy(context, uri, welcomeAudioFile(context))
    }

    fun pairedDevices() {
        val bluetooth = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        devices = runCatching {
            bluetooth.adapter?.bondedDevices.orEmpty().map { (it.name ?: it.address) to it.address }
        }.getOrDefault(emptyList())
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) pairedDevices()
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Option("Welcome show when the app opens", on) { on = it; store.greeting = it }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(30); store.driverName = name },
            label = { Text("Your name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(300); store.welcomeText = text },
            label = { Text("Welcome lines ({greeting} and {name} are filled in)") },
            modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(onClick = {
            val voices = offlineVoices(voice)
            if (voices.isNotEmpty()) {
                if (voiceIndex < 0) voiceIndex = voices.indexOfFirst { it.name == store.voiceName }
                voiceIndex = (voiceIndex + 1) % voices.size
                store.voiceName = voices[voiceIndex].name
            }
            tune(voice, store.voiceName)
            voice.speak("Welcome ${store.driverName}. Your journey begins.", TextToSpeech.QUEUE_FLUSH, null, "try")
        }) { Text("Try next voice") }
        Row {
            TextButton(onClick = {
                runCatching { badge.launch(arrayOf("image/*")) }
                    .onFailure { Toast.makeText(context, "This device has no file picker", Toast.LENGTH_LONG).show() }
            }) { Text("Choose badge picture") }
            TextButton(onClick = { badgeFile(context).delete() }) { Text("Remove") }
        }
        Text("Start-up sound")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            START_SOUNDS.forEach { choice ->
                FilterChip(startSound == choice, {
                    startSound = choice
                    store.startSound = choice
                    startSoundId(choice)?.let { id ->
                        MediaPlayer.create(context, id)?.apply { setOnCompletionListener { it.release() }; start() }
                    }
                }, { Text(choice) })
            }
        }
        FilledTonalButton(onClick = {
            if (recorder != null) {
                stopRecording()
            } else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startRecording()
            } else {
                microphone.launch(Manifest.permission.RECORD_AUDIO)
            }
        }) { Text(if (recorder == null) "Record my own welcome" else "Stop and save") }
        Row {
            TextButton(onClick = {
                runCatching { audio.launch(arrayOf("audio/*")) }
                    .onFailure { Toast.makeText(context, "This device has no file picker", Toast.LENGTH_LONG).show() }
            }) { Text("Use my own welcome audio") }
            TextButton(onClick = { welcomeAudioFile(context).delete() }) { Text("Remove") }
        }
        Option("Open by itself when the car starts", withCar) { wanted ->
            withCar = wanted
            store.startWithCar = wanted
            if (wanted && !Settings.canDrawOverlays(context)) {
                Toast.makeText(context, "Allow 'Display over other apps' for Eagle Eye", Toast.LENGTH_LONG).show()
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName)),
                    )
                }
            }
        }
        if (withCar) {
            TextButton(onClick = {
                if (Build.VERSION.SDK_INT >= 31 &&
                    context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                ) permission.launch(Manifest.permission.BLUETOOTH_CONNECT) else pairedDevices()
            }) { Text("Car Bluetooth: " + carName.ifEmpty { "choose" }) }
        }
        FilledTonalButton(onClick = { (context as? MainActivity)?.showWelcome() }) { Text("Play welcome now") }
    }

    devices?.let { list ->
        AlertDialog(
            onDismissRequest = { devices = null },
            title = { Text("Your car's Bluetooth") },
            text = {
                Column {
                    if (list.isEmpty()) Text("Pair your phone with the car stereo first.")
                    list.forEach { (label, address) ->
                        TextButton(onClick = {
                            store.carDevice = address
                            store.carDeviceName = label
                            carName = label
                            devices = null
                        }) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { devices = null }) { Text("Close") } },
        )
    }
}
