package com.eagleeye.sound.drive

/** Decides when to remind the driver. Plain Kotlin, so it can be tested without a phone. */
class DriveMonitor {
    enum class Alert { SEAT_BELT, SPEED }

    private var stoppedSince: Long? = null
    private var beltDue = true
    private var lastSpeedAlert: Long? = null

    fun update(kmh: Int, limit: Int, now: Long): List<Alert> {
        val alerts = mutableListOf<Alert>()
        if (kmh < STOPPED) {
            val since = stoppedSince ?: now.also { stoppedSince = it }
            // A long stop means someone may have got out, so remind again next time.
            if (now - since >= LONG_STOP) beltDue = true
        } else {
            stoppedSince = null
            if (kmh >= MOVING && beltDue) {
                beltDue = false
                alerts += Alert.SEAT_BELT
            }
        }
        if (kmh > limit) {
            val last = lastSpeedAlert
            if (last == null || now - last >= REPEAT) {
                lastSpeedAlert = now
                alerts += Alert.SPEED
            }
        }
        return alerts
    }

    private companion object {
        const val STOPPED = 3
        const val MOVING = 8
        const val LONG_STOP = 3 * 60_000L
        const val REPEAT = 90_000L
    }
}
