package com.eagleeye.sound.media

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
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
    /** True while the app cannot read song names from other players. */
    val needsAccess: Boolean,
    val previous: () -> Unit,
    val toggle: () -> Unit,
    val next: () -> Unit,
    val setVolume: (Float) -> Unit,
)

fun hasMediaAccess(context: Context) =
    Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?.contains(context.packageName + "/") == true

private fun activePlayer(context: Context): MediaController? = runCatching {
    val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    val sessions = manager.getActiveSessions(ComponentName(context, MediaAccess::class.java))
    sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
}.getOrNull()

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
    val access = hasMediaAccess(context)
    val other = if (access && !MusicPlayer.playing) activePlayer(context) else null
    // An app song that is paused gives way to another app that is actually playing.
    val useOwn = own != null && (MusicPlayer.playing || other?.playbackState?.state != PlaybackState.STATE_PLAYING)

    if (own != null && useOwn) {
        return Playing(
            own.title, own.artist, MusicPlayer.playing,
            if (own.millis > 0) (MusicPlayer.position.toFloat() / own.millis).coerceIn(0f, 1f) else 0f,
            volume, false,
            { MusicPlayer.skip(context, -1) }, { MusicPlayer.toggle(context) }, { MusicPlayer.skip(context, 1) },
            setVolume,
        )
    }

    val info = other?.metadata
    val state = other?.playbackState
    val isPlaying = state?.state == PlaybackState.STATE_PLAYING || (other == null && audio.isMusicActive)
    val length = info?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    val moved = if (state != null && isPlaying) tick - state.lastPositionUpdateTime else 0L
    val progress = if (state != null && length > 0) ((state.position + moved).toFloat() / length).coerceIn(0f, 1f) else 0f

    fun key(code: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
    return Playing(
        info?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Phone music",
        info?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: if (isPlaying) "Playing" else "Pick a song in Music",
        isPlaying, progress, volume, !access,
        { key(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
        { key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
        { key(KeyEvent.KEYCODE_MEDIA_NEXT) },
        setVolume,
    )
}
