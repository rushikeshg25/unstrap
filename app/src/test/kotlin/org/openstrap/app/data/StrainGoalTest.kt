package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrainGoalTest {
    private val goal = StrainGoal(10f, 11f, 15f, 60f, 180f, false, true)

    @Test fun oneCrossingOnly() {
        val progress = StrainProgress(goal)
        assertFalse(progress.add(180, 0))
        assertTrue(progress.add(180, 60))
        assertFalse(progress.add(180, 60))
        assertEquals(Recovery.strain(10f + 2 * Recovery.trimpMinute(1f)), progress.current.value, 0.001f)
    }

    @Test fun mutedAndAlreadyReachedStayQuiet() {
        assertFalse(StrainProgress(goal.copy(sound = false)).add(180, 60))
        assertFalse(StrainProgress(goal.copy(start = 12f)).add(180, 60))
        assertTrue(goal.forecast(30, 2) > goal.forecast(30, 1))
    }
}
