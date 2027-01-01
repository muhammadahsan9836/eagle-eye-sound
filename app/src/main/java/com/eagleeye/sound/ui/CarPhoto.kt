package com.eagleeye.sound.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CarPhoto(val image: ImageBitmap?, val pick: () -> Unit)

private fun file(context: Context) = File(context.filesDir, "car_photo")

/** Copies the chosen picture into the app, so it stays after a restart. */
private fun save(context: Context, uri: Uri): Boolean = runCatching {
    context.contentResolver.openInputStream(uri)!!.use { input ->
        file(context).outputStream().use { input.copyTo(it) }
    }
}.isSuccess

private fun load(context: Context): ImageBitmap? {
    val path = file(context).takeIf { it.exists() }?.path ?: return null
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, size)
    var sample = 1
    while (size.outWidth / sample > 1600 || size.outHeight / sample > 1600) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

@Composable
fun rememberCarPhoto(): CarPhoto {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by rememberSaveable { mutableIntStateOf(0) }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                if (withContext(Dispatchers.IO) { save(context, uri) }) version++
            }
        }
    }
    LaunchedEffect(version) { image = withContext(Dispatchers.IO) { load(context) } }
    return CarPhoto(image) {
        runCatching { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
}
