package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.openstrap.app.R
import org.openstrap.app.data.RunBlocks
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.WorkoutPlan
import org.openstrap.app.device.WorkoutState
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.ui.glow.PageField

@Composable
internal fun IntervalBuilder(hooks: PageHooks) {
    var open by rememberSaveable { mutableStateOf(false) }
    HaloChip(stringResource(R.string.blocks_title), { open = !open })
    if (!open) return
    var text by rememberSaveable { mutableStateOf("60/30,120/60,60/30,300/0") }
    var warm by rememberSaveable { mutableStateOf(true) }
    var gps by rememberSaveable { mutableStateOf(false) }
    var save by rememberSaveable { mutableStateOf(false) }
    val state by hooks.container.workout.state.collectAsStateWithLifecycle()
    TrainingNote(stringResource(R.string.blocks_help))
    PageField(text, { text = it.take(MAX_TEXT) }, stringResource(R.string.blocks_times))
    Choices {
        HaloChip(stringResource(R.string.blocks_warm), { warm = !warm }, variant = ChipVariant.Choice, selected = warm)
        HaloChip(stringResource(R.string.blocks_gps), { gps = !gps }, variant = ChipVariant.Choice, selected = gps)
        if (gps) HaloChip(stringResource(R.string.blocks_save), { save = !save }, variant = ChipVariant.Choice, selected = save)
    }
    val plan = RunBlocks.parse(text, warm)
    if (plan == null) TrainingNote(stringResource(R.string.blocks_invalid))
    else {
        FactRow(stringResource(R.string.blocks_title), Units.workoutClock(plan.sequence.sumOf { it.first + it.second }))
        HaloButton(stringResource(R.string.training_start), {
            val sport = if (gps) SportTypes.OUTDOOR_RUN else SportTypes.TREADMILL
            hooks.startTraining(WorkoutPlan(sport, structure = plan.code, useGps = gps, keepRoute = gps && save))
        }, enabled = state is WorkoutState.Idle)
    }
}

private const val MAX_TEXT = 300
