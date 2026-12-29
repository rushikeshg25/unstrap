package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.data.Calibration
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.presentation.DayWords

@Composable
internal fun CalibrationPanel(history: TrainingHistory, result: RecoveryResult) {
    val report = remember(history, result) { Calibration.compare(history, result.mornings) }
    TrainingNote(stringResource(R.string.compare_samples, report.pairs, report.checkIns))
    report.difference?.let { TrainingTitle(stringResource(R.string.compare_gap, it)) }
        ?: TrainingNote(stringResource(R.string.compare_thin))
    report.change?.let { TrainingNote(stringResource(R.string.compare_shift, it)) }
    TrainingNote(stringResource(R.string.compare_key))
    result.mornings.asReversed().forEach { row ->
        val values = listOf(row.score, row.strap, history.feelings[row.day]).joinToString(" / ") { it?.toString() ?: "…" }
        FactRow(DayWords.dayMonthYear(row.day), values)
    }
}
