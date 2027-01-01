package com.eagleeye.sound

import com.eagleeye.sound.drive.DriveMonitor
import com.eagleeye.sound.drive.DriveMonitor.Alert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveMonitorTest {
    private val none = emptyList<Alert>()

    @Test
    fun seatBeltRepeatsUntilConfirmed() {
        val m = DriveMonitor()
        assertEquals(none, m.update(0, 100, 0))
        assertEquals(listOf(Alert.SEAT_BELT), m.update(12, 100, 1_000))
        assertTrue(m.beltPending)
        assertEquals(none, m.update(40, 100, 2_000))
        assertEquals(listOf(Alert.SEAT_BELT), m.update(40, 100, 21_000))
        m.confirmBelt()
        assertFalse(m.beltPending)
        assertEquals(none, m.update(40, 100, 60_000))
    }

    @Test
    fun onlyALongStopAsksAgain() {
        val m = DriveMonitor()
        m.update(20, 100, 0)
        m.confirmBelt()
        m.update(0, 100, 10_000)
        assertEquals(none, m.update(20, 100, 60_000))
        m.update(0, 100, 70_000)
        m.update(0, 100, 260_000)
        assertEquals(listOf(Alert.SEAT_BELT), m.update(20, 100, 270_000))
    }

    @Test
    fun speedWarningOnlyAboveLimitAndEvery90Seconds() {
        val m = DriveMonitor()
        m.update(20, 100, 0)
        m.confirmBelt()
        assertEquals(none, m.update(100, 100, 1_000))
        assertEquals(listOf(Alert.SPEED), m.update(101, 100, 2_000))
        assertEquals(none, m.update(110, 100, 60_000))
        assertEquals(listOf(Alert.SPEED), m.update(110, 100, 92_000))
    }
}
