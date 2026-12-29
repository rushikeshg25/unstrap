package org.openstrap.app.ui.root

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import org.openstrap.app.R
import org.openstrap.app.data.Days
import org.openstrap.app.data.Muscle
import org.openstrap.app.data.StrengthCoach
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.writeEntry
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.ui.glow.PageField
import org.openstrap.app.ui.theme.Space
import org.openstrap.app.ui.theme.SportColors

private val states = listOf(R.string.load_light, R.string.load_recent, R.string.load_high, R.string.load_sore)
private const val SCALE = 10f

@Composable
internal fun MusclePanel(hooks: PageHooks, history: TrainingHistory, sets: TrainingRows<AppWorkoutSet>, initial: TrainingRows<DayTagRow>) {
    val library = exerciseIds()
    var tags by remember(initial) { mutableStateOf(initial) }
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val week = remember(sets, history) { sets.filter { it.start >= Days.start(history.today.minusDays(WEEK_OFFSET), history.zone) } }
    TrainingTitle(stringResource(R.string.load_title))
    TrainingNote(stringResource(R.string.load_note))
    if (error) TrainingNote(stringResource(R.string.training_write_error))
    Muscle.entries.forEach { muscle ->
        val v = remember(muscle, tags, library, week, history) { StrengthCoach.volume(muscle, history, week, tags, library) }
        val sore = v.load == StrengthCoach.Load.Sore
        FactRow(stringResource(muscles[muscle.ordinal]), stringResource(states[v.load.ordinal]))
        val fraction = if (sore) 1f else (v.recent.toFloat() / SCALE).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth(fraction).height(Space.S8).background(SportColors.strength))
        TrainingNote(stringResource(R.string.load_week, v.weekly, v.kg))
        HaloChip(stringResource(R.string.load_sore), {
            busy = true
            scope.launch {
                error = catching {
                    val db = hooks.container.database
                    db.writeEntry(history.today, "sore.${muscle.name}", if (sore) null else "1")
                    tags = TrainingRows(db.healthDao().dayTagsOnce(history.today.minusDays(WEEK_OFFSET), history.today))
                }.isFailure
                busy = false
            }
        }, variant = ChipVariant.Choice, selected = sore, enabled = !busy)
    }
}

private const val WEEK_OFFSET = 6L

@Composable
internal fun ProgressAdvice(sets: TrainingRows<AppWorkoutSet>, tags: TrainingRows<DayTagRow>) {
    val record = remember(sets, tags) { StrengthCoach.progress(sets, tags) } ?: return
    val advice = when (record.advice) {
        StrengthCoach.Advice.Increase -> R.string.load_raise
        StrengthCoach.Advice.Repeat -> R.string.load_repeat
        StrengthCoach.Advice.AddRep -> R.string.load_add
        StrengthCoach.Advice.Plateau -> R.string.load_flat
        StrengthCoach.Advice.Ease -> R.string.load_ease
    }
    TrainingTitle(stringResource(R.string.load_next))
    TrainingNote(stringResource(R.string.load_last, record.kg))
    TrainingNote(stringResource(advice))
    record.records.forEach { (range, weight) ->
        FactRow(stringResource(R.string.load_band, range.first, range.last), stringResource(R.string.load_kg, weight))
    }
}

@Composable
internal fun PlateCalculator() {
    var open by rememberSaveable { mutableStateOf(false) }
    HaloChip(stringResource(R.string.plate_title), { open = !open })
    if (!open) return
    var total by rememberSaveable { mutableStateOf("") }
    var bar by rememberSaveable { mutableStateOf("20") }
    PageField(total, { total = it }, stringResource(R.string.plate_total))
    PageField(bar, { bar = it }, stringResource(R.string.plate_bar))
    val target = total.replace(',', '.').toDoubleOrNull()
    val empty = bar.replace(',', '.').toDoubleOrNull()
    if (target == null || empty == null) return
    val plates = StrengthCoach.perSide(target, empty)
    if (plates == null) TrainingNote(stringResource(R.string.plate_invalid))
    else {
        val missing = stringResource(R.string.training_none)
        FactRow(stringResource(R.string.plate_side), plates.joinToString(" + ").ifEmpty { missing })
        FactRow(stringResource(R.string.plate_warm), StrengthCoach.warmup(target, empty).joinToString(" → ").ifEmpty { missing })
    }
}
