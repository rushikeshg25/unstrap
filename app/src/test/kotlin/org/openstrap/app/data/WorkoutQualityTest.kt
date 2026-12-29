package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutQualityTest {
    @Test fun savedFixesAreDistinctAndInsideActiveTime() {
        val timeline = HeartTimeline.build(10, 20, listOf(12L to 80), listOf(18L..70L), listOf(14L..16L))!!
        val points = (0L..25L).map { Route.Point(it, 1.0, 1.0, if (it == 17L) 200f else 5f) }
        assertEquals(WorkoutQuality(8, 5, 1, 2, 7), WorkoutQuality.measure(timeline, points + points))
        assertEquals(null, WorkoutQuality.measure(timeline, null).gpsSeconds)
        assertEquals(0, WorkoutQuality.measure(timeline, emptyList()).gpsSeconds)
    }

    @Test fun syncedCoverageDoesNotBecomeLiveOrAnInferredDisconnect() {
        val q = WorkoutQuality(180, 0, 120, 0, null)
        assertEquals(60, q.recovered)
        assertEquals(WorkoutQuality.Advice.Recovered, q.advice)
        assertEquals(WorkoutQuality.Advice.Gap, q.copy(missing = 1).advice)
        assertEquals(WorkoutQuality.Advice.Live, q.copy(live = 180).advice)
    }

    @Test fun pausesBreakGapsAndNeverCountAsMissing() {
        val t = HeartTimeline.build(5, 95, emptyList(), emptyList(), listOf(40L..60L))!!
        assertEquals(WorkoutQuality(70, 70, 0, 35, null), WorkoutQuality.measure(t, null))
        val all = HeartTimeline.build(5, 95, emptyList(), emptyList(), listOf(0L..100L))!!
        assertEquals(0, WorkoutQuality.measure(all, null).active)
    }
}
