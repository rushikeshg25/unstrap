package org.openstrap.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.openstrap.app.data.db.WeighIn
import org.openstrap.app.ui.weight.WeighIns
import org.openstrap.app.ui.weight.WeightActions
import org.openstrap.app.ui.weight.WeightPage
import java.time.LocalDate
import java.time.ZoneOffset

class WeightHistoryShots : ScreenshotTest() {
    @Test fun recentMeasurements() {
        val today = LocalDate.of(2026, 11, 13)
        val entries = listOf(72.4f, 72.6f, 72.3f, 72.7f, 72.8f).mapIndexed { i, kg ->
            WeighIn("sample-$i", today.minusDays(i.toLong()).atTime(7, 15).toEpochSecond(ZoneOffset.UTC), kg)
        }
        val actions = WeightActions({ _, _ -> }, { _, _, _ -> }, {})
        shoot("weight_history", "log", grainy = true) {
            Box(Modifier.fillMaxWidth().height(860.dp)) {
                WeightPage(WeighIns(entries, false, today), PaddingValues(), actions, { null }, {}, ZoneOffset.UTC)
            }
        }
    }
}
