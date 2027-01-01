package com.eagleeye.sound.ui

import androidx.compose.material.icons.filled.Wifi
import androidx.compose.foundation.layout.Spacer
import android.provider.Settings
import android.net.NetworkCapabilities
import android.net.ConnectivityManager
import android.bluetooth.BluetoothManager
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
import com.eagleeye.sound.ble.HubState
import com.eagleeye.sound.car.CarStyle
import com.eagleeye.sound.data.Store
import com.eagleeye.sound.media.Playing
import com.eagleeye.sound.media.rememberNowPlaying
import com.eagleeye.sound.online.LiveMap
import com.eagleeye.sound.online.rememberOutsideTemperature
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.LinearProgressIndicator
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.roundToInt

private val Stage = Color(0xFF10131A)
private val Panel = Color(0xFF1A1E28)
private val Soft = Color(0xFF9AA2AE)
private val Blue = Color(0xFF6F97F5)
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
    store: Store,
    drive: Drive,
    wide: Boolean,
    style: CarStyle,
    showPhoto: Boolean,
    onShowPhoto: (Boolean) -> Unit,
    onTab: (Tab) -> Unit,
    onGarage: () -> Unit,
    onConnect: () -> Unit,
) {
    var bigSpeed by rememberSaveable { mutableStateOf(false) }
    var bigMap by rememberSaveable { mutableStateOf(false) }
    var apps by rememberSaveable { mutableStateOf(false) }
    var off by rememberSaveable { mutableStateOf(false) }
    var online by remember { mutableStateOf(store.online) }
    val hidden = remember { store.hiddenCards }
    val goOnline = { online = true; store.online = true }
    val outside = rememberOutsideTemperature(online, drive.place)
    EagleTheme(dark = true) {
        Surface(Modifier.fillMaxSize(), color = Stage) {
            if (bigSpeed) {
                DriveView(drive, store.speedLimit, outside) { bigSpeed = false }
            } else if (bigMap) {
                Column(Modifier.fillMaxSize().padding(8.dp)) {
                    BackHandler { bigMap = false }
                    TextButton(onClick = { bigMap = false }) { Text("Close map") }
                    DirectionPanel(drive, store, online, goOnline, Modifier.fillMaxWidth().weight(1f))
                }
            } else if (wide) {
                Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SideMenu(onTab, { bigMap = true }, { off = true }) { apps = true }
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Header(state, onGarage, onConnect) { bigSpeed = true }
                        CarStage(style, showPhoto, onShowPhoto, Modifier.fillMaxWidth().weight(1f))
                        Speed(drive, store.speedLimit)
                        if ("Info bar" !in hidden) InfoBar(outside)
                    }
                    Column(Modifier.width(260.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if ("Map" !in hidden) DirectionPanel(drive, store, online, goOnline, Modifier.fillMaxWidth().weight(1f))
                        else Spacer(Modifier.weight(1f))
                        if ("Music" !in hidden) MusicPanel()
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
                    if ("Info bar" !in hidden) InfoBar(outside)
                    if ("Music" !in hidden) MusicPanel()
                    if ("Map" !in hidden) DirectionPanel(drive, store, online, goOnline, Modifier.fillMaxWidth().height(260.dp))
                    Row {
                        TextButton(onClick = { bigMap = true }) { Text("Full map") }
                        TextButton(onClick = { apps = true }) { Text("Apps") }
                        TextButton(onClick = { off = true }) { Text("Turn off") }
                    }
                }
            }
            if (apps) AppsDialog { apps = false }
            if (off) TurnOffDialog { off = false }
        }
    }
}

@Composable
private fun SideMenu(onTab: (Tab) -> Unit, onMap: () -> Unit, onOff: () -> Unit, onApps: () -> Unit) {
    val context = LocalContext.current
    var level by rememberSaveable { mutableIntStateOf(100) }
    Column(
        Modifier.width(68.dp).fillMaxHeight().clip(PanelShape).background(Panel)
            .verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(DateFormat.getTimeFormat(context).format(rememberNow()), style = MaterialTheme.typography.titleMedium)
        StatusIcons()
        MenuItem(Icons.Filled.Map, "Maps", onMap)
        MenuItem(Icons.Filled.MusicNote, "Music") { onTab(Tab.MUSIC) }
        MenuItem(Icons.Filled.Phone, "Phone") { open(context, Intent(Intent.ACTION_DIAL)) }
        MenuItem(Icons.Filled.Apps, "Apps", onApps)
        MenuItem(Icons.Filled.Equalizer, "Sound") { onTab(Tab.SOUND) }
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
        MenuItem(Icons.Filled.PowerSettingsNew, "Off", onOff)
    }
}

/** Wi-Fi and Bluetooth state under the clock. Tap one to open its settings. */
@Composable
private fun StatusIcons() {
    val context = LocalContext.current
    val now = rememberNow()
    val wifi = remember(now) {
        runCatching {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(false)
    }
    val bluetooth = remember(now) {
        runCatching {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter?.isEnabled == true
        }.getOrDefault(false)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            Icons.Filled.Wifi, contentDescription = "Wi-Fi", tint = if (wifi) Blue else Soft,
            modifier = Modifier.size(16.dp).clickable { open(context, Intent(Settings.ACTION_WIFI_SETTINGS)) },
        )
        Icon(
            Icons.Filled.Bluetooth, contentDescription = "Bluetooth", tint = if (bluetooth) Blue else Soft,
            modifier = Modifier.size(16.dp).clickable { open(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
        )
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
private fun InfoBar(outside: Float?, modifier: Modifier = Modifier.fillMaxWidth()) {
    val phone = rememberPhoneTemperature()
    val minutes = Trip.movingMillis / 60_000
    val heat = outside ?: phone
    Row(
        modifier.clip(PanelShape).background(Panel).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Detail(Icons.Filled.Schedule, "$minutes min", "Drive time")
        Detail(Icons.Filled.CalendarToday, DateFormat.format("EEE d MMM", rememberNow()).toString(), "Date")
        Detail(
            Icons.Filled.Thermostat,
            heat?.let { "${it.roundToInt()}\u00B0C" } ?: "--",
            if (outside != null) "Outside" else "Phone",
        )
    }
}

@Composable
private fun Detail(icon: ImageVector, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(20.dp))
        Column(Modifier.padding(start = 6.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Soft)
        }
    }
}

/** A live map (or a compass while the map is off), with shortcuts to Home and Work. */
@Composable
private fun DirectionPanel(
    drive: Drive,
    store: Store,
    online: Boolean,
    onOnline: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var home by remember { mutableStateOf(store.homeAddress) }
    var work by remember { mutableStateOf(store.workAddress) }
    val bearing = drive.bearing
    val names = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val heading = bearing?.let { names[((it + 22.5f) / 45f).toInt() % 8] + " " + it.roundToInt() + "\u00B0" }

    Column(modifier.clip(PanelShape).background(Panel).padding(10.dp)) {
        val place = drive.place
        if (!online || place == null) {
            Text(heading ?: "Direction shows when you move", style = MaterialTheme.typography.labelMedium, color = Soft)
        }
        if (online && place != null) {
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp))) {
                LiveMap(place, bearing, Modifier.fillMaxSize())
                if (heading != null) {
                    Text(
                        heading,
                        Modifier.padding(6.dp).clip(RoundedCornerShape(50)).background(Stage).padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        } else {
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
            if (!online) {
                TextButton(onClick = onOnline) { Text("Turn on live map and weather") }
                Text("Uses internet. Your position goes to the map and weather services.", style = MaterialTheme.typography.labelSmall, color = Soft)
            } else {
                TextButton(onClick = drive.ask) { Text(if (drive.granted) "Waiting for GPS" else "Allow location") }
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
private fun MusicPanel() {
    val now = rememberNowPlaying()
    Column(
        Modifier.fillMaxWidth().clip(PanelShape).background(Panel).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SongName(now, Modifier.fillMaxWidth())
        LinearProgressIndicator(
            progress = { now.progress },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(3.dp),
            color = Blue,
        )
        Controls(now)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.VolumeUp, contentDescription = "Volume", modifier = Modifier.size(18.dp))
            Slider(value = now.volume, onValueChange = now.setVolume, modifier = Modifier.weight(1f).height(32.dp))
            Text(" ${(now.volume * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SongName(now: Playing, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.GraphicEq,
            contentDescription = null,
            tint = Blue,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Stage).padding(8.dp),
        )
        Column(Modifier.padding(start = 10.dp)) {
            Text(now.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(now.artist, style = MaterialTheme.typography.labelSmall, color = Soft, maxLines = 1)
        }
    }
}

@Composable
private fun Controls(now: Playing) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        IconButton(onClick = now.previous) { Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track") }
        FilledIconButton(onClick = now.toggle, modifier = Modifier.size(52.dp)) {
            Icon(
                if (now.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (now.playing) "Pause" else "Play",
            )
        }
        IconButton(onClick = now.next) { Icon(Icons.Filled.SkipNext, contentDescription = "Next track") }
    }
}

/** Large speed for driving, with the time, direction and music controls. */
@Composable
private fun DriveView(drive: Drive, limit: Int, outside: Float?, onClose: () -> Unit) {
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
    val glow = if (over) EagleRed else Blue
    val names = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.align(Alignment.CenterStart)) {
                Text(DateFormat.getTimeFormat(context).format(now), style = MaterialTheme.typography.headlineMedium)
                Text(DateFormat.format("EEE d MMM", now).toString(), style = MaterialTheme.typography.labelMedium, color = Soft)
            }
            drive.bearing?.let {
                Text(
                    names[((it + 22.5f) / 45f).toInt() % 8] + "  " + it.roundToInt() + "\u00B0",
                    Modifier.align(Alignment.Center),
                    color = Soft,
                )
            }
            FilledTonalButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterEnd)) { Text("Close") }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (!drive.granted) {
                TextButton(onClick = drive.ask) { Text("Turn on GPS speed") }
            } else {
                Text(drive.speed?.toString() ?: "--", fontSize = 130.sp, color = if (over) EagleRed else GlossWhite)
                Box(
                    Modifier.fillMaxWidth(0.7f).height(3.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, glow, Color.Transparent))),
                )
                Text(if (over) "Drive carefully. Limit is $limit km/h" else "km/h", color = if (over) EagleRed else Soft)
            }
        }
        val playing = rememberNowPlaying()
        InfoBar(outside)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).clip(PanelShape).background(Panel).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongName(playing, Modifier.weight(1f))
            Controls(playing)
        }
    }
}
