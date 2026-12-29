package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.data.Days
import org.openstrap.app.data.RunReview
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.Pace
import org.openstrap.app.presentation.Units

@Composable
internal fun RunPanel(hooks: PageHooks, history: TrainingHistory, runs: TrainingRows<RunReview>) {
    StepSetting(hooks)
    ShoeLog(hooks, history)
    GuidePanel(hooks)
    TrainingNote(stringResource(R.string.run_require))
    IntervalBuilder(hooks)
    if (runs.isEmpty()) {
        TrainingNote(stringResource(R.string.training_empty))
        return
    }
    val best = RunReview.targets.associateWith { n -> runs.mapNotNull { it.best[n] }.minOrNull() }
    best.forEach { (km, time) ->
        if (time != null) FactRow(stringResource(R.string.run_best, km), Units.workoutClock(time))
    }
    best[FIVE_K]?.let {
        TrainingNote(stringResource(R.string.run_predict, Units.workoutClock(RunReview.prediction(it))))
    }
    FitnessPanel(runs)
    val reference = RunReview.reference(runs)
    if (reference == null) TrainingNote(stringResource(R.string.run_learn))
    else PaceReference(history, runs, reference)
    RunDetails(hooks, history, runs)
}

@Composable
private fun PaceReference(history: TrainingHistory, runs: TrainingRows<RunReview>, reference: Int) {
    TrainingTitle(stringResource(R.string.run_reference, reference))
    for (days in referenceWindows) {
        val from = Days.start(history.today.minusDays(days - 1L), history.zone)
        val sample = runs.filter { it.start >= from && it.near(reference) }.mapNotNull { it.pace }
        val average = if (sample.isEmpty()) null else Pace.text(sample.average())
        FactRow(stringResource(R.string.run_days, days, sample.size), average ?: stringResource(R.string.training_none))
    }
    TrainingNote(stringResource(R.string.run_rule))
}

@Composable
private fun RunDetails(hooks: PageHooks, history: TrainingHistory, runs: TrainingRows<RunReview>) {
    var i by rememberSaveable { mutableIntStateOf(0) }
    val selected = i.coerceIn(runs.indices)
    val row = runs[selected]
    TrainingTitle(DayWords.dayMonthYear(Days.date(row.start, history.zone)))
    Choices {
        HaloChip(stringResource(R.string.training_earlier), { i = selected + 1 }, enabled = selected < runs.lastIndex)
        HaloChip(stringResource(R.string.training_later), { i = selected - 1 }, enabled = selected > 0)
    }
    if (row.partial) {
        TrainingNote(stringResource(R.string.run_partial))
        row.best.filterKeys { it in RunReview.targets }.forEach { (km, time) ->
            FactRow(stringResource(R.string.run_best, km), Units.workoutClock(time))
        }
        return
    }
    RunTechnique(hooks, row.start)
    if (row.meanBpm != null) LearnStep(hooks, row.start)
    row.split?.let { TrainingNote(stringResource(R.string.run_split, it)) }
    row.efficiency?.let { TrainingNote(stringResource(R.string.run_efficiency, it)) }
    if (row.drift == null) TrainingNote(stringResource(R.string.run_no_drift))
    else TrainingNote(stringResource(R.string.run_drift, row.drift))
}

private val referenceWindows = listOf(30, 90)
private const val FIVE_K = 5
