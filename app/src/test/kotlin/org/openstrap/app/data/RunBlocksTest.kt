package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.openstrap.app.data.db.AppWorkoutRound

class RunBlocksTest {
    @Test fun differentWorkRestLengthsSurviveRestart() {
        val reps = requireNotNull(RunBlocks.parse("60/30,90/20,300/0", true))
        assertEquals(reps, Structure.parse(reps.code))
        val r = AppWorkoutRound(100, 1, 190)
        val active = { t: Long -> t - 100 }
        assertEquals(Phase.Work(1, 190, 180), Phases.phase(reps, listOf(r), active))
        assertEquals(Phase.Rest(1, 280, 200), Phases.phase(reps, listOf(r.copy(workEnd = 280)), active))
        assertNull(RunBlocks.parse("60/10,60/10", false))
        assertNull(RunBlocks.parse("0/10,60/0", false))
        assertEquals("r:400m/90x6", Structure.parse("r:400m/90x6")?.code)
    }
}
