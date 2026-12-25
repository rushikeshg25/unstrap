package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChargeForecastTest {
    private fun sample(hour: Int, percent: Int, plugged: Boolean = false, fresh: Boolean = false) =
        BatteryPoint(hour * 3600L, percent, plugged, false, fresh)

    @Test fun ignoresChargingGapsAndReconnectionJumps() {
        val points = listOf(sample(0, 80), sample(3, 77), sample(4, 90, true), sample(5, 100),
            sample(16, 55), sample(17, 30, fresh = true), sample(20, 27))
        val f = requireNotNull(ChargeForecast.estimate(BatteryHistory(points), 21 * 3600))
        assertEquals(47 * 3600L, f.emptyAt)
        assertEquals(37 * 3600L, f.reserveAt)
        assertEquals(24.0, f.dailyDrop, 0.01)
    }

    @Test fun workoutBoundariesCannotRefreshAnOldReading() {
        val last = sample(7, 83)
        val log = BatteryHistory(listOf(sample(0, 90), last, last.copy(at = 16 * 3600, training = true)))
        assertNull(ChargeForecast.estimate(log, 16 * 3600))
    }

    @Test fun insufficientEvidenceStaleReadingsAndChargingHaveNoPrediction() {
        val start = sample(0, 90)
        fun predict(p: BatteryPoint, now: Long = p.at) = ChargeForecast.estimate(BatteryHistory(listOf(start, p)), now)
        assertNull(predict(sample(1, 80)))
        assertNull(predict(sample(7, 89)))
        assertNull(predict(sample(7, 83), 17 * 3600))
        assertNull(predict(sample(7, 83), 0))
        assertNull(predict(sample(7, 83, true)))
        assertNull(predict(sample(7, 83, fresh = true)))
    }
}
