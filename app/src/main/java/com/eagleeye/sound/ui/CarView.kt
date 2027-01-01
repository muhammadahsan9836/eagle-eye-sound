package com.eagleeye.sound.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.eagleeye.sound.car.CarLook
import com.eagleeye.sound.car.CarRenderer
import com.eagleeye.sound.car.CarStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/** Where the camera looks from, in degrees. */
class CarCamera(yaw: Float = 35f, pitch: Float = 14f) {
    var yaw by mutableFloatStateOf(yaw)
    var pitch by mutableFloatStateOf(pitch)
    var zoom by mutableFloatStateOf(1f)
}

private data class Shot(val yaw: Float, val pitch: Float, val zoom: Float, val look: List<Any?>)

/**
 * The 3D car. With [freeLook] one finger turns and tilts it and two fingers zoom.
 * Without it only sideways swipes turn it, so the page can still scroll.
 */
@Composable
fun CarView(
    style: CarStyle,
    glow: Int?,
    playing: Boolean,
    autoSpin: Boolean,
    freeLook: Boolean,
    modifier: Modifier = Modifier,
    camera: CarCamera? = null,
) {
    var savedYaw by rememberSaveable { mutableStateOf(35f) }
    val view = camera ?: remember { CarCamera(savedYaw) }
    var wheel by remember { mutableFloatStateOf(0f) }
    var tail by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(autoSpin, playing, view) {
        if (!autoSpin && !playing) {
            tail = 0f
            return@LaunchedEffect
        }
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000f
            last = now
            if (autoSpin) view.yaw = (view.yaw + 20f * seconds) % 360f
            if (playing) {
                wheel = (wheel + 5f * seconds) % (2f * PI.toFloat())
                tail = .5f + .5f * sin(now / 150_000_000.0).toFloat()
            }
        }
    }

    val gestures = if (freeLook) {
        Modifier.pointerInput(view) {
            detectTransformGestures { _, pan, zoom, _ ->
                view.yaw = (view.yaw + pan.x * .4f) % 360f
                view.pitch = (view.pitch + pan.y * .25f).coerceIn(0f, 80f)
                view.zoom = (view.zoom * zoom).coerceIn(.7f, 1.8f)
            }
        }
    } else {
        Modifier.pointerInput(view) {
            detectHorizontalDragGestures { change, amount ->
                change.consume()
                view.yaw = (view.yaw + amount * .4f) % 360f
                savedYaw = view.yaw
            }
        }
    }

    BoxWithConstraints(modifier.then(gestures)) {
        val density = LocalDensity.current
        val fullWidth = with(density) { maxWidth.toPx() }
        val fullHeight = with(density) { maxHeight.toPx() }
        // Draw at most 800 pixels wide and scale up: smooth enough and fast enough.
        val scale = minOf(1f, 800f / fullWidth)
        val width = (fullWidth * scale).toInt().coerceAtLeast(1)
        val height = (fullHeight * scale).toInt().coerceIn(1, 1200)

        val shot by rememberUpdatedState(
            Shot(view.yaw, view.pitch, view.zoom, listOf(style, glow, tail, wheel)),
        )
        var image by remember { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(width, height) {
            val renderer = CarRenderer(width, height)
            snapshotFlow { shot }.conflate().collect { s ->
                image = withContext(Dispatchers.Default) {
                    val look = CarLook(s.look[0] as CarStyle, s.look[1] as Int?, s.look[2] as Float, s.look[3] as Float)
                    val pixels = renderer.render(s.yaw, s.pitch, s.zoom, look)
                    Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
                }
            }
        }
        image?.let {
            Image(it, contentDescription = "Your car, swipe to rotate", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}
