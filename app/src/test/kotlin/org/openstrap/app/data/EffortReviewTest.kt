package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EffortReviewTest {
    @Test fun effortDifferenceNeedsBothGroups() {
        val low = List(5) { 64 to 7.0 }
        val high = List(5) { 65 to 6.0 }
        assertNull(EffortReview.compare(low + high.drop(1)).difference)
        assertEquals(EffortReview(5, 5, 1.0), EffortReview.compare(low + high))
    }
}
