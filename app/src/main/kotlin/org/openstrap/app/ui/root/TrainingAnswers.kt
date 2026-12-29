package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.data.EffortReview
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.presentation.RecoveryCopy
import org.openstrap.app.presentation.TabCopy
import org.openstrap.app.presentation.Units

@Composable
internal fun TrainingAnswers(history: TrainingHistory, result: RecoveryResult, tags: TrainingRows<DayTagRow>) {
    val questions = listOf(R.string.answer_recovery, R.string.answer_week, R.string.answer_effort)
    var selected by rememberSaveable { mutableIntStateOf(0) }
    questions.forEachIndexed { i, label ->
        HaloChip(stringResource(label), { selected = i }, variant = ChipVariant.Choice, selected = selected == i)
    }
    when (questions[selected]) {
        R.string.answer_recovery -> {
            val drivers = TabCopy.topDrivers(result.readiness.contributors)
            if (result.readiness.score == null || drivers.isEmpty()) TrainingNote(stringResource(R.string.training_none))
            else drivers.forEach { driver ->
                FactRow(TabCopy.factorName(driver.factor), driver.score.toString())
                TrainingNote(RecoveryCopy.detail(driver.detail))
            }
        }
        R.string.answer_week -> {
            val current = history.week(history.today)
            val prior = history.week(history.today.minusWeeks(1))
            val change = current.seconds - prior.seconds
            TrainingNote(stringResource(R.string.answer_sessions, current.sessions, prior.sessions))
            val template = if (change >= 0) R.string.answer_more else R.string.answer_less
            TrainingTitle(stringResource(template, Units.duration(kotlin.math.abs(change))))
        }
        else -> {
            val report = remember(history, result, tags) { EffortReview.read(history, result.mornings, tags) }
            TrainingNote(stringResource(R.string.answer_days, report.lowCount, report.highCount))
            if (report.difference == null) TrainingNote(stringResource(R.string.answer_needed))
            else TrainingNote(stringResource(R.string.answer_gap, report.difference))
        }
    }
}
