package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.openstrap.app.data.HeartTimeline.Source
import org.openstrap.app.data.db.WorkoutHeartRate

class HeartTimelineTest {
    @Test fun trimsOverlapsAndPausesUseTheRightBounds() {
        val t = requireNotNull(HeartTimeline.build(50, 125, listOf(49L to 100, 60L to 120, 60L to 111,
            61L to 0, 95L to 89, 125L to 90), listOf(0L..119L), listOf(90L..95L, 94L..99L)))
        assertEquals(1, t.seconds(Source.Live))
        assertEquals(60, t.seconds(Source.Synced))
        assertEquals(9, t.seconds(Source.Paused))
        assertEquals(5, t.seconds(Source.Missing))
        assertEquals(Source.Live, t.at(10))
        assertEquals(Source.Synced, t.at(49))
    }

    @Test fun strapOnlyReadingsAreSyncedAtTheirActualTimes() {
        val t = requireNotNull(HeartTimeline.build(0, 60, emptyList(), emptyList(), emptyList(),
            listOf(WorkoutHeartRate(0, 1, 100), WorkoutHeartRate(0, 2, 0), WorkoutHeartRate(0, 65, 100))))
        assertEquals(1, t.seconds(Source.Synced))
        assertEquals(59, t.seconds(Source.Missing))
    }

    @Test fun invalidImportsCannotAllocateAnUnboundedChart() {
        for (end in listOf(0L, -1L, Long.MAX_VALUE)) {
            assertNull(HeartTimeline.build(0, end, emptyList(), emptyList(), emptyList()))
        }
    }
}
