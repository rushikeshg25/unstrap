package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutRemindersTest {
    @Test fun overlappingCuesDoNotRepeatOnPauseOrRestore() {
        val reminders = WorkoutReminders.parse("15,30")
        val timer = ReminderClock(reminders, 0)
        assertTrue(timer.advance(900))
        assertEquals(ReminderClock.Cue.Drink, timer.notice.value)
        assertFalse(timer.advance(900))
        assertTrue(timer.advance(1805))
        assertEquals(ReminderClock.Cue.Both, timer.notice.value)
        assertFalse(ReminderClock(reminders, 1805).advance(1810))
        assertFalse(timer.advance(1840))
        assertNull(timer.notice.value)
        assertFalse(WorkoutReminders.parse("-1,3").enabled)
    }
}
