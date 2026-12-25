package org.openstrap.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetAlarmsTest {
    @Test fun identicalRequestsAreSkippedUntilFiredOrChanged() {
        val alarms = WidgetAlarms()
        var calls = 0
        repeat(10) { alarms.change("day", 100, true) { calls++ } }
        alarms.change("stale", 100, true) { calls++ }
        alarms.change("day", 100, false) { calls++ }
        alarms.change("day", 101, false) { calls++ }
        assertEquals(4, calls)
        alarms.delivered("day")
        alarms.change("day", 101, false) { calls++ }
        repeat(2) { alarms.change("day", null, false) { calls++ } }
        assertEquals(6, calls)
    }

    @Test fun anErrorDoesNotSuppressATryOnTheNextRefresh() {
        val alarms = WidgetAlarms()
        var calls = 0
        runCatching { alarms.change("day", 100, true) { error("unavailable") } }
        alarms.change("day", 100, true) { calls++ }
        assertEquals(1, calls)
    }
}
