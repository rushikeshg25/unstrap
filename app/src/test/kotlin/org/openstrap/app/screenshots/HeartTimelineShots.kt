package org.openstrap.app.screenshots

import org.junit.Test
import org.openstrap.app.data.HeartTimeline
import org.openstrap.app.ui.glow.HeartTimelinePanel

class HeartTimelineShots : ScreenshotTest() {
    @Test fun heartTimeline() = shoot("signal", "heart_timeline") {
        val chart = HeartTimeline.build(0, 240, (0L..89L).map { it to 130 }, listOf(120L..179L), listOf(180L..200L))
        HeartTimelinePanel(requireNotNull(chart), true)
    }
}
