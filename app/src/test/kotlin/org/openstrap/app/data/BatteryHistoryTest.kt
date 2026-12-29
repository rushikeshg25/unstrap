package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryHistoryTest {
    private val start = BatteryPoint(1, 88, false, true, true)

    @Test fun observesSessionsAndSkipsDisconnectedOrChargingDrops() {
        val log = BatteryHistory().append(start)
            .append(BatteryPoint(51, 85, false, false))
            .append(BatteryPoint(60, 85, true, false))
            .append(BatteryPoint(120, 91, false, true))
            .append(BatteryPoint(300, 74, false, true, true))
            .append(BatteryPoint(330, 74, true, false))
        assertEquals(3, log.trainingDrop())
        assertEquals(listOf(true, false), log.charges().map { it.finished })
        assertEquals(91, log.charges().first().last.level)
        assertEquals(log, BatteryHistory.decode("bad;" + log.encode()))
    }

    @Test fun countsTheDropUntilChargingStarts() {
        val history = BatteryHistory().append(start)
            .append(BatteryPoint(50, 80, true, true))
            .append(BatteryPoint(70, 78, false, false))
        assertEquals(8, history.trainingDrop())
    }

    @Test fun legacyHistoryCompactsOnTheNextChange() {
        val old = (0 until 768).joinToString(";") { "${1800000000L + it},${it % 101},false,true,true" }
        val history = BatteryHistory.decode(old)
        val compact = history.encode()
        assertEquals(768, history.points.size)
        assertEquals(history, BatteryHistory.decode(compact))
        org.junit.Assert.assertTrue(compact.length * 2 < old.length)
        assertEquals(emptyList<BatteryPoint>(), BatteryHistory.decode("1.-2;-.0;99999999.zzz").points)
    }

    @Test fun boundsHistoryAndHandlesDeviceClockChanges() {
        val history = BatteryHistory().append(start).append(start.copy(at = 2, newLink = false))
        assertEquals(1, history.points.size)
        assertEquals(history, history.append(start.copy(level = 101)))
        val later = history.append(start.copy(at = 31L * 86400))
        assertEquals(1, later.points.size)
        assertEquals(listOf(start), later.append(start).points)
    }
}
