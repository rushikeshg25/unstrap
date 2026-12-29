package org.openstrap.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridPlanTest {
    @Test fun sevenCompletedDatesExcludeTodayAndOutOfPlanSessions() {
        val today = LocalDate.of(2026, 8, 3)
        val plan = HybridPlan(today.plusWeeks(2), 8, 65)
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)
        val ran = setOf(today, today.minusDays(4), today.minusDays(8))
        val review = plan.review(today, days, ran, setOf(today.minusDays(6)))
        assertEquals(HybridPlan.Review(1, 2, 1, 2), review)
        assertTrue(review.missed)
        assertFalse(plan.review(today.minusWeeks(8), days, ran, emptySet()).hasPlan)
    }

    @Test fun raceTaperAndRecoveryNeverStartAnUnwantedSession() {
        val event = LocalDate.of(2026, 8, 16)
        val selected = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.SUNDAY)
        val choice = WeekPlan(WeekPlan.Goal.HybridTen, selected, event, "Push")
        val plan = requireNotNull(HybridPlan.from(WeekPlan.parse(choice.encode())))
        assertEquals(8, plan.weeks)
        assertEquals(HybridPlan.Kind.Rest, plan.day(event.minusDays(1), selected).kind)
        assertEquals(HybridPlan.Kind.Race, plan.day(event, selected).kind)
        assertEquals(HybridPlan.Kind.Rest, plan.day(event.minusWeeks(9), selected).kind)
        val long = plan.day(event.minusWeeks(2), selected)
        assertEquals(HybridPlan.Kind.LongRun, long.kind)
        assertEquals(HybridPlan.Kind.Rest, plan.adapt(long, true, 85, false).kind)
        assertEquals(HybridPlan.Kind.Easy, plan.adapt(long, false, 85, true).kind)
        assertTrue(plan.conflict(HybridPlan.Day(HybridPlan.Kind.Gym), long))
        assertFalse(plan.conflict(HybridPlan.Day(HybridPlan.Kind.Rest), long))
    }
}
