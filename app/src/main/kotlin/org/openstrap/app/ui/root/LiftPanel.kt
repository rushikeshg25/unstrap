package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloChip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import org.openstrap.app.data.Days
import org.openstrap.app.data.JOURNAL_DAYS
import org.openstrap.app.data.LiftProgress
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.settings.UnitSetting
import org.openstrap.app.data.settings.UnitSystem
import org.openstrap.app.data.settings.Units
import org.openstrap.app.data.writeEntry
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.ui.theme.Space
import org.openstrap.app.ui.theme.SportColors

@Composable
internal fun LiftPanel(
    hooks: PageHooks, history: TrainingHistory, sets: TrainingRows<AppWorkoutSet>, initial: TrainingRows<DayTagRow>,
) {
    PlateCalculator()
    MusclePanel(hooks, history, sets, initial)
    val lookup = muscleLookup()
    val working = remember(sets, initial) {
        sets.filter { org.openstrap.app.data.SetPlan.kind(it, initial) != org.openstrap.app.data.SetKind.Warm }
    }
    val groups = remember(working, lookup) {
        working.filter { it.end != null }.groupBy { lookup[it.exercise?.lowercase()] }
    }
    TrainingTitle(stringResource(R.string.lift_volume))
    TrainingNote(stringResource(R.string.lift_compare))
    groups.forEach { (muscle, group) ->
        val name = muscle?.let { muscles[it.ordinal] } ?: R.string.training_other
        val stats = LiftProgress.volume(group, history.today, history.zone)
        FactRow(stringResource(name), stringResource(R.string.lift_sets, stats.sets, stats.average))
        if (stats.elevated && muscle != null) TrainingNote(stringResource(R.string.lift_fatigue))
    }
    val exercises = remember(working) {
        working.filter { it.end != null && !it.exercise.isNullOrBlank() }.sortedByDescending { it.start }
            .groupBy { requireNotNull(it.exercise).trim().lowercase() }
    }
    if (exercises.isEmpty()) TrainingNote(stringResource(R.string.training_no_sets))
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val key = picked ?: exercises.keys.firstOrNull()
    Choices {
        exercises.forEach { (id, group) ->
            HaloChip(requireNotNull(group.first().exercise), { picked = id }, variant = ChipVariant.Choice, selected = id == key)
        }
    }
    exercises[key]?.let { group -> LiftHistory(hooks, history, TrainingRows(group), initial) }
}

@Composable
private fun LiftHistory(
    hooks: PageHooks, history: TrainingHistory, sets: TrainingRows<AppWorkoutSet>, initial: TrainingRows<DayTagRow>,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var tags by remember(initial) { mutableStateOf(initial) }
    val imperial = UnitSetting.system == UnitSystem.Imperial
    val bests = remember(sets, tags) {
        sets.groupBy { it.workoutStart }.values.take(LiftProgress.HISTORY).mapNotNull { group ->
            group.mapNotNull { LiftProgress.estimate(it, LiftProgress.reserve(it, tags)) }.maxOrNull()?.let { group.first().start to it }
        }
    }
    ProgressAdvice(sets, tags)
    TrainingTitle(stringResource(R.string.lift_max))
    TrainingNote(stringResource(R.string.lift_formula))
    val best = bests.maxOfOrNull { it.second } ?: 1f
    bests.forEach { (start, value) ->
        FactRow(DayWords.dayMonthYear(Days.date(start, history.zone)), Units.formatWeight(value, imperial))
        Box(Modifier.fillMaxWidth(value / best).height(Space.S8).background(SportColors.strength))
    }
    TrainingTitle(stringResource(R.string.lift_reserve))
    TrainingNote(stringResource(R.string.lift_hint))
    if (error) TrainingNote(stringResource(R.string.training_write_error))
    sets.take(LiftProgress.HISTORY).forEach { set ->
        val day = Days.date(set.start, history.zone)
        val reserve = LiftProgress.reserve(set, tags)
        val weight = Units.formatWeight(set.weightKg ?: 0f, imperial)
        FactRow(DayWords.dayMonthYear(day), stringResource(R.string.training_reps, set.reps ?: 0, weight))
        Choices {
            for (n in 0..LiftProgress.MAX_RESERVE) {
                HaloChip(n.toString(), {
                    busy = true
                    scope.launch {
                        error = catching {
                            val db = hooks.container.database
                            db.writeEntry(day, LiftProgress.key(set), n.takeUnless { n == reserve }?.toString())
                            tags = TrainingRows(db.healthDao().dayTagsOnce(history.today.minusDays(JOURNAL_DAYS), history.today))
                        }.isFailure
                        busy = false
                    }
                }, variant = ChipVariant.Choice, selected = n == reserve, enabled = !busy)
            }
        }
    }
}
