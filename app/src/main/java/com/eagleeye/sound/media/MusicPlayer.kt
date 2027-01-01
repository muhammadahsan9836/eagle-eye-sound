package com.eagleeye.sound.media

import android.content.ContentUris
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class Song(val uri: Uri, val title: String, val artist: String, val millis: Long)

fun songsOnPhone(context: Context): List<Song> = runCatching {
    val columns = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.DURATION,
    )
    val list = mutableListOf<Song>()
    context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, columns,
        MediaStore.Audio.Media.IS_MUSIC + " != 0", null, MediaStore.Audio.Media.TITLE,
    )?.use { c ->
        while (c.moveToNext()) {
            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
            val artist = c.getString(2)?.takeIf { it != MediaStore.UNKNOWN_STRING } ?: "Unknown artist"
            list += Song(uri, c.getString(1) ?: "Song", artist, c.getLong(3))
        }
    }
    list
}.getOrDefault(emptyList())

/** Plays the songs saved on the phone. One player for the whole app. */
object MusicPlayer {
    var queue by mutableStateOf<List<Song>>(emptyList())
        private set
    var index by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(false)

    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private var audio: AudioManager? = null

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    val song: Song? get() = queue.getOrNull(index)

    val position: Long get() = runCatching { player?.currentPosition?.toLong() }.getOrNull() ?: 0L

    fun play(context: Context, songs: List<Song>, at: Int) {
        queue = songs
        index = at
        start(context.applicationContext)
    }

    private fun start(context: Context) {
        val next = song ?: return
        player?.release()
        player = null
        playing = false
        if (audio == null) audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (focus == null) {
            focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener { if (it < 0) pause() }
                .build()
        }
        audio?.requestAudioFocus(focus!!)
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(context, next.uri)
                setOnCompletionListener { if (repeat) start(context) else skip(context, 1) }
                prepare()
                start()
            }
        }.getOrNull()
        playing = player != null
    }

    fun pause() {
        runCatching { player?.pause() }
        playing = false
    }

    /** Stops playback and gives the speakers back to other apps. */
    fun release() {
        runCatching { player?.release() }
        player = null
        playing = false
        focus?.let { audio?.abandonAudioFocusRequest(it) }
    }

    fun toggle(context: Context) {
        val current = player
        when {
            playing -> pause()
            current != null -> {
                audio?.requestAudioFocus(focus!!)
                current.start()
                playing = true
            }
            else -> start(context.applicationContext)
        }
    }

    fun skip(context: Context, by: Int) {
        if (queue.isEmpty()) return
        index = if (shuffle && queue.size > 1) {
            (queue.indices - index).random()
        } else {
            Math.floorMod(index + by, queue.size)
        }
        start(context.applicationContext)
    }

    fun seek(fraction: Float) {
        val length = song?.millis ?: return
        runCatching { player?.seekTo((length * fraction).toInt()) }
    }
}
