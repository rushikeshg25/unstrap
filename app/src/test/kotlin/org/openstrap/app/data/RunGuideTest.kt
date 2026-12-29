package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunGuideTest {
    private val plan = RunOptions(5, 300, true, true, 12, true)

    @Test fun negativeSplitPreservesTotalAndRateLimitsWarnings() {
        assertEquals(1500, (0..4).sumOf { plan.target(it) })
        val runner = RunGuide(plan)
        assertNull(runner.check(100, 900f).slow)
        assertEquals(RunGuide.Cue(false, 1), runner.check(130, 1100f))
        assertEquals(RunGuide.Cue(null, null), runner.check(160, 1300f))
        assertEquals(true, runner.check(190, 1330f).slow)
    }

    @Test fun missingGpsAndManualPausesNeverAutoResume() {
        val runner = RunGuide(plan)
        fun stopped(t: Long) = runner.stationary(Route.Point(t, 0.0, 0.0, 4f, speed = 0f))
        assertFalse(stopped(1))
        assertFalse(stopped(19))
        for (t in 20L..30L) assertFalse(stopped(t))
        assertTrue(stopped(31))
        runner.transition(true)
        assertFalse(runner.moving(32, 45))
        assertTrue(runner.moving(38, 53))
        runner.transition(false)
        assertFalse(runner.moving(40, 70))
        assertFalse(runner.moving(45, 80))
    }
}
