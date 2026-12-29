package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CalibrationTest {
    @Test fun missingScoresNeverCountAsZero() {
        val day = LocalDate.of(2026, 1, 31)
        val history = TrainingHistory(day, emptyMap(), mapOf(day to 2), emptyList(), ZoneOffset.UTC)
        val rows = (0L..27).map { Morning(day.minusDays(it), if (it < 14) 60 else 80, 70, null) }
        assertEquals(Calibration(28, 10, 1, -20), Calibration.compare(history, rows))
        val thin = rows.take(4) + Morning(day.minusDays(4), null, 65, null)
        assertEquals(Calibration(4, null, 1, null), Calibration.compare(history, thin))
    }
}
