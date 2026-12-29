package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.HaloChip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.openstrap.app.data.GpsRate
import org.openstrap.app.device.PowerStats
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.data.catching

@Composable
internal fun PhonePower(hooks: PageHooks) {
    val settings = hooks.container.settings
    val rate by settings.gpsRate.collectAsStateWithLifecycle(GpsRate.Precision)
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    TrainingTitle(stringResource(R.string.gps_rate))
    TrainingNote(stringResource(R.string.gps_tradeoff))
    Choices {
        GpsRate.entries.forEach { value ->
            val title = when (value) {
                GpsRate.Adaptive -> R.string.gps_adaptive
                GpsRate.Precision -> R.string.gps_precision
                GpsRate.Balanced -> R.string.gps_balance
                GpsRate.Endurance -> R.string.gps_endurance
            }
            HaloChip(stringResource(title), {
                scope.launch { failed = catching { settings.setGpsRate(value) }.isFailure }
            }, variant = ChipVariant.Choice, selected = rate == value)
        }
    }
    if (rate == GpsRate.Adaptive) TrainingNote(stringResource(R.string.gps_adaptive_note))
    val catchUp by settings.catchUp.collectAsStateWithLifecycle(false)
    TrainingNote(stringResource(R.string.sync_catch_up_note))
    HaloChip(stringResource(R.string.sync_catch_up), {
        scope.launch { failed = catching { settings.setCatchUp(!catchUp) }.isFailure }
    }, variant = ChipVariant.Choice, selected = catchUp)
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    val trial = hooks.container.backgroundSteps
    val enabled by trial.collectAsStateWithLifecycle()
    TrainingTitle(stringResource(R.string.steps_trial))
    TrainingNote(stringResource(R.string.steps_trial_note))
    HaloChip(stringResource(R.string.steps_trial_option), { trial.value = !enabled }, variant = ChipVariant.Choice, selected = enabled)
    val pauseTrial = hooks.container.workout.pausePowerTrial
    val release by pauseTrial.collectAsStateWithLifecycle()
    TrainingNote(stringResource(R.string.pause_trial_note))
    HaloChip(stringResource(R.string.pause_trial), { pauseTrial.value = !release }, variant = ChipVariant.Choice, selected = release)
    PowerTimers()
}

@Composable
private fun PowerTimers() {
    val timers = remember {
        mapOf(
            R.string.usage_ble to PowerStats.connection, R.string.usage_stream to PowerStats.stream,
            R.string.usage_location to PowerStats.location, R.string.usage_lock to PowerStats.wake,
            R.string.usage_sync to PowerStats.sync, R.string.usage_export to PowerStats.export,
        )
    }
    var readings by remember { mutableStateOf(timers.mapValues { it.value.snapshot() }) }
    TrainingTitle(stringResource(R.string.usage_title))
    TrainingNote(stringResource(R.string.usage_note))
    readings.forEach { (title, value) ->
        val time = Units.workoutClock(java.util.concurrent.TimeUnit.MILLISECONDS.toSeconds(value.millis))
        FactRow(stringResource(title), stringResource(R.string.usage_pair, value.starts, time))
    }
    fun counts() = listOf(PowerStats.rateChanges.get(), PowerStats.reposts.get(), PowerStats.skipped.get())
    var counters by remember { mutableStateOf(counts()) }
    listOf(R.string.gps_changes, R.string.power_posts, R.string.power_skipped).forEachIndexed { index, label ->
        FactRow(stringResource(label), counters[index].toString())
    }
    HaloButton(stringResource(R.string.usage_update), {
        readings = timers.mapValues { it.value.snapshot() }
        counters = counts()
    })
}
