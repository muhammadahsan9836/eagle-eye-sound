@file:OptIn(ExperimentalLayoutApi::class)

package com.eagleeye.sound.ui

import com.eagleeye.sound.drive.DriveService
import android.net.Uri
import com.eagleeye.sound.car.CarStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ColumnScope
import android.provider.Settings
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eagleeye.sound.ble.BleManager
import com.eagleeye.sound.ble.HubState
import com.eagleeye.sound.ble.LinkState
import com.eagleeye.sound.data.DjSound
import com.eagleeye.sound.data.EqPreset
import com.eagleeye.sound.data.LightPattern
import com.eagleeye.sound.data.Preset
import com.eagleeye.sound.data.SCENES
import com.eagleeye.sound.data.Store

fun rgb(value: Int) = Color(0xFF000000.toInt() or value)

private val page = Modifier.fillMaxSize().padding(horizontal = 16.dp)

@Composable
private fun Title(text: String) {
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun <T> Choices(items: List<T>, selected: T?, label: (T) -> String, onPick: (T) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach {
            FilterChip(selected = it == selected, onClick = { onPick(it) }, label = { Text(label(it)) })
        }
    }
}

@Composable
fun ConnectScreen(state: HubState, ble: BleManager, onScan: () -> Unit) {
    ScrollColumn(page) {
        Title("Speakers")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onScan, enabled = !state.scanning) { Text(if (state.scanning) "Scanning…" else "Scan") }
            OutlinedButton(onClick = ble::reconnect) { Text("Reconnect") }
        }
        if (state.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.speakers.forEach { speaker ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(speaker.status.name ?: speaker.name, style = MaterialTheme.typography.titleMedium)
                    Text(speaker.error ?: speaker.state.name.lowercase())
                    Row {
                        if (speaker.state == LinkState.FAILED) {
                            TextButton(onClick = { ble.connect(speaker.address, speaker.name) }) { Text("Try again") }
                        }
                        TextButton(onClick = { ble.disconnect(speaker.address) }) { Text("Disconnect") }
                    }
                }
            }
        }
        val others = state.found.filter { found -> state.speakers.none { it.address == found.address } }
        others.forEach { found ->
            Card(onClick = { ble.connect(found.address, found.name) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(found.name, style = MaterialTheme.typography.titleMedium)
                    Text("${found.address}   signal ${found.signal} dBm   tap to connect")
                }
            }
        }
        if (state.connected.size == 2) {
            Title("Stereo")
            Text("Works only for two speakers that were paired in stereo once with the official app.")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { ble.stereo(true) }) { Text("Link stereo") }
                OutlinedButton(onClick = { ble.stereo(false) }) { Text("Unlink") }
            }
        }
        Text("Nothing found? Close the official JBL app, then turn the speaker off and on.")
    }
}

@Composable
fun SoundScreen(state: HubState, ble: BleManager, store: Store) {
    var limit by remember { mutableStateOf(store.maxVolume) }
    ScrollColumn(page) {
        Title("Sleep timer")
        Choices(listOf(0, 15, 30, 60), state.sleepMinutes.takeIf { it in listOf(0, 15, 30, 60) }, {
            if (it == 0) "Off" else "$it min"
        }, ble::setSleepTimer)
        if (state.sleepMinutes > 0) Text("Music pauses in ${state.sleepMinutes} min")
        Title("Volume limit: $limit")
        Slider(
            value = limit.toFloat(),
            onValueChange = { limit = it.toInt().coerceAtLeast(1); ble.setMaxVolume(limit) },
            valueRange = 1f..32f,
        )
        Title("Bass boost")
        Choices(listOf(0, 1, 2), state.setup.bass, { if (it == 0) "Off" else "Level $it" }, ble::setBass)
        Title("Equalizer")
        Choices(EqPreset.entries, state.setup.eq, { it.label }, ble::setEq)
        Title("DJ sound effects")
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DjSound.entries.forEach {
                OutlinedButton(onClick = { ble.playSound(it) }) { Text(it.label) }
            }
        }
    }
}

private val COLORS = listOf(
    "White" to 0xFFFFFF, "Red" to 0xFF1744, "Orange" to 0xFF9100, "Yellow" to 0xFFEA00,
    "Green" to 0x00E676, "Cyan" to 0x00E5FF, "Blue" to 0x2962FF, "Purple" to 0xAA00FF,
)

@Composable
fun LightsScreen(state: HubState, ble: BleManager) {
    ScrollColumn(page) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Light show", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Switch(checked = state.setup.lightsOn, onCheckedChange = ble::setLights)
        }
        Title("Pattern")
        Choices(LightPattern.entries, state.setup.pattern, { it.label }, ble::setPattern)
        Title("Colour")
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            COLORS.forEach { (name, value) ->
                val ring = if (state.setup.color == value) EagleRed else Steel
                Box(
                    Modifier
                        .padding(vertical = 6.dp)
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(rgb(value))
                        .border(if (state.setup.color == value) 4.dp else 1.dp, ring, CircleShape)
                        .semantics { contentDescription = name }
                        .clickable { ble.setColor(value) },
                )
            }
        }
    }
}

@Composable
fun ScenesScreen(state: HubState, ble: BleManager, store: Store) {
    var presets by remember { mutableStateOf(store.presets) }
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    ScrollColumn(page) {
        Title("Scenes")
        SCENES.forEach { scene ->
            Card(onClick = { ble.apply(scene.setup) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(scene.name, style = MaterialTheme.typography.titleMedium)
                    Text("Volume ${scene.setup.volume} • ${scene.setup.eq.label} • ${if (scene.setup.lightsOn) scene.setup.pattern.label else "Lights off"}")
                }
            }
        }
        Title("My presets")
        presets.forEach { preset ->
            Card(onClick = { ble.apply(preset.setup) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(preset.name, Modifier.weight(1f))
                    TextButton(onClick = {
                        presets = presets - preset
                        store.presets = presets
                    }) { Text("Delete") }
                }
            }
        }
        Button(onClick = { name = ""; naming = true }) { Text("Save current settings") }
    }

    if (naming) {
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text("Name your preset") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(30) }, singleLine = true) },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        presets = presets.filter { it.name != name.trim() } + Preset(name.trim(), state.setup)
                        store.presets = presets
                        naming = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private val SECTIONS = listOf("Welcome", "Driving", "Map and music", "Car", "Tiles", "Look", "Access", "About")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    store: Store,
    wide: Boolean,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    hidden: Set<String>,
    onHidden: (Set<String>) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
) {
    var section by rememberSaveable { mutableStateOf(SECTIONS.first()) }
    val chips: @Composable () -> Unit = {
        SECTIONS.forEach { FilterChip(section == it, { section = it }, { Text(it) }) }
    }
    val body: @Composable ColumnScope.() -> Unit = {
        var off by remember { mutableStateOf(false) }
        FilledTonalButton(onClick = { off = true }) { Text("Turn off Eagle Eye") }
        if (off) TurnOffDialog { off = false }
        Title(section)
        when (section) {
            "Welcome" -> WelcomeSettings(store)
            "Driving" -> {
                val context = LocalContext.current
                var belt by remember { mutableStateOf(store.beltReminder) }
                Toggle("Remind me to fasten my seat belt", belt) {
                    belt = it
                    store.beltReminder = it
                    if (it) DriveService.start(context)
                }
                var warn by remember { mutableStateOf(store.speedVoice) }
                Toggle("Say \"drive carefully\" when too fast", warn) {
                    warn = it
                    store.speedVoice = it
                    if (it) DriveService.start(context)
                }
                var limit by remember { mutableStateOf(store.speedLimit) }
                Text("Speed warning above $limit km/h, repeated every 90 seconds", Modifier.fillMaxWidth())
                Slider(
                    value = limit.toFloat(),
                    onValueChange = { limit = it.toInt(); store.speedLimit = limit },
                    valueRange = 40f..160f,
                )
            }
            "Map and music" -> {
                val context = LocalContext.current
                var online by remember { mutableStateOf(store.online) }
                Toggle("Live map and outside temperature (internet)", online) {
                    online = it
                    store.online = it
                }
                Text("When on, your position is sent to OpenStreetMap (map) and Open-Meteo (weather).", Modifier.fillMaxWidth(), color = Steel)
                FilledTonalButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                }) { Text("Allow song names from other apps") }
            }
            "Car" -> {
                var style by remember { mutableStateOf(store.carStyle) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("My car" to CarStyle.STOCK, "Mild kit" to CarStyle.MILD, "Sport kit" to CarStyle.SPORT).forEach { (label, kit) ->
                        FilterChip(style.kit == kit, { style = style.copy(kit = kit); store.carStyle = style }, { Text(label) })
                    }
                }
                RealCarView(style.kit, Modifier.fillMaxWidth().height(200.dp))
            }
            "Tiles" -> {
                Text("Choose what the home screen shows.", Modifier.fillMaxWidth())
                listOf("Map", "Music", "Info bar").forEach { tile ->
                    Toggle(tile, tile !in hidden) { show -> onHidden(if (show) hidden - tile else hidden + tile) }
                }
            }
            "Access" -> {
                val context = LocalContext.current
                fun launch(action: String, own: Boolean) {
                    runCatching {
                        context.startActivity(
                            Intent(action).apply { if (own) data = Uri.parse("package:" + context.packageName) },
                        )
                    }
                }
                Text("Check these if something does not work.", Modifier.fillMaxWidth())
                FilledTonalButton(onClick = { launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true) }) {
                    Text("Location, Bluetooth, music, microphone")
                }
                FilledTonalButton(onClick = { launch(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, false) }) {
                    Text("Song names from other apps")
                }
                FilledTonalButton(onClick = { launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true) }) {
                    Text("Open by itself (display over apps)")
                }
                FilledTonalButton(onClick = { launch("com.android.settings.TTS_SETTINGS", false) }) {
                    Text("Voice (text to speech)")
                }
            }
            "Look" -> {
                var keepOn by remember { mutableStateOf(store.keepScreenOn) }
                var auto by remember { mutableStateOf(store.autoReconnect) }
                Toggle("Dark theme", dark, onDark)
                Toggle("Keep screen on (car mount)", keepOn) {
                    keepOn = it
                    store.keepScreenOn = it
                    onKeepScreenOn(it)
                }
                Toggle("Reconnect the speaker when the app opens", auto) {
                    auto = it
                    store.autoReconnect = it
                }
            }
            else -> {
                Text("Eagle Eye Sound 1.0, inspired by the white 2005 Civic.")
                Text("No analytics. Internet is used only for the live map and weather, and only if you turn them on.")
                Text("Map: \u00A9 OpenStreetMap contributors. Weather: Open-Meteo.com.")
                Text("Unofficial app. Not made or endorsed by JBL, Harman or Honda.")
            }
        }
    }

    if (wide) {
        Row(page, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.width(160.dp).verticalScroll(rememberScrollState())) { chips() }
            ScrollColumn(Modifier.weight(1f), body)
        }
    } else {
        ScrollColumn(page) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
            body()
        }
    }
}
