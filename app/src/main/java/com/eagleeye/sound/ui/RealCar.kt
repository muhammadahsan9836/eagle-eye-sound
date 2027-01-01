package com.eagleeye.sound.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

/** One real photo of the car, saved once per kit. */
private class Angle(val file: String, val name: String)

private val ANGLES = listOf(
    Angle("front_left", "Front left"), Angle("side", "Side"),
    Angle("rear_left", "Rear"), Angle("front", "Front"),
)

private fun loadAngle(assets: android.content.res.AssetManager, shot: Angle, kit: Int): Bitmap? = runCatching {
    assets.open("car/${shot.file}_$kit.webp").use { BitmapFactory.decodeStream(it) }
}.getOrNull()

/** The owner's own car on a black studio background. Swipe or tap to turn it. */
@Composable
fun RealCarView(kit: Int, modifier: Modifier = Modifier, framed: Boolean = true) {
    val assets = LocalContext.current.assets
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = { by: Int -> index = (index + by + ANGLES.size) % ANGLES.size }
    Box(
        modifier
            .then(
                if (framed) Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.verticalGradient(0f to Color(0xFF050608), .72f to Color(0xFF0B0D11), .9f to Color(0xFF232830), 1f to Color(0xFF07080A)))
                else Modifier,
            )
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
            val image by produceState<Bitmap?>(null, shot, kit) {
                value = withContext(Dispatchers.IO) { loadAngle(assets, shot, kit) }
            }
            image?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = "Your car, ${shot.name.lowercase()} view",
                    modifier = Modifier.fillMaxSize().padding(4.dp),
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
