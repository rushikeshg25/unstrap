package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.openstrap.app.R
import org.openstrap.app.data.RunOptions
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.ui.glow.PageField

private const val DISTANCE_DIGITS = 3
private const val PACE_DIGITS = 4

@Composable
internal fun GuidePanel(hooks: PageHooks) {
    val trial = hooks.container.workout.runOptions
    val active by trial.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    HaloChip(stringResource(R.string.guide_title), { open = !open }, variant = ChipVariant.Choice, selected = active != null)
    if (!open) return
    var distance by rememberSaveable { mutableStateOf(active?.km?.toString().orEmpty()) }
    var seconds by rememberSaveable { mutableStateOf(active?.seconds?.toString().orEmpty()) }
    var fast by rememberSaveable { mutableStateOf(active?.finishFast == true) }
    var alerts by rememberSaveable { mutableStateOf(active?.alerts == true) }
    var audio by rememberSaveable { mutableStateOf(active?.audio == true) }
    var pause by rememberSaveable { mutableIntStateOf(active?.pauseAfter ?: 0) }
    TrainingNote(stringResource(R.string.guide_note))
    PageField(distance, { distance = it.filter(Char::isDigit).take(DISTANCE_DIGITS) }, stringResource(R.string.guide_km))
    PageField(seconds, { seconds = it.filter(Char::isDigit).take(PACE_DIGITS) }, stringResource(R.string.guide_pace))
    Choices {
        HaloChip(stringResource(R.string.guide_fast), { fast = !fast }, variant = ChipVariant.Choice, selected = fast)
        HaloChip(stringResource(R.string.guide_buzz), { alerts = !alerts }, variant = ChipVariant.Choice, selected = alerts)
        HaloChip(stringResource(R.string.guide_audio), { audio = !audio }, variant = ChipVariant.Choice, selected = audio)
    }
    TrainingNote(stringResource(R.string.guide_pause))
    Choices {
        RunOptions.pauses.forEach { n ->
            HaloChip(n.toString(), { pause = n }, variant = ChipVariant.Choice, selected = pause == n)
        }
    }
    val km = distance.toIntOrNull() ?: 0
    val pace = seconds.toIntOrNull() ?: 0
    if (km in RunOptions.distances && pace in RunOptions.range) {
        val plan = RunOptions(km, pace, fast, alerts, pause, audio)
        TrainingNote(stringResource(R.string.guide_strategy, Units.workoutClock(km * pace.toLong()),
            Units.workoutClock(plan.target(0).toLong()), Units.workoutClock(plan.target(km - 1).toLong())))
        HaloButton(stringResource(R.string.guide_apply), { trial.value = plan })
    }
    if (active != null) HaloChip(stringResource(R.string.training_clear), { trial.value = null })
}
