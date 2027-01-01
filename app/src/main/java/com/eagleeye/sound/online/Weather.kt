package com.eagleeye.sound.online

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

const val USER_AGENT = "EagleEyeSound/1.0 (+https://github.com/muhammadahsan9836/eagle-eye-sound)"

fun fetch(address: String): ByteArray? = runCatching {
    val link = URL(address).openConnection() as HttpURLConnection
    try {
        link.connectTimeout = 8000
        link.readTimeout = 8000
        link.setRequestProperty("User-Agent", USER_AGENT)
        if (link.responseCode == 200) link.inputStream.use { it.readBytes() } else null
    } finally {
        link.disconnect()
    }
}.getOrNull()

/** Outside temperature from Open-Meteo, refreshed every 15 minutes. Sends a rounded position only. */
@Composable
fun rememberOutsideTemperature(enabled: Boolean, place: Pair<Double, Double>?): Float? {
    val spot = place?.let { "latitude=%.2f&longitude=%.2f".format(Locale.US, it.first, it.second) }
    val value by produceState<Float?>(null, enabled, spot) {
        if (!enabled || spot == null) {
            value = null
            return@produceState
        }
        while (true) {
            val read = withContext(Dispatchers.IO) {
                fetch("https://api.open-meteo.com/v1/forecast?$spot&current=temperature_2m")?.let {
                    runCatching {
                        JSONObject(String(it)).getJSONObject("current").getDouble("temperature_2m").toFloat()
                    }.getOrNull()
                }
            }
            if (read != null) value = read
            delay(if (read == null) 60_000L else 15 * 60_000L)
        }
    }
    return value
}
