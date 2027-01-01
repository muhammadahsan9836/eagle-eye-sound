package com.eagleeye.sound.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eagleeye.sound.R
import com.eagleeye.sound.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Locale

fun badgeFile(context: Context) = File(context.filesDir, "badge")
fun welcomeAudioFile(context: Context) = File(context.filesDir, "welcome_audio")

val START_SOUNDS = listOf("Chime", "Rise", "Pulse", "None")

fun startSoundId(name: String): Int? = when (name) {
    "Rise" -> R.raw.rise
    "Pulse" -> R.raw.pulse
    "None" -> null
    else -> R.raw.chime
}

/** The welcome lines with the driver's name and the time of day filled in. */
fun welcomeLines(store: Store): List<String> {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val part = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    return store.welcomeText
        .replace("{greeting}", part)
        .replace("{name}", store.driverName.trim())
        .lines().map { it.trim() }.filter { it.isNotEmpty() }
}

/** English voices that work without internet. */
fun offlineVoices(voice: TextToSpeech): List<Voice> = runCatching {
    voice.voices.orEmpty()
        .filter { it.locale.language == "en" && !it.isNetworkConnectionRequired }
        .filter { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
        .sortedBy { it.name }
}.getOrDefault(emptyList())

/** A calm, slightly slower delivery in the chosen voice. */
fun tune(voice: TextToSpeech, name: String) {
    voice.setLanguage(Locale.UK)
    offlineVoices(voice).firstOrNull { it.name == name }?.let { voice.setVoice(it) }
    voice.setSpeechRate(0.88f)
    voice.setPitch(1.05f)
}

/** Badge first, then the car, then the welcome lines with sound and voice. */
@Composable
fun WelcomeScreen(store: Store, onDone: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val lines = remember { welcomeLines(store) }
    var showCar by remember { mutableStateOf(false) }
    var shown by remember { mutableIntStateOf(0) }
    val badgeAlpha = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }

    val kit = store.carStyle.kit
    val car by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("car/front_left_$kit.webp").use { BitmapFactory.decodeStream(it) }.asImageBitmap()
            }.getOrNull()
        }
    }
    val badge by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            val file = badgeFile(context)
            if (!file.exists()) return@withContext null
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, size)
            var sample = 1
            while (size.outWidth / sample > 800 || size.outHeight / sample > 800) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    }

    val sound = remember {
        val own = welcomeAudioFile(context)
        runCatching {
            if (own.exists()) MediaPlayer().apply { setDataSource(own.path); prepare() }
            else startSoundId(store.startSound)?.let { MediaPlayer.create(context, it) }
        }.getOrNull()
    }
    val ready = remember { mutableStateOf(false) }
    val voice = remember {
        TextToSpeech(context.applicationContext) { ready.value = it == TextToSpeech.SUCCESS }
    }
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = store.keepScreenOn
            voice.shutdown()
            sound?.release()
        }
    }

    LaunchedEffect(Unit) {
        runCatching { sound?.start() }
        badgeAlpha.animateTo(1f, tween(900))
        val own = welcomeAudioFile(context).exists()
        // The driver's own recording replaces the spoken voice.
        if (!own) {
            var wait = 0
            while (!ready.value && wait < 3000) {
                delay(100)
                wait += 100
            }
            if (ready.value) {
                tune(voice, store.voiceName)
                voice.speak(lines.joinToString(". "), TextToSpeech.QUEUE_FLUSH, null, "welcome")
            }
        }
        for (i in lines.indices) {
            shown = i + 1
            delay(1600)
        }
        var waited = 0
        while (waited < 40_000 && (voice.isSpeaking || runCatching { sound?.isPlaying }.getOrNull() == true)) {
            delay(250)
            waited += 250
        }
        delay(800)
        showCar = true
        reveal.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
        delay(5000)
        onDone()
    }
    BackHandler(onBack = onDone)

    EagleTheme(dark = true) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF05070B), Color(0xFF121826), Color(0xFF05070B))))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(showCar, animationSpec = tween(700), label = "welcome") { carStage ->
                if (!carStage) {
                    Column(
                        Modifier.fillMaxSize().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().weight(1f).graphicsLayer { alpha = badgeAlpha.value },
                            contentAlignment = Alignment.Center,
                        ) {
                            val picture = badge
                            if (picture != null) {
                                Image(picture, contentDescription = "Badge", modifier = Modifier.fillMaxSize(0.8f), contentScale = ContentScale.Fit)
                            } else {
                                Text("HONDA", color = GlossWhite, fontSize = 52.sp, letterSpacing = 12.sp, fontWeight = FontWeight.Light)
                            }
                        }
                        lines.forEachIndexed { i, line ->
                            AnimatedVisibility(i < shown, enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 2 }) {
                                Text(
                                    line,
                                    color = if (i == 1) GlossWhite else Color(0xFFB7C2D8),
                                    style = if (i == 1) MaterialTheme.typography.headlineSmall
                                    else MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        Button(onClick = onDone, modifier = Modifier.padding(top = 10.dp)) { Text("Skip") }
                    }
                } else {
                    Column(
                        Modifier.fillMaxSize().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().weight(1f).graphicsLayer {
                                val p = reveal.value
                                alpha = p
                                scaleX = 0.85f + 0.15f * p
                                scaleY = 0.85f + 0.15f * p
                                translationX = (1f - p) * 220f
                            }.background(Brush.radialGradient(listOf(Color(0x403D6BE0), Color.Transparent))),
                        ) {
                            car?.let {
                                Image(it, contentDescription = "Your car", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            }
                        }
                        Box(
                            Modifier.fillMaxWidth(0.7f).height(2.dp)
                                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF6F97F5), Color.Transparent))),
                        )
                        Text("Welcome, ${store.driverName}", color = GlossWhite, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        Text("Your journey begins", color = Color(0xFFB7C2D8), style = MaterialTheme.typography.titleMedium)
                        Button(onClick = onDone, modifier = Modifier.padding(top = 10.dp)) { Text("Start driving") }
                    }
                }
            }
        }
    }
}
