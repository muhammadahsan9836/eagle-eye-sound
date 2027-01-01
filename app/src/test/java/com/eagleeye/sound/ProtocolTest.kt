package com.eagleeye.sound

import com.eagleeye.sound.data.balancedVolumes
import com.eagleeye.sound.protocol.FrameReader
import com.eagleeye.sound.protocol.JblProtocol
import com.eagleeye.sound.protocol.SpeakerStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ProtocolTest {
    private fun hex(b: ByteArray) = b.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
    private fun bytes(s: String) = s.split(" ").map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun commandFrames() {
        assertEquals("AA 43 04 00 42 01 10", hex(JblProtocol.setVolume(16)))
        assertEquals("AA 43 04 00 42 01 20", hex(JblProtocol.setVolume(99)))
        assertEquals("AA 43 04 00 41 01 01", hex(JblProtocol.pause()))
        assertEquals("AA 43 04 00 41 01 02", hex(JblProtocol.play()))
        assertEquals("AA 13 04 00 39 01 01", hex(JblProtocol.stereo(true)))
        assertEquals("AA EA 00", hex(JblProtocol.heartbeat()))
        assertEquals("AA 93 06 00 C1 01 00 02 04", hex(JblProtocol.setEq(2, 0, -2)))
        assertEquals("AA 33 09 00 36 01 01 32 03 FF 80 00", hex(JblProtocol.lightColor(0xFF8000)))
    }

    @Test
    fun readerHandlesSplitAndJoinedFrames() {
        val reader = FrameReader()
        assertEquals(0, reader.feed(bytes("AA 42 04 00")).size)
        val frames = reader.feed(bytes("42 01 0A AA 00 02 43 00"))
        assertEquals(listOf(0x42, 0x00), frames.map { it.command })
        assertEquals(10, SpeakerStatus().apply(frames[0]).volume)
    }

    @Test
    fun batteryAndFirmware() {
        val frame = FrameReader().feed(bytes("AA 12 09 00 33 01 D5 41 03 02 01 05")).single()
        val status = SpeakerStatus().apply(frame)
        assertEquals(85, status.battery)
        assertEquals(true, status.charging)
        assertEquals("2.1.5", status.firmware)
    }

    @Test
    fun balance() {
        assertEquals(20 to 20, balancedVolumes(20, 0f))
        assertEquals(0 to 20, balancedVolumes(20, 1f))
        assertEquals(20 to 10, balancedVolumes(20, -0.5f))
    }
}
