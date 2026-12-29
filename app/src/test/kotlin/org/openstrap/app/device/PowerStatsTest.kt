package org.openstrap.app.device

import org.junit.Assert.assertEquals
import org.junit.Test

class PowerStatsTest {
    @Test fun eventsDoNotDoubleCountAndTimeoutBoundsWakeTime() {
        var clock = 1L
        val timer = UsageTimer { clock }
        timer.start(100)
        clock += 30
        timer.start()
        assertEquals(UsageTimer.Reading(1, 30), timer.snapshot())
        clock += 150
        timer.stop()
        timer.stop()
        timer.start()
        clock += 80
        assertEquals(UsageTimer.Reading(2, 180), timer.snapshot())
    }
}
