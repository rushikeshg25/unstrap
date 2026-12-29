package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SleepWeekTest {
    @Test fun opportunityIsElapsedTimeEvenOnAShortNight() {
        val plan = SleepWeek(360, 420, 15)
        val date = LocalDate.of(2026, 3, 8)
        val zone = ZoneId.of("America/New_York")
        val target = date.atTime(7, 0).atZone(zone).toEpochSecond()
        assertEquals(495 * 60L, target - plan.bed(date, zone, 480, 0, false).epochSecond)
        assertEquals(plan, SleepWeek.parse(plan.encode()))
        assertEquals(SleepWeek(), SleepWeek.parse("2000,bad,-1"))
    }
}
