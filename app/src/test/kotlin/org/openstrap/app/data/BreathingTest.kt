package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstrap.app.data.db.DayTagRow
import java.time.LocalDate

class BreathingTest {
    @Test fun damagedBackupCannotMaskAnEarlierBreathingSession() {
        val day = LocalDate.ofEpochDay(0)
        val rows = listOf("60", "1000=60", "2000=61", "9223372036854775807=60", "-9223372036854775808=60")
            .map { DayTagRow(day, "local.breathe.$it") }
        assertEquals(Breathing(1000, 60), Breathing.latest(rows))
        assertNull(Breathing.latest(rows.take(1)))
    }

    @Test fun transitionsAndEvidenceWindows() {
        val session = Breathing(1000, 60)
        assertTrue(session.inhale(3))
        assertEquals(6, session.left(4))
        assertFalse(session.inhale(9))
        assertEquals(4, session.left(10))
        val before = (1..3).map { 1000L - it * 60 to 51 }
        assertNull(session.compare(before))
        val after = (1..3).map { 1060L + it * 60 to 43 }
        assertEquals(51 to 43, session.compare(before + after + (1010L to 90)))
    }
}
