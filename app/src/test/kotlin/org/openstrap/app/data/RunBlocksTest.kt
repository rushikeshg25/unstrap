package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.openstrap.app.data.db.AppWorkoutRound

class RunBlocksTest {
    @Test fun noRestStartsNextIntervalInTheSameTickWithoutARestCue() {
        val plan = requireNotNull(RunBlocks.parse("60/0,30/10,60/0", false))
        val active = { t: Long -> t - 100 }
        val rounds = listOf(AppWorkoutRound(100, 0, 100))
        val result = Phases.tick(plan, rounds, 100, 160, active)
        assertEquals(Switch.WorkStarts, result.switch)
        assertEquals(160L, result.rounds[0].restEnd)
        assertEquals(Phase.Work(1, 160, 90), Phases.phase(plan, result.rounds, active))
        assertEquals(Switch.RestStarts, Phases.tick(plan, result.rounds, 100, 190, active).switch)
        assertEquals(Switch.WorkStarts, Phases.skip(plan, rounds, 100, 145, active).switch)
        val fixed = requireNotNull(Structure.parse("r:60s/0x2"))
        assertEquals(Switch.WorkStarts, Phases.tick(fixed, rounds, 100, 160, active).switch)
    }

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
