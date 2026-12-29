package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneOffset

class StressReviewTest {
    @Test fun clipsOpenIntervalsAndOmitsExerciseAndGaps() {
        val points = listOf(
            Recovery.ChargePoint(0, 0f, Recovery.State.Relax),
            Recovery.ChargePoint(600, 0f, Recovery.State.ExerciseRecovery),
            Recovery.ChargePoint(1200, 0f, Recovery.State.Stress),
        )
        assertEquals(StressReview.Slice(5, 2), StressReview.hours(points, ZoneOffset.UTC, 1320)[0])
    }

    @Test fun aPartialSampleCrossingAnHourGoesIntoBothHours() {
        val points = listOf(Recovery.ChargePoint(3540, 0f, Recovery.State.Stress))
        val hours = StressReview.hours(points, ZoneOffset.UTC, 3840)
        assertEquals(StressReview.Slice(0, 1), hours[0])
        assertEquals(StressReview.Slice(0, 4), hours[1])
    }

    @Test fun bedtimeWindowWrapsMidnight() {
        val readings = listOf(83000L to 30, 84000L to 36, 85000L to 42)
        assertEquals(36, StressReview.byPeriod(readings, ZoneOffset.UTC, LocalTime.MIDNIGHT).last().mean)
        assertNull(StressReview.summarize(listOf(50)).mean)
    }
}
