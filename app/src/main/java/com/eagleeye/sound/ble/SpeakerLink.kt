package com.eagleeye.sound.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.eagleeye.sound.protocol.FrameReader
import com.eagleeye.sound.protocol.JblProtocol
import com.eagleeye.sound.protocol.SpeakerStatus
import java.util.UUID

enum class LinkState { CONNECTING, READY, FAILED, DISCONNECTED }

/**
 * One GATT connection to one speaker.
 * Every callback is moved to the main thread, so no locking is needed.
 * Commands are sent one at a time, as Android and the speaker require.
 */
@SuppressLint("MissingPermission") // the UI asks for permission before a link is created
class SpeakerLink(
    private val context: Context,
    val device: BluetoothDevice,
    val name: String,
    private val onChange: (SpeakerLink) -> Unit,
) {
    var state = LinkState.CONNECTING
        private set
    var status = SpeakerStatus()
        private set
    var error: String? = null
        private set

    val address: String get() = device.address

    private val handler = Handler(Looper.getMainLooper())
    private var gatt: BluetoothGatt? = null
    private var tx: BluetoothGattCharacteristic? = null
    private val reader = FrameReader()
    private val queue = ArrayDeque<Pair<String?, ByteArray>>()
    private val descriptors = ArrayDeque<BluetoothGattDescriptor>()
    private var writing = false
    private var discovering = false
    private var retried = false

    private val connectTimeout = Runnable { fail("The speaker did not answer. Close other speaker apps and try again.") }
    private val writeTimeout = Runnable { writing = false; drain() }
    private val mtuTimeout = Runnable { discover() }
    private val heartbeat = object : Runnable {
        override fun run() {
            send(JblProtocol.heartbeat(), "heartbeat")
            handler.postDelayed(this, HEARTBEAT_MS)
        }
    }

    fun connect() {
        state = LinkState.CONNECTING
        error = null
        onChange(this)
        handler.postDelayed(connectTimeout, CONNECT_TIMEOUT_MS)
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        if (gatt == null) fail("Bluetooth could not start a connection.")
    }

    /** A newer frame with the same [key] replaces a waiting one (used while dragging volume). */
    fun send(frame: ByteArray, key: String? = null) {
        if (state != LinkState.READY) return
        if (key != null) queue.removeAll { it.first == key }
        queue.addLast(key to frame)
        drain()
    }

    fun close() {
        release()
        state = LinkState.DISCONNECTED
        onChange(this)
    }

    private fun fail(message: String) {
        release()
        state = LinkState.FAILED
        error = message
        onChange(this)
    }

    private fun release() {
        handler.removeCallbacksAndMessages(null)
        queue.clear()
        descriptors.clear()
        writing = false
        discovering = false
        reader.reset()
        tx = null
        gatt?.let { it.disconnect(); it.close() }
        gatt = null
    }

    @Suppress("DEPRECATION")
    private fun drain() {
        if (writing) return
        val g = gatt ?: return
        val characteristic = tx ?: return
        val (_, frame) = queue.removeFirstOrNull() ?: return
        val noResponse = characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
        val type = if (noResponse) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        writing = true
        val started = if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(characteristic, frame, type) == 0
        } else {
            characteristic.writeType = type
            characteristic.value = frame
            g.writeCharacteristic(characteristic)
        }
        // If Android refused the write, or never calls back, carry on after a short wait.
        handler.postDelayed(writeTimeout, if (started) 1500L else 100L)
    }

    private fun discover() {
        handler.removeCallbacks(mtuTimeout)
        if (discovering) return
        discovering = true
        if (gatt?.discoverServices() != true) fail("Could not read the speaker's services.")
    }

    private fun setUp(g: BluetoothGatt) {
        val service = g.getService(UUID.fromString(JblProtocol.SERVICE_UUID))
        val all = service?.characteristics ?: g.services.flatMap { it.characteristics }
        tx = all.firstOrNull { it.uuid == UUID.fromString(JblProtocol.TX_UUID) }
        if (tx == null) {
            fail("This device has no PartyBox control channel.")
            return
        }
        // Some speakers have no notification descriptor and push data anyway.
        // Pro models notify on the TX characteristic, so subscribe to both.
        val notify = all.filter {
            it.uuid == UUID.fromString(JblProtocol.RX_UUID) ||
                (it.uuid == UUID.fromString(JblProtocol.TX_UUID) &&
                    it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0)
        }
        notify.forEach { characteristic ->
            g.setCharacteristicNotification(characteristic, true)
            characteristic.getDescriptor(CCCD)?.let { descriptors.addLast(it) }
        }
        writeNextDescriptor()
    }

    @Suppress("DEPRECATION")
    private fun writeNextDescriptor() {
        val g = gatt ?: return
        val descriptor = descriptors.removeFirstOrNull()
        if (descriptor == null) {
            ready()
            return
        }
        val value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        val started = if (Build.VERSION.SDK_INT >= 33) {
            g.writeDescriptor(descriptor, value) == 0
        } else {
            descriptor.value = value
            g.writeDescriptor(descriptor)
        }
        if (!started) writeNextDescriptor()
    }

    private fun ready() {
        handler.removeCallbacks(connectTimeout)
        state = LinkState.READY
        onChange(this)
        send(JblProtocol.requestDeviceInfo())
        send(JblProtocol.requestPlayerInfo())
        send(JblProtocol.requestLightInfo())
        send(JblProtocol.requestBass())
        handler.postDelayed(heartbeat, HEARTBEAT_MS)
    }

    private fun receive(data: ByteArray) {
        var next = status
        reader.feed(data).forEach { next = next.apply(it) }
        if (next != status) {
            status = next
            onChange(this)
        }
    }

    private fun onMain(source: BluetoothGatt, block: () -> Unit) {
        handler.post { if (source === gatt) block() } // ignore callbacks from a closed connection
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, code: Int, newState: Int) = onMain(g) {
            if (newState == BluetoothProfile.STATE_CONNECTED && code == BluetoothGatt.GATT_SUCCESS) {
                if (g.requestMtu(512)) handler.postDelayed(mtuTimeout, 2000) else discover()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || code != BluetoothGatt.GATT_SUCCESS) {
                if (state == LinkState.CONNECTING && !retried) {
                    // Android often fails the first try (error 133). One retry fixes most cases.
                    retried = true
                    release()
                    handler.postDelayed({ connect() }, 600)
                } else {
                    fail(
                        if (state == LinkState.READY) "Connection lost."
                        else "Could not connect (code $code). The speaker allows only one control app at a time.",
                    )
                }
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, code: Int) = onMain(g) { discover() }

        override fun onServicesDiscovered(g: BluetoothGatt, code: Int) = onMain(g) {
            if (code == BluetoothGatt.GATT_SUCCESS) setUp(g) else fail("Could not read the speaker's services.")
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, code: Int) =
            onMain(g) { writeNextDescriptor() }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, code: Int) = onMain(g) {
            handler.removeCallbacks(writeTimeout)
            writing = false
            drain()
        }

        @Deprecated("Used below Android 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) {
                val copy = c.value?.copyOf() ?: return
                onMain(g) { receive(copy) }
            }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            val copy = value.copyOf()
            onMain(g) { receive(copy) }
        }
    }

    private companion object {
        const val HEARTBEAT_MS = 5000L
        const val CONNECT_TIMEOUT_MS = 20000L
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
