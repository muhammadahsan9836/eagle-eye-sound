package com.eagleeye.sound.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.eagleeye.sound.data.DjSound
import com.eagleeye.sound.data.EqPreset
import com.eagleeye.sound.data.LightPattern
import com.eagleeye.sound.data.SoundSetup
import com.eagleeye.sound.data.Store
import com.eagleeye.sound.data.balancedVolumes
import com.eagleeye.sound.protocol.JblProtocol
import com.eagleeye.sound.protocol.SpeakerStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class FoundSpeaker(val address: String, val name: String, val signal: Int)

data class SpeakerInfo(
    val address: String,
    val name: String,
    val state: LinkState,
    val status: SpeakerStatus,
    val error: String?,
)

data class HubState(
    val scanning: Boolean = false,
    val found: List<FoundSpeaker> = emptyList(),
    val speakers: List<SpeakerInfo> = emptyList(),
    val setup: SoundSetup = SoundSetup(),
    val playing: Boolean = false,
    val balance: Float = 0f,
    /** Minutes until the speaker is paused, or 0 when the timer is off. */
    val sleepMinutes: Int = 0,
    val message: String? = null,
) {
    val connected: List<SpeakerInfo> get() = speakers.filter { it.state == LinkState.READY }
}

/** Scans, holds up to two speaker links and is the single place that sends commands. */
@SuppressLint("MissingPermission") // every entry point checks hasPermissions()
class BleManager(private val context: Context, private val store: Store) {
    private val handler = Handler(Looper.getMainLooper())
    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private val links = LinkedHashMap<String, SpeakerLink>()

    private val _state = MutableStateFlow(HubState(setup = store.setup))
    val state: StateFlow<HubState> = _state.asStateFlow()

    /** Called after any change, so the widget, tiles and service can refresh. */
    var onChanged: (HubState) -> Unit = {}

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun hasPermissions() = requiredPermissions().all {
        context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }

    private fun blocked(): String? = when {
        adapter == null -> "This phone has no Bluetooth."
        !hasPermissions() -> "Allow the Bluetooth permission first."
        !adapter.isEnabled -> "Turn on Bluetooth first."
        else -> null
    }

    // ---- Scanning ----

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handler.post { add(result) }
        }

        override fun onScanFailed(errorCode: Int) {
            handler.post {
                change { it.copy(scanning = false, message = "Scan failed (code $errorCode). Toggle Bluetooth and retry.") }
            }
        }
    }

    private val stopScanLater = Runnable { stopScan() }

    fun startScan() {
        blocked()?.let { reason -> change { it.copy(message = reason) }; return }
        if (Build.VERSION.SDK_INT in 28..30) {
            val location = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            if (!location.isLocationEnabled) {
                change { it.copy(message = "Turn on Location. This Android version needs it to scan.") }
                return
            }
        }
        val scanner = adapter?.bluetoothLeScanner ?: return
        stopScan()
        change { it.copy(scanning = true, found = emptyList(), message = null) }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(null, settings, scanCallback)
        handler.postDelayed(stopScanLater, 12000)
    }

    fun stopScan() {
        handler.removeCallbacks(stopScanLater)
        if (_state.value.scanning) {
            if (hasPermissions()) adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            change { it.copy(scanning = false) }
        }
    }

    private fun add(result: ScanResult) {
        val record = result.scanRecord ?: return
        val name = record.deviceName ?: result.device.name
        // PartyBox speakers use service *data* (fddf), not the service UUID list.
        val uuids = record.serviceData?.keys.orEmpty() + record.serviceUuids.orEmpty()
        val known = uuids.any { uuid ->
            val text = uuid.uuid.toString()
            text == JblProtocol.SERVICE_UUID ||
                JblProtocol.DISCOVERY_UUIDS.any { text.startsWith("0000$it-") }
        }
        if (!known && name?.contains("partybox", ignoreCase = true) != true) return
        val found = FoundSpeaker(result.device.address, name ?: "PartyBox", result.rssi)
        change { s ->
            s.copy(found = (s.found.filter { it.address != found.address } + found).sortedBy { it.address })
        }
    }

    // ---- Connecting ----

    fun connect(address: String, name: String = "PartyBox") {
        blocked()?.let { reason -> change { it.copy(message = reason) }; return }
        stopScan()
        val current = links[address]
        if (current != null && (current.state == LinkState.READY || current.state == LinkState.CONNECTING)) return
        links.remove(address)?.close()
        val busy = links.values.filter { it.state == LinkState.READY || it.state == LinkState.CONNECTING }
        if (busy.size >= MAX_SPEAKERS) {
            change { it.copy(message = "Two speakers are already connected. Disconnect one first.") }
            return
        }
        val device = adapter?.getRemoteDevice(address) ?: return
        val link = SpeakerLink(context, device, name, ::onLink)
        links[address] = link
        store.lastAddress = address
        change { it.copy(message = null) }
        link.connect()
    }

    fun reconnect() {
        val failed = links.values.filter { it.state != LinkState.READY && it.state != LinkState.CONNECTING }
            .map { it.address to it.name }
        if (failed.isNotEmpty()) {
            failed.forEach { (address, name) -> connect(address, name) }
        } else {
            store.lastAddress?.let { connect(it) } ?: startScan()
        }
    }

    fun disconnect(address: String) {
        links.remove(address)?.close()
        publish()
    }

    private fun onLink(link: SpeakerLink) {
        if (links[link.address] !== link) return
        if (links.size == 1) {
            // With one speaker, follow its own knob and play button.
            val s = link.status
            change {
                it.copy(
                    setup = s.volume?.let { v -> it.setup.copy(volume = v) } ?: it.setup,
                    playing = s.playing ?: it.playing,
                )
            }
        }
        publish()
    }

    private fun publish() = change { s ->
        s.copy(speakers = links.values.map { SpeakerInfo(it.address, it.name, it.state, it.status, it.error) })
    }

    private fun change(block: (HubState) -> HubState) {
        _state.update(block)
        onChanged(_state.value)
    }

    // ---- Commands ----

    private fun ready() = links.values.filter { it.state == LinkState.READY }

    private fun broadcast(frame: ByteArray, key: String? = null) {
        val targets = ready()
        if (targets.isEmpty()) change { it.copy(message = "Connect a speaker first.") }
        targets.forEach { it.send(frame, key) }
    }

    private fun edit(block: (SoundSetup) -> SoundSetup) {
        change { it.copy(setup = block(it.setup), message = null) }
        store.setup = _state.value.setup
    }

    private fun sendVolumes() {
        val targets = ready()
        val s = _state.value
        if (targets.size == 2) {
            val (a, b) = balancedVolumes(s.setup.volume, s.balance)
            targets[0].send(JblProtocol.setVolume(a), "volume")
            targets[1].send(JblProtocol.setVolume(b), "volume")
        } else {
            broadcast(JblProtocol.setVolume(s.setup.volume), "volume")
        }
    }

    fun setVolume(volume: Int) {
        val value = volume.coerceIn(0, store.maxVolume)
        if (value == _state.value.setup.volume) return
        edit { it.copy(volume = value) }
        sendVolumes()
    }

    fun stepVolume(step: Int) = setVolume(_state.value.setup.volume + step)

    fun setBalance(balance: Float) {
        change { it.copy(balance = balance.coerceIn(-1f, 1f)) }
        sendVolumes()
    }

    fun playPause() {
        val play = !_state.value.playing
        broadcast(if (play) JblProtocol.play() else JblProtocol.pause())
        if (ready().isNotEmpty()) change { it.copy(playing = play) }
    }

    fun next() = broadcast(JblProtocol.next())
    fun previous() = broadcast(JblProtocol.previous())

    fun setBass(level: Int) {
        edit { it.copy(bass = level) }
        broadcast(JblProtocol.setBass(level), "bass")
    }

    fun setEq(preset: EqPreset) {
        edit { it.copy(eq = preset) }
        broadcast(JblProtocol.setEq(preset.bass, preset.mid, preset.treble), "eq")
    }

    fun setLights(on: Boolean) {
        edit { it.copy(lightsOn = on) }
        broadcast(JblProtocol.lightsSwitch(on), "lights")
        // Older models have no main switch: pattern 0 means off.
        broadcast(JblProtocol.lightPattern(if (on) _state.value.setup.pattern.id else 0), "pattern")
    }

    fun setPattern(pattern: LightPattern) {
        edit { it.copy(pattern = pattern, lightsOn = true) }
        broadcast(JblProtocol.lightsSwitch(true), "lights")
        broadcast(JblProtocol.lightPattern(pattern.id), "pattern")
    }

    fun setColor(rgb: Int) {
        edit { it.copy(color = rgb) }
        broadcast(JblProtocol.lightColor(rgb), "color")
    }

    fun playSound(sound: DjSound) = broadcast(JblProtocol.djSound(sound.id))

    fun apply(setup: SoundSetup) {
        setBass(setup.bass)
        setEq(setup.eq)
        setColor(setup.color)
        setPattern(setup.pattern)
        if (!setup.lightsOn) setLights(false)
        edit { it.copy(volume = setup.volume.coerceAtMost(store.maxVolume)) }
        sendVolumes()
    }

    fun setMaxVolume(limit: Int) {
        store.maxVolume = limit.coerceIn(1, JblProtocol.MAX_VOLUME)
        if (_state.value.setup.volume > store.maxVolume) setVolume(store.maxVolume)
    }

    private val sleepTick = object : Runnable {
        override fun run() {
            val left = _state.value.sleepMinutes - 1
            if (left <= 0) {
                broadcast(JblProtocol.pause())
                change { it.copy(sleepMinutes = 0, playing = false) }
            } else {
                change { it.copy(sleepMinutes = left) }
                handler.postDelayed(this, 60_000)
            }
        }
    }

    /** Pauses the music after [minutes]. 0 cancels. */
    fun setSleepTimer(minutes: Int) {
        handler.removeCallbacks(sleepTick)
        change { it.copy(sleepMinutes = minutes) }
        if (minutes > 0) handler.postDelayed(sleepTick, 60_000)
    }

    /** Links two speakers that were already paired in stereo once with the official app. */
    fun stereo(link: Boolean) {
        val targets = ready()
        if (targets.size != 2) {
            change { it.copy(message = "Connect two speakers first.") }
            return
        }
        // Secondary first, then main.
        targets[1].send(JblProtocol.stereo(link))
        handler.postDelayed({ targets[0].send(JblProtocol.stereo(link)) }, 300)
        change { it.copy(message = if (link) "Stereo link requested. Wait a few seconds." else "Unlink requested.") }
    }

    /** Battery is not pushed by the speaker, so the dashboard asks now and then. */
    fun refresh() = ready().forEach { it.send(JblProtocol.requestDeviceInfo(), "info") }

    private companion object {
        const val MAX_SPEAKERS = 2
    }
}
