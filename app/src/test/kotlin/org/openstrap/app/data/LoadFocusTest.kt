package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoadFocusTest {
    @Test fun monotonyIncludesRestDaysAndWithholdsZeroVariance() {
        assertNull(LoadFocus.monotony(List(7) { 120L }))
        assertEquals(1.0, requireNotNull(LoadFocus.monotony(listOf(0L, 60L))), 0.001)
    }
}
