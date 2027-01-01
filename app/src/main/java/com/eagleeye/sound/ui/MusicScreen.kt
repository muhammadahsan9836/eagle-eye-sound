package com.eagleeye.sound.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import com.eagleeye.sound.data.Store
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eagleeye.sound.media.MusicPlayer
import com.eagleeye.sound.media.hasMediaAccess
import com.eagleeye.sound.media.rememberNowPlaying
import com.eagleeye.sound.media.songsOnPhone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

private fun clock(millis: Long) = "%d:%02d".format(millis / 60_000, millis / 1000 % 60)

/** The songs on the phone, with playback controls and a moving wave. */
@Composable
fun MusicScreen(wide: Boolean) {
    val context = LocalContext.current
    val permission =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val songs by produceState(MusicPlayer.queue, granted) {
        if (granted) value = withContext(Dispatchers.IO) { songsOnPhone(context) }
    }

    val list: @Composable (Modifier) -> Unit = { modifier ->
        if (!granted) {
            Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Show the songs saved on your phone")
                Button(onClick = { ask.launch(permission) }) { Text("Allow music") }
            }
        } else if (songs.isEmpty()) {
            Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No songs found on this phone.")
            }
        } else {
            LazyColumn(modifier) {
                itemsIndexed(songs) { i, song ->
                    val current = MusicPlayer.song?.uri == song.uri
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (current) Color(0x403D6BE0) else Color.Transparent)
                            .clickable { MusicPlayer.play(context, songs, i) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.artist, style = MaterialTheme.typography.labelSmall, color = Steel, maxLines = 1)
                        }
                        Text(clock(song.millis), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    if (wide) {
        Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Player(Modifier.weight(1f))
            list(Modifier.weight(1f).fillMaxSize())
        }
    } else {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Player(Modifier.fillMaxWidth())
            list(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun Player(modifier: Modifier) {
    val context = LocalContext.current
    val now = rememberNowPlaying()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(now.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(now.artist, color = Steel, maxLines = 1)
        val store = remember { Store(context) }
        var wave by remember { mutableStateOf(store.waveStyle) }
        fun turn(by: Int) {
            wave = WAVES[Math.floorMod(WAVES.indexOf(wave) + by, WAVES.size)]
            store.waveStyle = wave
        }
        Wave(wave, now.playing, Modifier.fillMaxWidth().height(90.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { turn(-1) }) { Text("\u2039") }
            Text(wave, style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { turn(1) }) { Text("\u203A") }
        }
        val own = MusicPlayer.song
        if (own != null) {
            var position by remember { mutableStateOf(0L) }
            LaunchedEffect(own) {
                while (true) {
                    position = MusicPlayer.position
                    delay(500)
                }
            }
            Slider(
                value = if (own.millis > 0) (position.toFloat() / own.millis).coerceIn(0f, 1f) else 0f,
                onValueChange = { MusicPlayer.seek(it); position = (own.millis * it).toLong() },
            )
            Text("${clock(position)} / ${clock(own.millis)}", style = MaterialTheme.typography.labelSmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = now.previous) { Text("Previous") }
            Button(onClick = now.toggle) { Text(if (now.playing) "Pause" else "Play") }
            TextButton(onClick = now.next) { Text("Next") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(MusicPlayer.shuffle, { MusicPlayer.shuffle = !MusicPlayer.shuffle }, { Text("Shuffle") })
            FilterChip(MusicPlayer.repeat, { MusicPlayer.repeat = !MusicPlayer.repeat }, { Text("Repeat song") })
        }
        if (!hasMediaAccess(context)) {
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            }) { Text("Show song names from other apps") }
        }
    }
}

val WAVES = listOf("Hills", "Bars", "Rings")

/** Decorative: it moves while music plays but does not analyse the sound. */
@Composable
private fun Wave(style: String, moving: Boolean, modifier: Modifier) {
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val blue = Color(0xFF6F97F5)
    Canvas(modifier) {
        val beat = if (moving) phase else 0f
        val level = if (moving) 1f else 0.15f
        when (style) {
            "Bars" -> {
                val bars = 48
                val step = size.width / bars
                for (i in 0 until bars) {
                    val swing = 0.5f + 0.5f * sin(beat * (1 + i % 3) + i * 0.55f)
                    val tall = size.height * (0.08f + 0.8f * level * swing * sin(PI.toFloat() * (i + 0.5f) / bars))
                    val x = step * (i + 0.5f)
                    drawLine(blue, Offset(x, (size.height - tall) / 2), Offset(x, (size.height + tall) / 2), step * 0.4f)
                }
            }
            "Rings" -> for (i in 0 until 5) {
                val grow = (i + beat / (2 * PI.toFloat())) / 5
                drawCircle(blue.copy(alpha = 1f - grow), size.height / 2 * grow * (0.5f + level / 2), style = Stroke(2.dp.toPx()))
            }
            else -> for (row in 0 until 7) {
                val dots = 60
                for (i in 0..dots) {
                    val x = size.width * i / dots
                    val hill = sin(i * 0.18f + beat + row * 0.5f) * sin(PI.toFloat() * i / dots)
                    val y = size.height * (0.4f + row * 0.08f) - hill * size.height * 0.35f * level
                    drawCircle(blue.copy(alpha = 1f - row * 0.12f), 1.5.dp.toPx(), Offset(x, y))
                }
            }
        }
    }
}
