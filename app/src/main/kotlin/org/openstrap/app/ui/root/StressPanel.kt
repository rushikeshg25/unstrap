package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.StressReview
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.presentation.TimeOfDay
import java.time.LocalTime

@Composable
internal fun StressPanel(history: TrainingHistory, recovery: RecoveryResult, now: Long) {
    val hours = remember(recovery, history.zone, now) {
        StressReview.hours(recovery.charge.points, history.zone, now)
    }
    TrainingTitle(stringResource(R.string.balance_today))
    TrainingNote(stringResource(R.string.balance_help))
    if (hours.isEmpty()) TrainingNote(stringResource(R.string.training_none))
    else {
        TrainingTitle(stringResource(R.string.balance_pair, hours.values.sumOf { it.calm }, hours.values.sumOf { it.high }))
        hours.forEach { (hour, row) ->
            FactRow(TimeOfDay.format(LocalTime.of(hour, 0)), stringResource(R.string.balance_pair, row.calm, row.high))
        }
    }
    TrainingTitle(stringResource(R.string.balance_fortnight))
    TrainingNote(stringResource(R.string.balance_still))
    val periods = remember(recovery, history.zone) {
        StressReview.byPeriod(recovery.stillStress, history.zone, recovery.usualBedtime)
    }
    val labels = listOf(R.string.training_weekday, R.string.training_weekend, R.string.balance_work, R.string.balance_bed)
    periods.forEachIndexed { i, samples ->
        val value = samples.mean?.let { stringResource(R.string.balance_samples, it, samples.count) }
        FactRow(stringResource(labels[i]), value ?: stringResource(R.string.training_none))
    }
}
