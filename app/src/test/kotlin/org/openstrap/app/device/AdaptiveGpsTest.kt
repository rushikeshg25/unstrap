package org.openstrap.app.device

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openstrap.app.data.GpsRate
import org.openstrap.app.data.Route

class AdaptiveGpsTest {
    private fun point(t: Int, direction: Float = 359f, speed: Float = 3f, accuracy: Float = 4f) =
        Route.Point(t.toLong(), t / 37000.0, 1.0, accuracy, speed = speed, bearing = direction)

    @Test fun steadyRunBacksOffAndReturnsToPrecisionOnTurnAndBadFix() {
        val gps = AdaptiveGps(false)
        for (i in 0..23) assertEquals(GpsRate.Precision, gps.next(point(i)))
        assertEquals(GpsRate.Balanced, gps.next(point(24, direction = 1f)))
        assertEquals(GpsRate.Precision, gps.next(point(27, direction = 50f)))
        for (i in 28..54) gps.next(point(i))
        assertEquals(GpsRate.Balanced, gps.next(point(55)))
        assertEquals(GpsRate.Precision, gps.next(point(58, accuracy = 21f)))
    }

    @Test fun slowerWalkRestartsAfterLongGap() {
        val gps = AdaptiveGps(true)
        for (i in 0..23) gps.next(point(i, speed = 1f))
        assertEquals(GpsRate.Endurance, gps.next(point(24, speed = 1f)))
        assertEquals(GpsRate.Precision, gps.next(point(40, speed = 1f)))
    }
}
