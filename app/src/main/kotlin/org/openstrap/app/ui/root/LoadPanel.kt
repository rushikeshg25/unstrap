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
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloCard
import org.openstrap.app.ui.glow.HaloChip
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.openstrap.app.data.Days
import org.openstrap.app.data.LoadFocus
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.entry
import org.openstrap.app.data.writeEntry
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.Units

@Composable
internal fun LoadPanel(hooks: PageHooks, history: TrainingHistory, initial: TrainingRows<DayTagRow>) {
    var rows by remember(initial) { mutableStateOf(initial) }
    val reports = remember(history, rows) {
        (0L..3L).map { LoadFocus.week(history, history.today.minusWeeks(it), rows) }
    }
    val week = reports.first()
    TrainingNote(stringResource(R.string.focus_rule))
    if (week.high + week.peak > week.low && week.days > 1) TrainingNote(stringResource(R.string.focus_easier))
    reports.forEachIndexed { index, report ->
        val end = history.today.minusWeeks(index.toLong())
        HaloCard {
            TrainingTitle(DayWords.dayMonthYear(end))
            TrainingNote(stringResource(R.string.focus_days, report.days, report.rated, report.effort))
            FactRow(stringResource(R.string.focus_low), Units.duration(report.low))
            FactRow(stringResource(R.string.focus_high), Units.duration(report.high))
            FactRow(stringResource(R.string.focus_peak), Units.duration(report.peak))
            FactRow(stringResource(R.string.training_gym), Units.duration(report.strength))
            report.monotony?.let { TrainingNote(stringResource(R.string.focus_monotony, it)) }
        }
    }
    TrainingNote(stringResource(R.string.focus_rpe))
    EffortEditor(hooks, history, rows) { rows = it }
}

@Composable
private fun EffortEditor(
    hooks: PageHooks, history: TrainingHistory, rows: TrainingRows<DayTagRow>, update: (TrainingRows<DayTagRow>) -> Unit,
) {
    val recent = remember(history) {
        history.workouts.filter {
            it.startedByYou && it.activeSeconds > 0 && Days.date(it.shownStart, history.zone) >= history.today.minusDays(27)
        }
            .sortedByDescending { it.shownStart }
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    if (recent.isEmpty()) return
    val selected = index.coerceIn(recent.indices)
    val session = recent[selected]
    val date = Days.date(session.shownStart, history.zone)
    val key = LoadFocus.key(session)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    TrainingTitle(session.sportName)
    FactRow(DayWords.dayMonthYear(date), Units.duration(session.activeSeconds))
    Choices {
        HaloChip(stringResource(R.string.training_earlier), { index = selected + 1 }, enabled = selected < recent.lastIndex)
        HaloChip(stringResource(R.string.training_later), { index = selected - 1 }, enabled = selected > 0)
    }
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    Choices {
        val rating = rows.entry(key)?.toIntOrNull()
        for (n in 1..LoadFocus.MAX_RATING) {
            HaloChip(n.toString(), {
                busy = true
                scope.launch {
                    failed = catching {
                        val db = hooks.container.database
                        db.writeEntry(date, key, n.takeUnless { it == rating }?.toString())
                        val since = history.today.minusDays(org.openstrap.app.data.JOURNAL_DAYS)
                        update(TrainingRows(db.healthDao().dayTagsOnce(since, history.today)))
                    }.isFailure
                    busy = false
                }
            }, variant = ChipVariant.Choice, selected = n == rating, enabled = !busy)
        }
    }
}
