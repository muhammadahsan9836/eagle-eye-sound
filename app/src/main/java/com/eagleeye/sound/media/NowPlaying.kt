package com.eagleeye.sound.media

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

/** What the music panel shows and controls, whoever is playing it. */
class Playing(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val progress: Float,
    val volume: Float,
    val previous: () -> Unit,
    val toggle: () -> Unit,
    val next: () -> Unit,
    val setVolume: (Float) -> Unit,
)

/**
 * Songs picked inside the app come from [MusicPlayer]. Otherwise the buttons control
 * whatever music app is open on the phone, such as Spotify or YouTube Music.
 */
@Composable
fun rememberNowPlaying(): Playing {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            tick = SystemClock.elapsedRealtime()
            delay(700)
        }
    }

    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val level = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    val volume = if (tick >= 0) level else 0f
    val setVolume = { fraction: Float ->
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(fraction * max), 0) }
        tick = SystemClock.elapsedRealtime()
    }

    val own = MusicPlayer.song
    // A paused app song gives way to another app that is actually playing.
    val useOwn = own != null && (MusicPlayer.playing || !audio.isMusicActive)

    if (own != null && useOwn) {
        return Playing(
            own.title, own.artist, MusicPlayer.playing,
            if (own.millis > 0) (MusicPlayer.position.toFloat() / own.millis).coerceIn(0f, 1f) else 0f,
            volume,
            { MusicPlayer.skip(context, -1) }, { MusicPlayer.toggle(context) }, { MusicPlayer.skip(context, 1) },
            setVolume,
        )
    }

    val isPlaying = audio.isMusicActive

    fun key(code: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
    return Playing(
        "Phone music",
        if (isPlaying) "Playing from another app" else "Pick a song in Music",
        isPlaying, 0f, volume,
        { key(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
        { key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
        { key(KeyEvent.KEYCODE_MEDIA_NEXT) },
        setVolume,
    )
}
