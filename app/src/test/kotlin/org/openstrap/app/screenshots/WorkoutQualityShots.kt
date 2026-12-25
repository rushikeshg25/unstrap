package org.openstrap.app.screenshots

import org.junit.Test
import org.openstrap.app.data.WorkoutQuality
import org.openstrap.app.ui.glow.WorkoutQualityPanel

class WorkoutQualityShots : ScreenshotTest() {
    @Test fun report() = shoot("signal", "workout_quality") {
        WorkoutQualityPanel(WorkoutQuality(3600, 120, 3180, 90, 3000), true, true, 7450f, false)
    }
}
