package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.HaloChip
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.openstrap.app.data.WorkoutReminders
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.entry
import org.openstrap.app.data.writeEntry
import java.time.LocalDate

@Composable
internal fun ReminderPanel(hooks: PageHooks, today: LocalDate, tags: TrainingRows<DayTagRow>) {
    val settings = hooks.container.settings
    val values by settings.workoutReminders.collectAsStateWithLifecycle(WorkoutReminders())
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var total by remember(today, tags) {
        mutableIntStateOf(tags.filter { it.day == today }.entry("water")?.toIntOrNull()?.coerceIn(0, MAX_ML) ?: 0)
    }
    TrainingNote(stringResource(R.string.remind_note))
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    fun change(write: suspend () -> Unit) {
        busy = true
        scope.launch {
            failed = catching { write() }.isFailure
            busy = false
        }
    }
    listOf(true, false).forEach { water ->
        TrainingTitle(stringResource(if (water) R.string.remind_drink else R.string.remind_fuel))
        val selected = if (water) values.drink else values.fuel
        Choices {
            WorkoutReminders.choices.forEach { minutes ->
                val text = if (minutes == 0) stringResource(R.string.remind_off) else stringResource(R.string.training_minutes, minutes)
                HaloChip(text, {
                    change {
                        settings.setReminders(if (water) values.copy(drink = minutes) else values.copy(fuel = minutes))
                    }
                }, variant = ChipVariant.Choice, selected = selected == minutes, enabled = !busy)
            }
        }
    }
    TrainingTitle(stringResource(R.string.remind_log, total))
    Choices {
        for (step in listOf(-CUP, CUP)) {
            val next = total + step
            HaloChip(stringResource(R.string.remind_step, step), {
                change {
                    hooks.container.database.writeEntry(today, "water", next.takeIf { it > 0 }?.toString())
                    total = next
                }
            }, enabled = !busy && next in 0..MAX_ML)
        }
    }
}

private const val CUP = 250
private const val MAX_ML = 100_000
