package org.openstrap.app.data

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.DayTagRow

class StrengthCoachTest {
    private fun row(index: Int, reps: Int = 10) = AppWorkoutSet(index.toLong(), 0, index.toLong(), index + 1L,
        exercise = "Bench", weightKg = 60f, reps = reps)
    @Test fun noInventedPlates() {
        assertEquals(listOf(25.0, 15.0), StrengthCoach.perSide(100.0, 20.0))
        assertNull(StrengthCoach.perSide(32.0, 20.0))
        assertNull(StrengthCoach.perSide(Double.NaN, 20.0))
        assertEquals(listOf(40.0, 60.0, 80.0), StrengthCoach.warmup(100.0, 20.0))
    }

    @Test fun plateausAndSecondaryCreditExcludeWarmups() {
        val rows = (1..3).map { row(it) }
        val today = LocalDate.ofEpochDay(0)
        val history = TrainingHistory(today, emptyMap(), emptyMap(), emptyList(), ZoneOffset.UTC)
        assertEquals(StrengthCoach.Advice.Plateau, StrengthCoach.progress(rows, emptyList())?.advice)
        val tags = listOf(DayTagRow(today, "local.${SetPlan.key(rows[0])}=Warm"))
        assertEquals(1.0, StrengthCoach.volume(Muscle.Arms, history, rows, tags, mapOf("bench" to 0)).weekly, 0.001)
        assertEquals(2.0, StrengthCoach.volume(Muscle.Chest, history, rows, tags, mapOf("bench" to 0)).weekly, 0.001)
        assertEquals(StrengthCoach.Advice.AddRep, StrengthCoach.progress(rows, tags)?.advice)
        assertEquals(Gym.groups.size, StrengthCoach.secondary.size)
    }
}
