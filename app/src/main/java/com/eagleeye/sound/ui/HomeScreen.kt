package com.eagleeye.sound.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eagleeye.sound.ble.BleManager
import com.eagleeye.sound.ble.HubState
import com.eagleeye.sound.car.CarStyle
import com.eagleeye.sound.data.Store
import com.eagleeye.sound.protocol.JblProtocol
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.roundToInt

private val Stage = Color(0xFF10131A)
private val Panel = Color(0xFF1A1E28)
private val Soft = Color(0xFF9AA2AE)
private val PanelShape = RoundedCornerShape(18.dp)

private fun open(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "No app on this phone can open that", Toast.LENGTH_SHORT).show() }
}

private fun openMap(context: Context, place: String) =
    open(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place))))

/** The main screen, laid out like a car dashboard. */
@Composable
fun HomeScreen(
    state: HubState,
    ble: BleManager,
    store: Store,
    wide: Boolean,
    style: CarStyle,
    showPhoto: Boolean,
    onShowPhoto: (Boolean) -> Unit,
    onTab: (Tab) -> Unit,
    onGarage: () -> Unit,
    onConnect: () -> Unit,
) {
    val drive = rememberDrive()
    var bigSpeed by rememberSaveable { mutableStateOf(false) }
    EagleTheme(dark = true) {
        Surface(Modifier.fillMaxSize(), color = Stage) {
            if (bigSpeed) {
                DriveView(state, ble, drive, store.speedLimit) { bigSpeed = false }
            } else if (wide) {
                Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SideMenu(onTab)
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Header(state, onGarage, onConnect) { bigSpeed = true }
                        CarStage(style, showPhoto, onShowPhoto, Modifier.fillMaxWidth().weight(1f))
                        Speed(drive, store.speedLimit)
                        InfoBar()
                    }
                    Column(Modifier.width(250.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DirectionPanel(drive, store, Modifier.fillMaxWidth().weight(1f))
                        MusicPanel(state, ble)
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Header(state, onGarage, onConnect) { bigSpeed = true }
                    CarStage(style, showPhoto, onShowPhoto, Modifier.fillMaxWidth().height(230.dp))
                    Speed(drive, store.speedLimit)
                    InfoBar()
                    MusicPanel(state, ble)
                    DirectionPanel(drive, store, Modifier.fillMaxWidth().height(210.dp))
                }
            }
        }
    }
}

@Composable
private fun SideMenu(onTab: (Tab) -> Unit) {
    val context = LocalContext.current
    var level by rememberSaveable { mutableIntStateOf(100) }
    Column(
        Modifier.width(68.dp).fillMaxHeight().clip(PanelShape).background(Panel)
            .verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(DateFormat.getTimeFormat(context).format(rememberNow()), style = MaterialTheme.typography.titleMedium)
        MenuItem(Icons.Filled.Map, "Maps") { openMap(context, "") }
        MenuItem(Icons.Filled.MusicNote, "Sound") { onTab(Tab.SOUND) }
        MenuItem(Icons.Filled.Phone, "Phone") { open(context, Intent(Intent.ACTION_DIAL)) }
        MenuItem(Icons.Filled.Lightbulb, "Lights") { onTab(Tab.LIGHTS) }
        MenuItem(Icons.Filled.Star, "Scenes") { onTab(Tab.SCENES) }
        MenuItem(Icons.Filled.BrightnessMedium, "$level%") {
            level = if (level <= 40) 100 else level - 30
            (context as? Activity)?.window?.let { window ->
                val attributes = window.attributes
                attributes.screenBrightness = level / 100f
                window.attributes = attributes
            }
        }
        MenuItem(Icons.Filled.Settings, "Settings") { onTab(Tab.SETTINGS) }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Soft)
    }
}

@Composable
private fun rememberNow(): Date {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = Date()
        }
    }
    return now
}

@Composable
private fun Header(state: HubState, onGarage: () -> Unit, onConnect: () -> Unit, onDrive: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("2005", style = MaterialTheme.typography.labelMedium, color = Soft)
            Text("Honda Civic", style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
        TextButton(onClick = onDrive) { Text("Drive") }
        TextButton(onClick = onGarage) { Text("Garage") }
        FilledTonalButton(onClick = onConnect) {
            Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(if (state.connected.isEmpty()) "Connect" else "${state.connected.size} on")
        }
    }
}

@Composable
private fun CarStage(style: CarStyle, showPhoto: Boolean, onShowPhoto: (Boolean) -> Unit, modifier: Modifier) {
    val photo = rememberCarPhoto()
    val image = photo.image
    Box(modifier.background(Brush.radialGradient(listOf(Color(0x333D6BE0), Color.Transparent)))) {
        if (showPhoto && image != null) {
            Image(image, contentDescription = "Your car photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            RealCarView(style.kit, Modifier.fillMaxSize(), framed = false)
        }
        Row(Modifier.align(Alignment.BottomStart)) {
            TextButton(onClick = {
                if (showPhoto && image != null) {
                    onShowPhoto(false)
                } else {
                    if (image == null) photo.pick()
                    onShowPhoto(true)
                }
            }) { Text(if (showPhoto && image != null) "Real car" else "My photo", color = Soft) }
            if (showPhoto && image != null) {
                TextButton(onClick = photo.pick) { Text("Change", color = Soft) }
            }
        }
    }
}

@Composable
private fun Speed(drive: Drive, limit: Int) {
    if (!drive.granted) {
        TextButton(onClick = drive.ask) { Text("Turn on GPS speed") }
        return
    }
    val over = (drive.speed ?: 0) > limit
    Row(verticalAlignment = Alignment.Bottom) {
        Text(drive.speed?.toString() ?: "--", fontSize = 48.sp, color = if (over) EagleRed else GlossWhite)
        Text(" km/h", Modifier.padding(bottom = 10.dp), color = if (over) EagleRed else Soft)
        TextButton(onClick = {
            Trip.metres = 0f
            Trip.movingMillis = 0L
        }) { Text("Trip %.1f km".format(Trip.metres / 1000f), color = Soft) }
    }
}

@Composable
private fun InfoBar() {
    val context = LocalContext.current
    val heat = rememberPhoneTemperature()
    val minutes = Trip.movingMillis / 60_000
    Row(
        Modifier.fillMaxWidth().clip(PanelShape).background(Panel).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Detail("$minutes min", "Drive time")
        Detail(DateFormat.format("EEE d MMM", rememberNow()).toString(), "Date")
        Detail(heat?.let { "${it.roundToInt()}\u00B0C" } ?: "--", "Phone temp")
    }
}

@Composable
private fun Detail(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Soft)
    }
}

/** A compass showing the direction of travel, with shortcuts into the phone's map app. */
@Composable
private fun DirectionPanel(drive: Drive, store: Store, modifier: Modifier) {
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var home by remember { mutableStateOf(store.homeAddress) }
    var work by remember { mutableStateOf(store.workAddress) }
    val bearing = drive.bearing
    val names = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val heading = bearing?.let { names[((it + 22.5f) / 45f).toInt() % 8] + " " + it.roundToInt() + "\u00B0" }

    Column(modifier.clip(PanelShape).background(Panel).padding(10.dp)) {
        Text(heading ?: "Direction shows when you move", style = MaterialTheme.typography.labelMedium, color = Soft)
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val radius = size.minDimension * .42f
            drawCircle(Color(0xFF3A4252), radius, center, style = Stroke(2.dp.toPx()))
            drawCircle(Color(0xFF3A4252), radius * .6f, center, style = Stroke(1.dp.toPx()))
            rotate(bearing ?: 0f, center) {
                val arrow = Path().apply {
                    moveTo(center.x, center.y - radius * .75f)
                    lineTo(center.x + radius * .38f, center.y + radius * .45f)
                    lineTo(center.x, center.y + radius * .2f)
                    lineTo(center.x - radius * .38f, center.y + radius * .45f)
                    close()
                }
                drawPath(arrow, if (bearing == null) Soft else EagleRed)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { if (home.isBlank()) editing = "Home" else openMap(context, home) },
                modifier = Modifier.weight(1f),
            ) { Text("Home") }
            FilledTonalButton(
                onClick = { if (work.isBlank()) editing = "Work" else openMap(context, work) },
                modifier = Modifier.weight(1f),
            ) { Text("Work") }
        }
        TextButton(onClick = { editing = "Home" }) { Text("Change addresses", style = MaterialTheme.typography.labelSmall) }
    }

    editing?.let { which ->
        var text by remember(which) { mutableStateOf(if (which == "Home") home else work) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("$which address") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (which == "Home") {
                        home = text.trim()
                        store.homeAddress = home
                        editing = if (work.isBlank()) "Work" else null
                    } else {
                        work = text.trim()
                        store.workAddress = work
                        editing = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MusicPanel(state: HubState, ble: BleManager) {
    val speaker = state.connected.firstOrNull()
    Column(
        Modifier.fillMaxWidth().clip(PanelShape).background(Panel).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(speaker?.status?.track ?: "Speaker music", maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            speaker?.status?.artist ?: if (speaker == null) "Not connected" else "Bluetooth",
            style = MaterialTheme.typography.labelSmall,
            color = Soft,
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            IconButton(onClick = ble::previous) { Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track") }
            FilledIconButton(onClick = ble::playPause, modifier = Modifier.size(56.dp)) {
                Icon(
                    if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.playing) "Pause" else "Play",
                )
            }
            IconButton(onClick = ble::next) { Icon(Icons.Filled.SkipNext, contentDescription = "Next track") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = state.setup.volume.toFloat(),
                onValueChange = { ble.setVolume(it.roundToInt()) },
                valueRange = 0f..JblProtocol.MAX_VOLUME.toFloat(),
                modifier = Modifier.weight(1f),
            )
            Text(" ${state.setup.volume * 100 / JblProtocol.MAX_VOLUME}%", style = MaterialTheme.typography.labelMedium)
        }
        if (state.connected.size == 2) {
            Slider(value = state.balance, onValueChange = ble::setBalance, valueRange = -1f..1f)
            Text("Balance", style = MaterialTheme.typography.labelSmall, color = Soft)
        }
    }
}

/** Large speed for driving, with the time, direction and music controls. */
@Composable
private fun DriveView(state: HubState, ble: BleManager, drive: Drive, limit: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val now = rememberNow()
    DisposableEffect(view) {
        val before = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = before }
    }
    BackHandler(onBack = onClose)
    val over = (drive.speed ?: 0) > limit
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(DateFormat.getTimeFormat(context).format(now), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            drive.bearing?.let { Text("${it.roundToInt()}\u00B0   ", color = Soft) }
            FilledTonalButton(onClick = onClose) { Text("Close") }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().background(Brush.radialGradient(listOf(Color(0x403D6BE0), Color.Transparent))),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (!drive.granted) {
                TextButton(onClick = drive.ask) { Text("Turn on GPS speed") }
            } else {
                Text(drive.speed?.toString() ?: "--", fontSize = 130.sp, color = if (over) EagleRed else GlossWhite)
                Text(if (over) "Slow down. Limit is $limit km/h" else "km/h", color = if (over) EagleRed else Soft)
            }
        }
        InfoBar()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            IconButton(onClick = ble::previous) { Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track") }
            FilledIconButton(onClick = ble::playPause, modifier = Modifier.size(56.dp)) {
                Icon(
                    if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.playing) "Pause" else "Play",
                )
            }
            IconButton(onClick = ble::next) { Icon(Icons.Filled.SkipNext, contentDescription = "Next track") }
        }
    }
}
