package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstrap.app.data.db.AppWorkout
import org.openstrap.app.data.db.AppWorkoutHeartRate

class RunReviewTest {
    private val run = AppWorkout(0, 1800, SportTypes.OUTDOOR_RUN)
    private val route = (0L..1800).map { Route.Point(it, it / 37000.0, 0.0, 3f) }
    private val heart = (0L until 1800).map { AppWorkoutHeartRate(0, it, if (it < 900) 135 else 145) }

    @Test fun aSteadyRunReportsDriftAndRollingBests() {
        val result = requireNotNull(RunReview.analyze(run, route, heart))
        assertTrue(requireNotNull(result.drift) in 6.8..7.0)
        assertTrue(requireNotNull(result.pace) in 332.0..334.0)
        assertEquals(333L, result.best[1])
        assertNull(result.best[10])
    }

    @Test fun slowerGpsDoesNotInventANegativeSplitOnASteadyRun() {
        // The 900-second midpoint lies between the 896 and 904 second fixes.
        val eightSeconds = route.filter { it.t % 8 == 0L }
        val result = requireNotNull(RunReview.analyze(run, eightSeconds, heart))
        assertEquals(0L, result.split)
        assertEquals(333L, result.best[1])
        assertTrue(requireNotNull(result.drift) in 6.8..7.0)
    }

    @Test fun oneMissedEnduranceFixRetainsOnlyContiguousBests() {
        val fixes = route.filter { it.t % 8 == 0L && it.t != 904L }
        val result = requireNotNull(RunReview.review(run, fixes, heart))
        assertTrue(result.partial)
        assertEquals(333L, result.best[1])
        assertNull(result.best[3])
        assertNull(result.best[5])
        assertNull(result.drift)
        assertNull(result.split)
        val paused = requireNotNull(RunReview.review(run.withPause(800, 1000), route, heart))
        assertTrue(paused.partial)
        assertNull(paused.best[3])
    }

    @Test fun comparisonUsesTheMedianOfSteadyRunsAndRequiresHistory() {
        val rows = listOf(149, 151, 175).map { bpm ->
            requireNotNull(RunReview.review(run, route, heart.map { it.copy(bpm = bpm) }))
        }
        assertNull(RunReview.reference(rows.take(2)))
        assertEquals(151, RunReview.reference(rows))
        assertEquals(150, RunReview.reference(rows + rows.first()))
        assertEquals(2, rows.count { it.near(151) })
    }

    @Test fun onlyIsolatedSecondsAreSuspect() {
        val input = listOf(1L to 140, 2L to 195, 3L to 141, 4L to 182, 5L to 185, 6L to 139)
        assertEquals(setOf(2L), SignalQuality.spikes(input))
        assertTrue(SignalQuality.spikes(input.drop(1)).isEmpty())
        assertTrue(SignalQuality.spikes(input.filter { it.first != 3L }).isEmpty())
    }

    @Test fun pausesHolesAndSparseOrSyncedHeartDataCannotFakeDrift() {
        assertNull(RunReview.analyze(run.withPause(10, 20), route, heart))
        assertNull(RunReview.analyze(run, route.filter { it.t !in 30..90 }, heart))
        assertNull(RunReview.analyze(run, route, heart.take(600) + heart.take(600))?.drift)
        assertNull(RunReview.analyze(run, route, heart.map { it.copy(fromHistory = true) })?.drift)
    }
}
