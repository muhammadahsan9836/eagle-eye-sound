package com.eagleeye.sound.system

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.eagleeye.sound.EagleApp
import com.eagleeye.sound.MainActivity
import com.eagleeye.sound.ble.BleManager

abstract class SpeakerTile : TileService() {
    private val ble: BleManager get() = (application as EagleApp).ble

    protected abstract fun act(ble: BleManager)
    protected abstract fun label(ble: BleManager): String

    override fun onStartListening() = refresh()

    override fun onClick() {
        if (ble.state.value.connected.isEmpty()) {
            openApp()
        } else {
            act(ble)
            refresh()
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.state = if (ble.state.value.connected.isEmpty()) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = label(ble)
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}

class PlayPauseTile : SpeakerTile() {
    override fun act(ble: BleManager) = ble.playPause()
    override fun label(ble: BleManager) = if (ble.state.value.playing) "Pause speaker" else "Play speaker"
}

class VolumeUpTile : SpeakerTile() {
    override fun act(ble: BleManager) = ble.stepVolume(2)
    override fun label(ble: BleManager) = "Vol + (${ble.state.value.setup.volume})"
}

class VolumeDownTile : SpeakerTile() {
    override fun act(ble: BleManager) = ble.stepVolume(-2)
    override fun label(ble: BleManager) = "Vol − (${ble.state.value.setup.volume})"
}
