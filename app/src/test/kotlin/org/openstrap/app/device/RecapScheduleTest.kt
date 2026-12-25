package org.openstrap.app.device

import java.time.DayOfWeek
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RecapScheduleTest {
    private val morning = ZonedDateTime.parse("2026-03-23T08:00:00+01:00[Europe/Berlin]")

    @Test fun schedulesOneLocalMorningAcrossDstAndSkipsSentWeeks() {
        fun next(time: ZonedDateTime, sent: Long? = null, retry: Boolean = false) =
            WeeklyRecap.nextCheck(time, DayOfWeek.MONDAY, sent, retry)
        assertEquals(morning, next(morning.minusHours(1)))
        assertEquals(morning.plusHours(1), next(morning, retry = true))
        val following = morning.plusWeeks(1)
        assertEquals(8, following.hour)
        assertEquals(following, next(morning, morning.toLocalDate().minusWeeks(1).toEpochDay()))
        assertEquals(following, next(morning.plusHours(3), retry = true))
        assertEquals(following, next(morning.plusDays(2)))
        assertEquals(morning.minusDays(1), WeeklyRecap.nextCheck(morning.minusDays(1), DayOfWeek.SUNDAY, null, false))
    }
}
