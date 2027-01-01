package com.eagleeye.sound.online

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

private data class Tile(val z: Int, val x: Int, val y: Int)

private val Night = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -0.75f, 0f, 0f, 0f, 205f,
            0f, -0.75f, 0f, 0f, 212f,
            0f, 0f, -0.75f, 0f, 228f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private fun load(folder: File, tile: Tile): ImageBitmap? {
    val file = File(folder, "${tile.z}_${tile.x}_${tile.y}.png")
    val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < 30L * 24 * 3600 * 1000
    if (!fresh) {
        fetch("https://tile.openstreetmap.org/${tile.z}/${tile.x}/${tile.y}.png")?.let { file.writeBytes(it) }
    }
    return if (file.exists()) BitmapFactory.decodeFile(file.path)?.asImageBitmap() else null
}

/** A small street map that follows the car. Map data and pictures are from OpenStreetMap. */
@Composable
fun LiveMap(place: Pair<Double, Double>, bearing: Float?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val folder = remember { File(context.cacheDir, "tiles").apply { mkdirs() } }
    val tiles = remember { mutableStateMapOf<Tile, ImageBitmap>() }
    var zoom by rememberSaveable { mutableIntStateOf(15) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    // Draw tiles a little larger on dense screens so street names stay readable.
    val scale = (LocalDensity.current.density * 0.7f).coerceAtLeast(1f)
    val tileSize = 256f * scale

    val count = 1 shl zoom
    val latitude = place.first.coerceIn(-85.0, 85.0) * PI / 180
    val carX = ((place.second + 180) / 360 * count * tileSize).toFloat()
    val carY = ((1 - ln(tan(PI / 4 + latitude / 2)) / PI) / 2 * count * tileSize).toFloat()
    val left = carX - viewport.width / 2f - pan.x
    val top = carY - viewport.height / 2f - pan.y

    val needed = if (viewport == IntSize.Zero) emptyList() else {
        val xs = floor(left / tileSize).toInt()..ceil((left + viewport.width) / tileSize).toInt() - 1
        val ys = floor(top / tileSize).toInt()..ceil((top + viewport.height) / tileSize).toInt() - 1
        xs.flatMap { x -> ys.filter { it in 0 until count }.map { y -> Tile(zoom, Math.floorMod(x, count), y) } }
    }
    LaunchedEffect(needed) {
        if (tiles.size > 80) tiles.keys.filter { it !in needed }.forEach { tiles.remove(it) }
        needed.filter { it !in tiles }.forEach { tile ->
            withContext(Dispatchers.IO) { runCatching { load(folder, tile) }.getOrNull() }?.let { tiles[tile] = it }
        }
    }

    Box(modifier.clipToBounds()) {
        Canvas(
            Modifier.fillMaxSize().onSizeChanged { viewport = it }.pointerInput(Unit) {
                detectDragGestures { change, amount ->
                    change.consume()
                    pan += amount
                }
            },
        ) {
            drawRect(Color(0xFF1A1F2B))
            needed.forEach { tile ->
                val image = tiles[tile] ?: return@forEach
                var x = tile.x * tileSize - left
                val world = count * tileSize
                if (x < -tileSize) x += world else if (x > viewport.width) x -= world
                drawImage(
                    image,
                    dstOffset = IntOffset(x.roundToInt(), (tile.y * tileSize - top).roundToInt()),
                    dstSize = IntSize(ceil(tileSize).toInt(), ceil(tileSize).toInt()),
                    colorFilter = Night,
                )
            }
            val car = Offset(viewport.width / 2f + pan.x, viewport.height / 2f + pan.y)
            val r = 13.dp.toPx()
            drawCircle(Color(0x556F97F5), r * 1.7f, car)
            rotate(bearing ?: 0f, car) {
                val arrow = Path().apply {
                    moveTo(car.x, car.y - r)
                    lineTo(car.x + r * .7f, car.y + r * .8f)
                    lineTo(car.x, car.y + r * .4f)
                    lineTo(car.x - r * .7f, car.y + r * .8f)
                    close()
                }
                drawPath(arrow, Color.White)
            }
        }
        Column(Modifier.align(Alignment.CenterEnd)) {
            TextButton(onClick = { if (zoom < 18) { zoom++; pan *= 2f } }) { Text("+", fontSize = 22.sp, color = Color.White) }
            TextButton(onClick = { if (zoom > 4) { zoom--; pan /= 2f } }) { Text("\u2212", fontSize = 22.sp, color = Color.White) }
            if (pan != Offset.Zero) TextButton(onClick = { pan = Offset.Zero }) { Text("Centre", color = Color.White) }
        }
        Text(
            "\u00A9 OpenStreetMap contributors",
            Modifier.align(Alignment.BottomStart).padding(4.dp),
            color = Color(0xFFB7C2D8),
            fontSize = 9.sp,
        )
    }
}
