package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathingTest {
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
