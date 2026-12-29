package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeekPlanTest {
    @Test fun taperAndRecoveryNeverRewritePreferences() {
        val day = LocalDate.of(2026, 12, 28)
        val plan = WeekPlan(WeekPlan.Goal.Five, setOf(day.dayOfWeek), day.plusDays(2), "A|B")
        assertEquals(plan, WeekPlan.parse(plan.encode()))
        assertEquals(WeekPlan.Session.Easy, plan.session(day, day, false, false))
        assertEquals(WeekPlan.Session.Rest, plan.session(day, day, false, true))
        assertEquals(WeekPlan.Session.Event, plan.session(day.plusDays(2), day, false, false))
        assertTrue(plan.toggle(day.dayOfWeek).days.isEmpty())
        assertEquals(WeekPlan(), WeekPlan.parse("broken"))
    }
}
