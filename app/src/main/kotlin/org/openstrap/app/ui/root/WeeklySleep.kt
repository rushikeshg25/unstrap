package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.FactRow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.SleepWeek
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.catching
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.TimeOfDay
import org.openstrap.app.presentation.Units

@Composable
internal fun WeeklySleep(hooks: PageHooks, history: TrainingHistory, recovery: RecoveryResult) {
    SleepDashboard(hooks, history)
    val settings = hooks.container.settings
    val plan by settings.sleepWeek.collectAsStateWithLifecycle(SleepWeek())
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    SleepPlan(history, recovery, plan, trainingMinute(hooks)) { changed ->
        scope.launch { failed = catching { settings.setSleepWeek(changed) }.isFailure }
    }
}

@Composable
internal fun Bedtimes(history: TrainingHistory, plan: SleepWeek, need: Int, debt: Int, busy: Boolean, now: Long) {
    val (hits, nights) = plan.consistency(history)
    TrainingTitle(stringResource(R.string.sleep_challenge))
    TrainingNote(stringResource(R.string.sleep_hits, hits, nights))
    if (nights < DAYS_FOR_PATTERN) TrainingNote(stringResource(R.string.sleep_uncertain))
    if (debt >= SleepWeek.NAP_DEBT) TrainingNote(stringResource(R.string.sleep_nap_hint))
    TrainingTitle(stringResource(R.string.sleep_schedule))
    for (offset in 1L..WEEK_DAYS) {
        val day = history.today.plusDays(offset)
        val bed = plan.bed(day, history.zone, need, debt, busy && offset == 1L)
        val at = bed.atZone(history.zone)
        if (offset == 1L) {
            val left = bed.epochSecond - now
            TrainingNote(if (left > 0) stringResource(R.string.sleep_left, Units.duration(left)) else stringResource(R.string.sleep_now))
        }
        FactRow(DayWords.dayMonthYear(at.toLocalDate()), TimeOfDay.format(at.toLocalTime()))
    }
}

/** One minute tick only while a screen using it is visible. */
@Composable
internal fun trainingMinute(hooks: PageHooks): Long {
    val model = hooks.dayVm
    val ticks = remember(model) {
        kotlinx.coroutines.flow.flow {
            while (true) {
                emit(model.currentInstant.epochSecond)
                kotlinx.coroutines.delay(MINUTE_MS)
            }
        }
    }
    val now by ticks.collectAsStateWithLifecycle(remember(model) { model.currentInstant.epochSecond })
    return now
}

private const val WEEK_DAYS = 7L
private const val DAYS_FOR_PATTERN = 5
private const val MINUTE_MS = 60_000L
