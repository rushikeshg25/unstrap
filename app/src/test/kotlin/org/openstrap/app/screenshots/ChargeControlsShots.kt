package org.openstrap.app.screenshots

import org.junit.Test
import org.openstrap.app.data.ChargePlan
import org.openstrap.app.ui.device.ChargeControls

class ChargeControlsShots : ScreenshotTest() {
    @Test fun reminders() = shoot("signal", "charge_controls") {
        ChargeControls(ChargePlan(22 * 60, 1800000000L)) {}
    }
}
