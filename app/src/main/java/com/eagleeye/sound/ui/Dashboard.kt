package com.eagleeye.sound.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.eagleeye.sound.ble.BleManager
import com.eagleeye.sound.ble.HubState
import com.eagleeye.sound.car.CarStyle
import com.eagleeye.sound.protocol.JblProtocol
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt

const val CARD_STATUS = "Connection"
const val CARD_TRACK = "Current track"
const val CARD_BATTERY = "Battery"
const val CARD_FIRMWARE = "Firmware"
const val CARD_CLOCK = "Clock and temperature"
const val CARD_SPEED = "Speed and trip"
val ALL_CARDS = listOf(CARD_CLOCK, CARD_SPEED, CARD_STATUS, CARD_TRACK, CARD_BATTERY, CARD_FIRMWARE)

@Composable
fun DashboardScreen(
    state: HubState,
    ble: BleManager,
    wide: Boolean,
    hidden: Set<String>,
    style: CarStyle,
    autoSpin: Boolean,
    speedLimit: Int,
    showPhoto: Boolean,
    onShowPhoto: (Boolean) -> Unit,
    onGarage: () -> Unit,
    onConnect: () -> Unit,
) {
    if (wide) {
        Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ScrollColumn(Modifier.weight(1f)) {
                CarCard(state, style, autoSpin, showPhoto, onShowPhoto, onGarage)
                DriveCards(hidden, speedLimit)
                Cards(state, hidden, onConnect)
            }
            ScrollColumn(Modifier.weight(1f)) { Controls(state, ble) }
        }
    } else {
        ScrollColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            CarCard(state, style, autoSpin, showPhoto, onShowPhoto, onGarage)
            DriveCards(hidden, speedLimit)
            Controls(state, ble)
            Cards(state, hidden, onConnect)
        }
    }
}

@Composable
private fun CarCard(
    state: HubState,
    style: CarStyle,
    autoSpin: Boolean,
    showPhoto: Boolean,
    onShowPhoto: (Boolean) -> Unit,
    onGarage: () -> Unit,
) {
    val lit = state.connected.isNotEmpty() && state.setup.lightsOn
    val photo = rememberCarPhoto()
    val modifier = Modifier.fillMaxWidth().height(210.dp)
    val image = photo.image
    var showModel by rememberSaveable { mutableStateOf(false) }
    val ownPhoto = showPhoto && image != null
    if (ownPhoto && image != null) {
        Image(image, contentDescription = "Your car photo", modifier = modifier, contentScale = ContentScale.Fit)
    } else if (!showModel) {
        RealCarView(style.plate, style.kit, modifier)
    } else {
        CarView(
            style = style,
            glow = if (lit) state.setup.color else null,
            playing = state.playing && state.connected.isNotEmpty(),
            autoSpin = autoSpin,
            freeLook = false,
            modifier = modifier,
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onGarage) { Text("Garage") }
        TextButton(onClick = {
            photo.pick()
            onShowPhoto(true)
        }) { Text(if (image == null) "Add my photo" else "Change photo") }
        TextButton(onClick = {
            showModel = if (ownPhoto) false else !showModel
            onShowPhoto(false)
        }) { Text(if (ownPhoto || showModel) "Real car" else "3D car") }
        if (image != null && !ownPhoto) {
            TextButton(onClick = { onShowPhoto(true) }) { Text("My photo") }
        }
    }
}

@Composable
fun ScrollColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Controls(state: HubState, ble: BleManager) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalIconButton(onClick = { ble.stepVolume(-1) }) {
            Icon(Icons.Filled.Remove, contentDescription = "Volume down")
        }
        VolumeDial(state.setup.volume, ble::setVolume)
        FilledTonalIconButton(onClick = { ble.stepVolume(1) }) {
            Icon(Icons.Filled.Add, contentDescription = "Volume up")
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        FilledTonalIconButton(onClick = ble::previous, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track")
        }
        FilledIconButton(onClick = ble::playPause, modifier = Modifier.size(76.dp)) {
            Icon(
                if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (state.playing) "Pause" else "Play",
                modifier = Modifier.size(40.dp),
            )
        }
        FilledTonalIconButton(onClick = ble::next, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.SkipNext, contentDescription = "Next track")
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Lights", Modifier.weight(1f))
            Switch(checked = state.setup.lightsOn, onCheckedChange = ble::setLights)
        }
    }
    if (state.connected.size == 2) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Balance")
                Slider(value = state.balance, onValueChange = ble::setBalance, valueRange = -1f..1f)
                Row {
                    Text(state.connected[0].name, Modifier.weight(1f))
                    Text(state.connected[1].name)
                }
            }
        }
    }
}

/** 270 degree dial. Drag or tap around the ring. */
@Composable
private fun VolumeDial(volume: Int, onVolume: (Int) -> Unit) {
    val change by rememberUpdatedState(onVolume)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = MaterialTheme.colorScheme.primary

    fun volumeAt(p: Offset, size: IntSize): Int {
        val degrees = atan2(p.y - size.height / 2f, p.x - size.width / 2f) * 180f / PI.toFloat()
        var sweep = (degrees - 135f + 720f) % 360f
        if (sweep > 270f) sweep = if (sweep > 315f) 0f else 270f
        return (sweep / 270f * JblProtocol.MAX_VOLUME).roundToInt()
    }

    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Volume $volume of ${JblProtocol.MAX_VOLUME}" }
                .pointerInput(Unit) { detectTapGestures { change(volumeAt(it, size)) } }
                .pointerInput(Unit) {
                    detectDragGestures { event, _ ->
                        event.consume()
                        change(volumeAt(event.position, size))
                    }
                },
        ) {
            val stroke = Stroke(18.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val arc = size.copy(width = size.width - stroke.width, height = size.height - stroke.width)
            drawArc(track, 135f, 270f, false, Offset(inset, inset), arc, style = stroke)
            val sweep = 270f * volume / JblProtocol.MAX_VOLUME
            val color: Color = if (volume > 26) EagleRed else fill
            drawArc(color, 135f, sweep, false, Offset(inset, inset), arc, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$volume", style = MaterialTheme.typography.displayLarge)
            Text("VOLUME", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Cards(state: HubState, hidden: Set<String>, onConnect: () -> Unit) {
    val speakers = state.speakers
    if (CARD_STATUS !in hidden) {
        val text = if (speakers.isEmpty()) "Not connected. Tap to find your speaker."
        else speakers.joinToString("\n") { "${it.status.name ?: it.name}: ${it.state.name.lowercase()}" }
        InfoCard(CARD_STATUS, text, onConnect)
    }
    if (CARD_TRACK !in hidden) {
        val status = state.connected.firstOrNull()?.status
        val track = listOfNotNull(status?.track, status?.artist).joinToString(" • ")
        InfoCard(CARD_TRACK, track.ifEmpty { "Not reported by the speaker" })
    }
    if (CARD_BATTERY !in hidden) {
        val text = state.connected.joinToString("\n") {
            val s = it.status
            val value = when {
                s.onMains -> "On mains power"
                s.battery != null -> "${s.battery}%" + if (s.charging) " (charging)" else ""
                else -> "Not reported"
            }
            "${it.name}: $value"
        }
        InfoCard(CARD_BATTERY, text.ifEmpty { "Not connected" })
    }
    if (CARD_FIRMWARE !in hidden) {
        val text = state.connected.joinToString("\n") { "${it.name}: ${it.status.firmware ?: "Not reported"}" }
        InfoCard(CARD_FIRMWARE, text.ifEmpty { "Not connected" })
    }
}

@Composable
private fun InfoCard(title: String, text: String, onClick: (() -> Unit)? = null) {
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(16.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = Steel)
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (onClick == null) Card(Modifier.fillMaxWidth(), content = body)
    else Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), content = body)
}
