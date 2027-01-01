package com.eagleeye.sound.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.roundToInt

/** Trip distance in metres, kept while the app is running. */
private object Trip {
    var metres by mutableFloatStateOf(0f)
}

@Composable
fun DriveCards(hidden: Set<String>, speedLimit: Int) {
    if (CARD_CLOCK !in hidden) ClockCard()
    if (CARD_SPEED !in hidden) SpeedCard(speedLimit)
}

@Composable
private fun ClockCard() {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    var battery by remember { mutableStateOf("") }
    var air by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                val heat = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                battery = "Phone ${level * 100 / scale}%   •   Phone temperature $heat °C" +
                    if (heat >= 42f) "  (hot, move it out of the sun)" else ""
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        // Only a few phones have an air temperature sensor.
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                air = event.values[0]
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensors.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE)?.let {
            sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose {
            context.unregisterReceiver(receiver)
            sensors.unregisterListener(listener)
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(DateFormat.getTimeFormat(context).format(now), style = MaterialTheme.typography.displaySmall)
            Text(DateFormat.getMediumDateFormat(context).format(now))
            Text(battery, style = MaterialTheme.typography.bodyMedium)
            air?.let { Text("Air temperature ${it.roundToInt()} °C") }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun SpeedCard(speedLimit: Int) {
    val context = LocalContext.current
    fun allowed() = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(allowed()) }
    var speed by remember { mutableStateOf<Int?>(null) }
    var heading by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = allowed()
    }

    DisposableEffect(granted) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var last: Location? = null
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val kmh = if (location.hasSpeed()) (location.speed * 3.6f).roundToInt() else 0
                speed = kmh
                if (location.hasBearing()) {
                    val names = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
                    heading = names[((location.bearing + 22.5f) / 45f).toInt() % 8]
                }
                // Count only real movement, so GPS noise at a stop adds nothing.
                last?.let { if (kmh > 3) Trip.metres += it.distanceTo(location) }
                last = location
            }

            @Deprecated("Needed below Android 10")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) {
                speed = null
            }
        }
        if (granted && LocationManager.GPS_PROVIDER in manager.allProviders) {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener)
        }
        onDispose { manager.removeUpdates(listener) }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            if (!granted) {
                Text("Speed and trip use GPS. Nothing is stored or sent.")
                TextButton(onClick = {
                    launcher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    )
                }) { Text("Turn on speed") }
            } else {
                val over = (speed ?: 0) > speedLimit
                Text(
                    "${speed?.toString() ?: "--"} km/h  $heading",
                    style = MaterialTheme.typography.displaySmall,
                    color = if (over) EagleRed else MaterialTheme.colorScheme.onSurface,
                )
                if (over) Text("Slow down. Limit is $speedLimit km/h.", color = EagleRed)
                Text("Trip %.1f km".format(Trip.metres / 1000f))
                TextButton(onClick = { Trip.metres = 0f }) { Text("Reset trip") }
            }
        }
    }
}
