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
                GpsRate.Precision -> R.string.gps_precision
                GpsRate.Balanced -> R.string.gps_balance
                GpsRate.Endurance -> R.string.gps_endurance
            }
            HaloChip(stringResource(title), {
                scope.launch { failed = catching { settings.setGpsRate(value) }.isFailure }
            }, variant = ChipVariant.Choice, selected = rate == value)
        }
    }
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
}
