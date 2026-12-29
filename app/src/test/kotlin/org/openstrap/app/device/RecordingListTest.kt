package org.openstrap.app.device

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingListTest {
    @Test fun snapshotsNeverChangeAcrossPageBoundariesOrRestore() {
        val source = (0..127).toMutableList()
        val first = RecordingList.from(source)
        source.clear()
        val later = (128..3600).fold(first) { rows, i -> rows.append(i) }
        assertEquals((0..127).toList(), first)
        assertEquals((0..3600).toList(), later)
        assertEquals((57..129).toList(), later.subList(57, 130))
    }
}
