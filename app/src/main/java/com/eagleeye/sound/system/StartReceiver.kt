package com.eagleeye.sound.system

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.eagleeye.sound.MainActivity
import com.eagleeye.sound.data.Store

/** Opens the app when a car screen boots or the phone joins the car's Bluetooth. */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context)
        if (store.paused || !store.startWithCar || !Settings.canDrawOverlays(context)) return
        val wanted = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> true
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                @Suppress("DEPRECATION")
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                device != null && device.address == store.carDevice
            }
            else -> false
        }
        if (wanted) {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(MainActivity.EXTRA_WELCOME, true),
            )
        }
    }
}
