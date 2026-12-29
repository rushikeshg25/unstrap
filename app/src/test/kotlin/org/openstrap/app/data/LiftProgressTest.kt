package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.openstrap.app.data.db.AppWorkoutSet

class LiftProgressTest {
    @Test fun estimatesOnlySupportedSets() {
        val row = AppWorkoutSet(1, 0, 2, 5, exercise = "test", reps = 8, weightKg = 60f)
        assertEquals(80f, requireNotNull(LiftProgress.estimate(row, 2)), 0.01f)
        assertNull(LiftProgress.estimate(row, 3))
        assertNull(LiftProgress.estimate(row.copy(weightKg = 0f), null))
        assertNull(LiftProgress.estimate(row.copy(end = null), null))
        assertEquals(60f, LiftProgress.estimate(row.copy(reps = 1), 0))
    }
}
