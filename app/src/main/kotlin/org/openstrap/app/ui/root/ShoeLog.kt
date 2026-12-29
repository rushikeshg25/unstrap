package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import org.openstrap.app.R
import org.openstrap.app.data.Days
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.entry
import org.openstrap.app.data.writeEntry
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.ui.glow.PageField

private const val KM = 1000
private const val PREVIOUS = 13L
private const val THIS_WEEK = 6L
private const val REPLACE_METRES = 700000
private const val NAME_LIMIT = 30

@Composable
internal fun ShoeLog(hooks: PageHooks, history: TrainingHistory) {
    var open by rememberSaveable { mutableStateOf(false) }
    HaloChip(stringResource(R.string.run_shoes), { open = !open })
    if (open) ShoeHistory(hooks, history)
}

@Composable
private fun ShoeHistory(hooks: PageHooks, history: TrainingHistory) {
    val runs = remember(history) {
        history.workouts.filter { it.fromPhone && it.workout.sportType in SportTypes.RUNS && (it.distanceMeters ?: 0f) > 0 }
            .sortedByDescending { it.workout.start }
    }
    val week = Days.start(history.today.minusDays(THIS_WEEK), history.zone)
    val prior = Days.start(history.today.minusDays(PREVIOUS), history.zone)
    fun km(from: Long, to: Long) = runs.filter { it.shownStart in from until to }
        .sumOf { requireNotNull(it.distanceMeters).toDouble() } / KM
    TrainingNote(stringResource(R.string.run_weeks, km(prior, week), km(week, Days.end(history.today, history.zone))))
    if (runs.isEmpty()) return
    var index by rememberSaveable { mutableIntStateOf(0) }
    val position = index.coerceIn(runs.indices)
    val current = runs[position]
    val day = Days.date(current.shownStart, history.zone)
    val key = "shoe.${current.workout.start}"
    var revision by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val local by produceState<List<DayTagRow>?>(null, revision, runs) {
        val from = Days.date(runs.last().workout.start, history.zone).minusDays(1)
        value = catching { hooks.container.database.healthDao().dayTagsOnce(from, history.today) }
            .onFailure { failed = true }.getOrNull()?.filter { it.tag.startsWith("local.shoe.") }
    }
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    val tags = local ?: return
    val assignments = remember(tags) { tags.groupBy { it.tag.substringBefore('=') } }
    val totals = remember(runs, assignments) {
        runs.mapNotNull { r ->
            val id = "shoe.${r.workout.start}"
            assignments["local.$id"]?.entry(id)?.let { it to requireNotNull(r.distanceMeters) }
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
    }
    totals.forEach { (name, metres) ->
        FactRow(name, stringResource(R.string.run_shoe_total, metres / KM))
        if (metres >= REPLACE_METRES) TrainingNote(stringResource(R.string.run_shoe_check))
    }
    val selected = tags.entry(key).orEmpty()
    var name by remember(key, selected) { mutableStateOf(selected) }
    TrainingNote(stringResource(R.string.run_shoe_date, DayWords.dayMonthYear(day), Units.workoutClock(current.activeSeconds)))
    Choices {
        HaloChip(stringResource(R.string.training_earlier), { index = position + 1 }, enabled = position < runs.lastIndex)
        HaloChip(stringResource(R.string.training_later), { index = position - 1 }, enabled = position > 0)
    }
    val scope = rememberCoroutineScope()
    PageField(name, { name = it.lineSequence().first().take(NAME_LIMIT) }, stringResource(R.string.run_shoes))
    HaloButton(stringResource(R.string.glow_save), {
        val value = name.trim().ifEmpty { null }
        scope.launch {
            failed = catching {
                val db = hooks.container.database
                db.writeEntry(tags.firstOrNull { it.tag.startsWith("local.$key=") }?.day ?: day, key, value)
                revision++
            }.isFailure
        }
    }, enabled = name.trim() != selected)
}
