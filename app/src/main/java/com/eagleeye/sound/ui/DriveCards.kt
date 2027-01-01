package com.eagleeye.sound.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

/** Trip distance and driving time, kept while the app is running. */
object Trip {
    var metres by mutableFloatStateOf(0f)
    var movingMillis by mutableLongStateOf(0L)
}

class Drive(
    val granted: Boolean,
    val speed: Int?,
    /** Direction of travel in degrees from north, or null before the car has moved. */
    val bearing: Float?,
    val ask: () -> Unit,
    /** Latitude and longitude, or null until the phone knows where it is. */
    val place: Pair<Double, Double>? = null,
)

/** Speed and direction from GPS. Nothing is stored or sent. */
@SuppressLint("MissingPermission")
@Composable
fun rememberDrive(): Drive {
    val context = LocalContext.current
    fun allowed() = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(allowed()) }
    var speed by remember { mutableStateOf<Int?>(null) }
    var bearing by remember { mutableStateOf<Float?>(null) }
    var place by remember { mutableStateOf<Pair<Double, Double>?>(null) }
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
                place = location.latitude to location.longitude
                if (location.hasBearing()) bearing = location.bearing
                // Count only real movement, so GPS noise at a stop adds nothing.
                last?.let {
                    if (kmh > 3) {
                        Trip.metres += it.distanceTo(location)
                        Trip.movingMillis += (location.time - it.time).coerceIn(0L, 5000L)
                    }
                }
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
            // Show the last known spot while GPS is still searching.
            manager.allProviders.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
                ?.let { place = it.latitude to it.longitude }
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener)
        }
        onDispose { manager.removeUpdates(listener) }
    }

    val ask = {
        launcher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
        )
    }
    return Drive(granted, speed, bearing, ask, place)
}

/** The phone's own temperature. The app is offline, so there is no weather reading. */
@Composable
fun rememberPhoneTemperature(): Float? {
    val context = LocalContext.current
    var heat by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                heat = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return heat
}
