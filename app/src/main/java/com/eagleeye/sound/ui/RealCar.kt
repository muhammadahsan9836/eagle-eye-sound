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
import androidx.compose.ui.graphics.Brush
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
 * One real photo of the car, saved once per kit. [plate] is the number area's four corners
 * (top left, top right, bottom right, bottom left) as fractions of the picture, or null if hidden.
 */
private class Angle(val file: String, val name: String, val plate: FloatArray?)

private val ANGLES = listOf(
    Angle("front_left", "Front left", floatArrayOf(0.0920f, 0.6150f, 0.1667f, 0.6329f, 0.1673f, 0.7046f, 0.0920f, 0.6846f)),
    Angle("side", "Side", null),
    Angle("rear_left", "Rear", floatArrayOf(0.6988f, 0.3782f, 0.7909f, 0.3663f, 0.7954f, 0.4481f, 0.7027f, 0.4631f)),
    Angle("front", "Front", floatArrayOf(0.5793f, 0.7025f, 0.7340f, 0.7025f, 0.7340f, 0.8083f, 0.5793f, 0.8083f)),
)

/** The number only: the blue strip and city line are already in the photo. */
private fun plateBitmap(text: String): Bitmap {
    val bitmap = Bitmap.createBitmap(420, 220, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = 0xFF14161A.toInt()
    paint.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 180f
    val wide = paint.measureText(text)
    if (wide > 400f) paint.textSize = 180f * 400f / wide
    canvas.drawText(text, 210f, 110f - (paint.ascent() + paint.descent()) / 2f, paint)
    return bitmap
}

/** Loads one photo and, if the owner typed a plate, draws it over the placeholder. */
private fun loadAngle(assets: android.content.res.AssetManager, shot: Angle, kit: Int, plate: String): Bitmap? = runCatching {
    val source = assets.open("car/${shot.file}_$kit.webp").use { BitmapFactory.decodeStream(it) }
    val quad = shot.plate
    if (quad == null || plate.isBlank()) return@runCatching source
    val result = source.copy(Bitmap.Config.ARGB_8888, true)
    val corners = FloatArray(8) { quad[it] * if (it % 2 == 0) result.width else result.height }
    val matrix = Matrix()
    matrix.setPolyToPoly(floatArrayOf(0f, 0f, 420f, 0f, 420f, 220f, 0f, 220f), 0, corners, 0, 4)
    Canvas(result).drawBitmap(plateBitmap(plate.trim()), matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    result
}.getOrNull()

/** The owner's own car on a black studio background. Swipe or tap to turn it. */
@Composable
fun RealCarView(plate: String, kit: Int, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = { by: Int -> index = (index + by + ANGLES.size) % ANGLES.size }
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(0f to Color(0xFF050608), .72f to Color(0xFF0B0D11), .9f to Color(0xFF232830), 1f to Color(0xFF07080A)))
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
            val shot = ANGLES[shown]
            val image by produceState<Bitmap?>(null, shot, kit, plate) {
                value = withContext(Dispatchers.IO) { loadAngle(assets, shot, kit, plate) }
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
            "${ANGLES[index].name}  ‹ swipe ›",
            Modifier.align(Alignment.BottomEnd).padding(10.dp),
            color = Color(0xFF9AA2AE),
            fontSize = 12.sp,
        )
    }
}
