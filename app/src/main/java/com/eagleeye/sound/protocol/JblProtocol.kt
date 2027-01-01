package com.eagleeye.sound.protocol

/**
 * JBL PartyBox BLE protocol. Frame: AA <command> <length> <payload>, no checksum.
 * Pure Kotlin (no Android imports) so it can be unit tested.
 */
object JblProtocol {
    const val SERVICE_UUID = "65786365-6c70-6f69-6e74-2e636f6d0000"
    const val RX_UUID = "65786365-6c70-6f69-6e74-2e636f6d0001" // speaker -> phone (notify)
    const val TX_UUID = "65786365-6c70-6f69-6e74-2e636f6d0002" // phone -> speaker (write)

    /** 16-bit service-data UUIDs PartyBox speakers put in their advertisement. */
    val DISCOVERY_UUIDS = listOf("fddf", "dffd", "fc69")

    const val MAX_VOLUME = 32
    const val HEADER = 0xAA

    fun frame(command: Int, vararg payload: Int): ByteArray =
        ByteArray(3 + payload.size).also { out ->
            out[0] = HEADER.toByte()
            out[1] = command.toByte()
            out[2] = payload.size.toByte()
            payload.forEachIndexed { i, b -> out[3 + i] = b.toByte() }
        }

    // Player
    fun setVolume(volume: Int) = frame(0x43, 0x00, 0x42, 0x01, volume.coerceIn(0, MAX_VOLUME))
    fun pause() = frame(0x43, 0x00, 0x41, 0x01, 0x01)
    fun play() = frame(0x43, 0x00, 0x41, 0x01, 0x02)
    fun previous() = frame(0x43, 0x00, 0x41, 0x01, 0x03)
    fun next() = frame(0x43, 0x00, 0x41, 0x01, 0x04)

    // Sound
    fun setBass(level: Int) = frame(0x63, level.coerceIn(0, 2))

    /** 3-band EQ. Levels are -2..+2; on the wire +2 is 0 and -2 is 4. */
    fun setEq(bass: Int, mid: Int, treble: Int) =
        frame(0x93, 0x00, 0xC1, 0x01, eqByte(bass), eqByte(mid), eqByte(treble))

    private fun eqByte(level: Int) = 2 - level.coerceIn(-2, 2)

    fun djSound(id: Int) = frame(0x55, id)

    // Lights
    fun lightsSwitch(on: Boolean) = frame(0x33, 0x00, 0x99, 0x01, if (on) 1 else 0)
    fun lightPattern(pattern: Int) = frame(0x33, 0x00, 0x31, 0x01, pattern)
    fun lightColor(rgb: Int) = frame(
        0x33, 0x00, 0x36, 0x01, 0x01, 0x32, 0x03,
        (rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF,
    )

    // Device
    fun stereo(link: Boolean) = frame(0x13, 0x00, 0x39, 0x01, if (link) 1 else 0)
    fun heartbeat() = frame(0xEA)
    fun requestDeviceInfo() = frame(0x11)
    fun requestPlayerInfo() = frame(0x41)
    fun requestLightInfo() = frame(0x31)
    fun requestBass() = frame(0x61)
}

data class Frame(val command: Int, val payload: ByteArray)

/** Splits the notification stream into frames. One notification may hold several, or half of one. */
class FrameReader {
    private var buffer = ByteArray(0)

    fun feed(data: ByteArray): List<Frame> {
        buffer += data
        val frames = mutableListOf<Frame>()
        var start = 0
        while (start < buffer.size) {
            if (buffer[start].toInt() and 0xFF != JblProtocol.HEADER) {
                start++
                continue
            }
            if (buffer.size - start < 3) break
            val length = buffer[start + 2].toInt() and 0xFF
            if (buffer.size - start < 3 + length) break
            frames += Frame(
                buffer[start + 1].toInt() and 0xFF,
                buffer.copyOfRange(start + 3, start + 3 + length),
            )
            start += 3 + length
        }
        buffer = buffer.copyOfRange(start, buffer.size)
        if (buffer.size > 1024) buffer = ByteArray(0) // garbage guard
        return frames
    }

    fun reset() {
        buffer = ByteArray(0)
    }
}

/** What the speaker has told us. null means "not reported". */
data class SpeakerStatus(
    val name: String? = null,
    val firmware: String? = null,
    val battery: Int? = null,
    val charging: Boolean = false,
    val onMains: Boolean = false,
    val playing: Boolean? = null,
    val volume: Int? = null,
    val track: String? = null,
    val artist: String? = null,
) {
    fun apply(frame: Frame): SpeakerStatus {
        val p = frame.payload
        if (p.size < 2) return this
        return when (frame.command) {
            0x12 -> if (p[0].toInt() == 0) applyDevice(tokens(p)) else this
            0x42 -> applyPlayer(tokens(p))
            else -> this
        }
    }

    private fun applyDevice(t: Map<Int, ByteArray>): SpeakerStatus {
        var s = this
        t[0xC1]?.let { s = s.copy(name = text(it)) }
        t[0x41]?.takeIf { it.isNotEmpty() }?.let { v ->
            s = s.copy(firmware = v.joinToString(".") { (it.toInt() and 0xFF).toString() })
        }
        t[0x33]?.firstOrNull()?.let {
            val b = it.toInt() and 0xFF
            s = if (b == 0xF0) s.copy(onMains = true, battery = null)
            else s.copy(battery = (b and 0x7F).coerceAtMost(100), charging = b and 0x80 != 0, onMains = false)
        }
        return s
    }

    private fun applyPlayer(t: Map<Int, ByteArray>): SpeakerStatus {
        var s = this
        t[0x41]?.firstOrNull()?.let { s = s.copy(playing = it.toInt() == 2) }
        t[0x42]?.firstOrNull()?.let { s = s.copy(volume = it.toInt() and 0xFF) }
        t[0x44]?.let { s = s.copy(track = text(it)) }
        t[0x45]?.let { s = s.copy(artist = text(it)) }
        return s
    }

    /** Payload is: device index, then repeated token / length / value. */
    private fun tokens(payload: ByteArray): Map<Int, ByteArray> {
        val out = mutableMapOf<Int, ByteArray>()
        var i = 1
        while (i + 2 <= payload.size) {
            val length = payload[i + 1].toInt() and 0xFF
            if (i + 2 + length > payload.size) break
            out[payload[i].toInt() and 0xFF] = payload.copyOfRange(i + 2, i + 2 + length)
            i += 2 + length
        }
        return out
    }

    private fun text(bytes: ByteArray): String? =
        String(bytes, Charsets.UTF_8).trim { it <= ' ' }.ifEmpty { null }
}
