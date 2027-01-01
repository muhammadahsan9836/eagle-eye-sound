package com.eagleeye.sound.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One real photo of the car. [plate] is the plate's four corners (top left, top right,
 * bottom right, bottom left) as fractions of the picture, or null if it is not visible.
 */
private class Shot(val file: String, val name: String, val plate: FloatArray?)

private val SHOTS = listOf(
    Shot("front_left", "Front left", floatArrayOf(0.0696f, 0.5886f, 0.1727f, 0.6109f, 0.1765f, 0.7488f, 0.0692f, 0.7185f)),
    Shot("side", "Side", null),
    Shot("rear_left", "Rear", floatArrayOf(0.6563f, 0.3723f, 0.7904f, 0.3537f, 0.8032f, 0.4760f, 0.6687f, 0.5035f)),
    Shot("front", "Front", floatArrayOf(0.5313f, 0.7020f, 0.7477f, 0.7083f, 0.7363f, 0.8691f, 0.5255f, 0.8716f)),
)

private fun plateBitmap(text: String): Bitmap {
    val bitmap = Bitmap.createBitmap(520, 270, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(0xFFEEEEE8.toInt())
    paint.color = 0xFF2896D6.toInt()
    canvas.drawRect(0f, 0f, 110f, 270f, paint)
    paint.color = 0xFF14161A.toInt()
    paint.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 130f
    val wide = paint.measureText(text)
    if (wide > 380f) paint.textSize = 130f * 380f / wide
    canvas.drawText(text, 315f, 135f - (paint.ascent() + paint.descent()) / 2f, paint)
    return bitmap
}

/** Loads one photo and, if the owner typed a plate, draws it over the placeholder. */
private fun loadShot(assets: android.content.res.AssetManager, shot: Shot, plate: String): Bitmap? = runCatching {
    val source = assets.open("car/${shot.file}.webp").use { BitmapFactory.decodeStream(it) }
    val quad = shot.plate
    if (quad == null || plate.isBlank()) return@runCatching source
    val result = source.copy(Bitmap.Config.ARGB_8888, true)
    val corners = FloatArray(8) { quad[it] * if (it % 2 == 0) result.width else result.height }
    val matrix = Matrix()
    matrix.setPolyToPoly(floatArrayOf(0f, 0f, 520f, 0f, 520f, 270f, 0f, 270f), 0, corners, 0, 4)
    Canvas(result).drawBitmap(plateBitmap(plate.trim()), matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    result
}.getOrNull()

/** The owner's own car on a black studio background. Swipe or tap to turn it. */
@Composable
fun RealCarView(plate: String, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = { by: Int -> index = (index + by + SHOTS.size) % SHOTS.size }
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF060709))
            .pointerInput(Unit) {
                var moved = 0f
                detectHorizontalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = { if (moved < -60f) step(1) else if (moved > 60f) step(-1) },
                ) { change, amount ->
                    change.consume()
                    moved += amount
                }
            }
            .clickable(onClickLabel = "Turn the car") { step(1) },
    ) {
        Crossfade(targetState = index, label = "car angle") { shown ->
            val shot = SHOTS[shown]
            val image by produceState<Bitmap?>(null, shot, plate) {
                value = withContext(Dispatchers.IO) { loadShot(assets, shot, plate) }
            }
            image?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = "Your car, ${shot.name.lowercase()} view",
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        Text(
            "${SHOTS[index].name}  ‹ swipe ›",
            Modifier.align(Alignment.BottomEnd).padding(10.dp),
            color = Color(0xFF9AA2AE),
            fontSize = 12.sp,
        )
    }
}
