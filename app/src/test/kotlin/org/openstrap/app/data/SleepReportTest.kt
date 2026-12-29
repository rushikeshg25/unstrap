package org.openstrap.app.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.openstrap.app.data.db.HeartRateSample
import org.openstrap.app.data.db.SleepSession
import org.openstrap.app.data.db.SleepStage

class SleepReportTest {
    @Test fun gapsDontMakeSleepAndNoSensorIsNotPerfectSleep() {
        val s = SleepSession(0, 3600, awakeMinutes = 10)
        val stages = listOf(SleepStage(0, 600, 0, 1), SleepStage(600, 1200, 0, 0), SleepStage(1200, 3600, 0, 2))
        val hr = (0L..59).map { HeartRateSample(it * 60, if (it < 30) 70 else 50) }
        val n = NightDetail.calculate(s, stages, hr, emptyList())
        assertEquals(83, n.efficient)
        assertEquals(2400L, n.longest)
        assertEquals(1, n.interruptions)
        assertEquals(listOf(70, 50), n.pulse)
        assertEquals(100, n.coverage)
        assertNull(NightDetail.calculate(s, stages.drop(1), hr, emptyList()).longest)
        val endingAwake = stages.take(2) + SleepStage(1200, 3600, 0, 0)
        assertEquals(0, NightDetail.calculate(s, endingAwake, hr, emptyList()).interruptions)
        assertNull(SleepReport.asleep(s.copy(awakeMinutes = null)))
    }

    @Test fun sameYearDifferentMonthsAndSmallSamples() {
        val jan = LocalDate.of(2026, 1, 31)
        val night = SleepSession(0, 3600, awakeMinutes = 10)
        val report = SleepReport(mapOf(jan to night, jan.plusDays(1) to night), emptySet(), mapOf(jan to 600L),
            emptyMap(), emptyList(), ZoneOffset.UTC)
        assertEquals(1, report.window(YearMonth.from(jan), false)?.n)
        assertEquals(2, report.window(YearMonth.from(jan), true)?.n)
        assertNull(report.following(emptySet()))
        assertNull(report.runComparison())
    }
}
