package org.openstrap.app.data

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargePlanTest {
    private val now = ZonedDateTime.parse("2026-03-28T22:30:00+01:00[Europe/Berlin]")

    @Test fun oneTimePlanAndDailyLocalBedtimeAcrossDaylightSaving() {
        assertNull(ChargePlan().next(now))
        val workout = ChargePlan.upcoming(22 * 60 + 45, now)
        val p = ChargePlan(23 * 60, workout.toEpochSecond())
        assertEquals(p, ChargePlan.decode(p.encode()))
        val first = p.next(now)!!
        assertFalse(first.sleep)
        val remaining = p.checked(first)
        assertNull(remaining.workout)
        val bed = remaining.next(now)!!
        assertTrue(bed.sleep)
        val next = remaining.checked(bed).next(now)!!
        assertEquals(23 * 3600L, next.target - bed.target)
        assertEquals(now.plusDays(1).withHour(7).withMinute(0), ChargePlan.upcoming(7 * 60, now))
    }

    @Test fun warnsOnlyForAnUpcomingEventWithFreshDischargingEvidence() {
        val at = now.toEpochSecond()
        val sleep = ChargePlan.Check(at + 1800, true)
        val session = sleep.copy(sleep = false)
        fun log(percent: Int, charging: Boolean = false) = BatteryHistory(listOf(
            BatteryPoint(at - 21600, percent + 6, false, false), BatteryPoint(at, percent, charging, false),
        ))
        assertTrue(sleep.lowBattery(log(16), at))
        assertFalse(session.lowBattery(log(16), at))
        assertTrue(session.lowBattery(log(9), at))
        assertFalse(sleep.lowBattery(log(5, true), at))
        assertFalse(sleep.lowBattery(log(5), sleep.target))
        assertFalse(sleep.lowBattery(log(5), sleep.due - 1))
        assertFalse(sleep.lowBattery(BatteryHistory(), at))
        assertFalse(sleep.lowBattery(BatteryHistory(listOf(BatteryPoint(at - 36000, 3, false, false))), at))
    }
}
