package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstrap.app.data.db.ActivityMinute
import org.openstrap.app.data.db.AppWorkout

class RunFitnessTest {
    @Test fun steadyTrackAndHills() {
        val line = (0L..600L).map { Route.Point(it, it * 3 / 111195.0, 0.0, 4f, altitude = it / 10.0) }
        val rows = (0L..9L).map { ActivityMinute(it * 60, 150, 0, 0, null) }
        val stats = requireNotNull(RunFitness.technique(line, rows))
        assertEquals(120, stats.stride?.cm)
        assertEquals(60, stats.up)
        assertTrue(requireNotNull(stats.adjusted) < 333)
        assertNull(RunFitness.technique(line, rows.filter { it.timestamp != 60L })?.stride)
        assertNull(RunFitness.technique(line.filter { it.t !in 55L..90L }, rows))
        assertTrue(RunFitness.zones(1500).zipWithNext().all { (a, b) -> a > b })
        val best = RunReview.review(AppWorkout(0, 600, SportTypes.OUTDOOR_RUN), line, emptyList())?.best
        assertEquals(133L, best?.get(400))
        assertEquals(536L, best?.get(1609))
        assertEquals(5, RunFitness.intervalSpread(listOf(65, 60)))
    }
}
