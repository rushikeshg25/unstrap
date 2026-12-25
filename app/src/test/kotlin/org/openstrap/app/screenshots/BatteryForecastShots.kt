package org.openstrap.app.screenshots

import org.junit.Test
import org.openstrap.app.data.BatteryHistory
import org.openstrap.app.data.BatteryPoint
import org.openstrap.app.ui.device.ForecastPanel

class BatteryForecastShots : ScreenshotTest() {
    @Test fun prediction() = shoot("signal", "battery_forecast") {
        val rows = (0..8).map { BatteryPoint(1800000000L + it * 3600, 90 - it, false, false) }
        ForecastPanel(BatteryHistory(rows), rows.last().at)
    }
}
