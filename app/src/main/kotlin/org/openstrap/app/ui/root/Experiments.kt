package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloChip
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.openstrap.app.data.Days
import org.openstrap.app.data.Experiment
import org.openstrap.app.data.JOURNAL_DAYS
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.SleepHistory
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.writeEntry
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.ui.glow.PageField
import java.time.LocalDate

@Composable
internal fun Experiments(hooks: PageHooks, history: TrainingHistory, initial: TrainingRows<DayTagRow>, result: RecoveryResult) {
    val db = hooks.container.database
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var rows by remember(initial) { mutableStateOf(initial) }
    val today = history.today
    val trials = remember(rows) { Experiment.trials(rows) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    fun write(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            failed = catching {
                action()
                rows = TrainingRows(db.healthDao().dayTagsOnce(today.minusDays(JOURNAL_DAYS), today))
            }.isFailure
            busy = false
        }
    }
    TrainingNote(stringResource(R.string.trial_info))
    PageField(name, { name = it.take(Experiment.LIMIT) }, stringResource(R.string.trial_name))
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    val label = name.trim()
    HaloButton(stringResource(R.string.trial_start), {
        write {
            db.healthDao().insertDayTags(listOf(DayTagRow(today, Experiment.MARKER + label)))
            name = ""
            index = 0
        }
    }, enabled = !busy && Experiment.valid(label) && trials.none { it.name == label && today <= it.end })
    Choices {
        trials.forEachIndexed { i, trial ->
            HaloChip(trial.name, { index = i }, variant = ChipVariant.Choice, selected = i == index)
        }
    }
    trials.getOrNull(index)?.let { trial ->
        TrialAnswers(trial, today, rows, busy) { day, value -> write { db.writeEntry(day, trial.key, value?.toString()) } }
        TrialOutcomes(trial, history, rows, result)
    }
}

@Composable
private fun TrialAnswers(
    trial: Experiment, today: LocalDate, rows: TrainingRows<DayTagRow>, busy: Boolean, save: (LocalDate, Boolean?) -> Unit,
) {
    TrainingTitle(trial.name)
    TrainingNote(stringResource(R.string.trial_dates, DayWords.dayMonthYear(trial.start), DayWords.dayMonthYear(trial.end)))
    val options = listOf(true to R.string.training_yes, false to R.string.training_no, null to R.string.training_skip)
    val dates = generateSequence(minOf(trial.end, today)) { it.minusDays(1) }.takeWhile { it >= trial.start }
    dates.forEach { day ->
        TrainingNote(DayWords.dayMonthYear(day))
        val answer = trial.answer(rows.filter { it.day == day })
        Choices {
            options.forEach { (value, title) ->
                HaloChip(
                    stringResource(title), { save(day, value) }, variant = ChipVariant.Choice,
                    selected = answer == value, enabled = !busy,
                )
            }
        }
    }
}

@Composable
private fun TrialOutcomes(trial: Experiment, history: TrainingHistory, rows: TrainingRows<DayTagRow>, result: RecoveryResult) {
    val values = remember(trial, history, rows, result) {
        val trained = history.workouts.filter { it.startedByYou && it.activeSeconds > 0 }
            .map { Days.date(it.shownStart, history.zone) }.toSet()
        mapOf(
            R.string.trial_sleep to history.nights.mapValues { SleepHistory.asleepSeconds(it.value) / 60 }.filterValues { it > 0 },
            R.string.trial_score to result.mornings.associate { it.day to it.score },
            R.string.trial_hrv to result.mornings.associate { it.day to it.hrv },
        ).mapValues { trial.compare(rows, trained, it.value) }
    }
    TrainingNote(stringResource(R.string.trial_limits))
    values.forEach { (title, stats) ->
        TrainingTitle(stringResource(title))
        TrainingNote(stringResource(R.string.trial_counts, stats.yes, stats.no))
        TrainingNote(stats.delta?.let { stringResource(R.string.trial_result, it) } ?: stringResource(R.string.trial_more))
    }
}
