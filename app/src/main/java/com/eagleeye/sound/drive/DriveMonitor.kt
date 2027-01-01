package com.eagleeye.sound.drive

/** Decides when to remind the driver. Plain Kotlin, so it can be tested without a phone. */
class DriveMonitor {
    enum class Alert { SEAT_BELT, SPEED }

    private var stoppedSince: Long? = null
    private var beltDue = true
    private var lastSpeedAlert: Long? = null
    private var lastBeltAlert: Long? = null

    /** The driver says the belt is on. Nothing in a phone or this car can sense it. */
    fun confirmBelt() {
        beltDue = false
    }

    /** True while the reminder is still waiting for the driver. */
    var beltPending = false
        private set
        get() = field && beltDue

    fun update(kmh: Int, limit: Int, now: Long): List<Alert> {
        val alerts = mutableListOf<Alert>()
        if (kmh < STOPPED) {
            val since = stoppedSince ?: now.also { stoppedSince = it }
            // A long stop means someone may have got out, so remind again next time.
            if (now - since >= LONG_STOP) {
                beltDue = true
                beltPending = false
                lastBeltAlert = null
            }
        } else {
            stoppedSince = null
            val last = lastBeltAlert
            if (kmh >= MOVING && beltDue && (last == null || now - last >= BELT_REPEAT)) {
                lastBeltAlert = now
                beltPending = true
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
        const val BELT_REPEAT = 20_000L
    }
}
