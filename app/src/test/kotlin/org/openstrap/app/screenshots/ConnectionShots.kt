package org.openstrap.app.screenshots

import org.junit.Test
import org.openstrap.app.device.LinkStats
import org.openstrap.app.ui.device.ConnectionReport

class ConnectionShots : ScreenshotTest() {
    @Test fun linkReport() = shoot("signal", "connection") {
        ConnectionReport(LinkStats(1800000000L, null, 2, 13, 42), 1800003000L)
    }
}
