package org.openstrap.app.screenshots

import org.junit.Test
import org.openstrap.app.data.BatteryHistory
import org.openstrap.app.data.BatteryPoint
import org.openstrap.app.ui.device.BatteryHistoryPanel

class BatteryHistoryShots : ScreenshotTest() {
    @Test fun history() = shoot("signal", "battery_history") {
        val samples = listOf(54, 49, 43, 35, 21, 66, 100, 87, 75)
        val log = samples.mapIndexed { i, level -> BatteryPoint(1800000000L + i * 3600, level, i in 4..5, i == 3) }
        BatteryHistoryPanel(BatteryHistory(log))
    }
}
