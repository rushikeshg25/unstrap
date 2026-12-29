package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetPlanTest {
    @Test fun legacyPlansAndComplexPlansSurviveRestore() {
        assertEquals("Gym|0,1", Routine.parse("Gym|0,1")?.encode())
        val plan = requireNotNull(Routine.parse("Gym|0:Warm:60,1:Super:90,3:Drop:90,16:Failure:180"))
        assertEquals(plan, Routine.parse(plan.encode()))
        assertEquals(0L, plan.plan(1).rest())
        assertEquals(0L, plan.plan(2).rest())
        assertEquals(180L, plan.plan(3).rest())
        assertNull(Routine.parse("Gym|0:Warm:-1"))
        assertNull(Routine.parse("Gym|1:Unknown:90"))
        assertEquals(Gym.groups.size, Strength.LIFT_IDS.size)
    }
}
