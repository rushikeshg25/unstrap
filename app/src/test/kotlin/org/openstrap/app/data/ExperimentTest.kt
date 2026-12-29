package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstrap.app.data.db.DayTagRow
import java.time.LocalDate

class ExperimentTest {
    private val day = LocalDate.of(2026, 1, 1)
    private val trial = Experiment(day, "Tea")
    private val rows = (0L..13).map { DayTagRow(day.plusDays(it), "local.${trial.key}=${it < 7}") }
    private val values = (1L..14).associate { day.plusDays(it) to if (it <= 7) 80 else 74 }

    @Test fun matchesFollowingMorningAndStratifies() {
        assertEquals(Contrast(7, 7, 6), trial.compare(rows, emptySet(), values))
        assertNull(trial.compare(rows, rows.take(7).map { it.day }.toSet(), values).delta)
        assertEquals(Contrast(0, 0, null), trial.compare(rows, emptySet(), emptyMap()))
    }

    @Test fun ambiguityIsUnanswered() {
        assertNull(trial.answer(rows.take(1) + DayTagRow(day, "local.${trial.key}=false")))
        assertFalse(Experiment.valid("a=b"))
        assertTrue(Experiment.valid("晚饭"))
    }
}
