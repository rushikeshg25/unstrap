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
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import org.openstrap.app.data.Breathing
import org.openstrap.app.data.Days
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.writeEntry
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.Units
import androidx.compose.runtime.rememberUpdatedState
import java.time.ZoneId

@Composable
internal fun BreathingPanel(hooks: PageHooks, rows: TrainingRows<DayTagRow>, recovery: RecoveryResult) {
    var duration by rememberSaveable { mutableIntStateOf(1) }
    var touch by rememberSaveable { mutableStateOf(false) }
    var session by remember { mutableStateOf<Breathing?>(null) }
    var latest by remember(rows) { mutableStateOf(Breathing.latest(rows)) }
    var failed by remember { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    LifecycleResumeEffect(Unit) { onPauseOrDispose { session = null } }
    TrainingNote(stringResource(R.string.breathe_info))
    val running = session
    if (running == null) {
        Choices {
            Breathing.durations.forEach { n ->
                HaloChip(
                    stringResource(R.string.training_minutes, n), { duration = n },
                    variant = ChipVariant.Choice, selected = n == duration,
                )
            }
            HaloChip(stringResource(R.string.breathe_touch), { touch = !touch }, variant = ChipVariant.Choice, selected = touch)
        }
        HaloButton(stringResource(R.string.breathe_begin), {
            session = Breathing(hooks.dayVm.currentInstant.epochSecond, duration * Breathing.MINUTE)
        })
    } else {
        BreathClock(running, touch) {
            val day = Days.date(running.start, zone)
            failed = catching {
                hooks.container.database.writeEntry(day, "breathe.${running.start}", running.seconds.toString())
                latest = running
            }.isFailure
            session = null
        }
        HaloButton(stringResource(R.string.breathe_stop), { session = null })
    }
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    latest?.let {
        TrainingTitle(DayWords.dayMonthYear(Days.date(it.start, zone)))
        val pair = it.compare(recovery.stillStress)
        TrainingNote(stringResource(R.string.breathe_window))
        if (pair == null) TrainingNote(stringResource(R.string.breathe_pending))
        else TrainingNote(stringResource(R.string.breathe_change, pair.first, pair.second))
    }
}

@Composable
private fun BreathClock(session: Breathing, touch: Boolean, finish: suspend () -> Unit) {
    val view = LocalView.current
    var elapsed by remember(session) { mutableIntStateOf(0) }
    val onFinish by rememberUpdatedState(finish)
    LaunchedEffect(session) {
        var phase: Boolean? = null
        val zero = SystemClock.elapsedRealtime()
        while (elapsed < session.seconds) {
            val inhale = session.inhale(elapsed)
            if (touch && phase != inhale) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            phase = inhale
            delay(Breathing.TICK - (SystemClock.elapsedRealtime() - zero) % Breathing.TICK)
            elapsed = ((SystemClock.elapsedRealtime() - zero) / Breathing.TICK).toInt()
        }
        onFinish()
    }
    if (elapsed < session.seconds) {
        val inhale = session.inhale(elapsed)
        TrainingTitle(stringResource(if (inhale) R.string.breathe_in else R.string.breathe_out, session.left(elapsed)))
        TrainingNote(Units.workoutClock((session.seconds - elapsed).toLong()))
    }
}
