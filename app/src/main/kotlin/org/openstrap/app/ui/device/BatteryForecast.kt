package org.openstrap.app.ui.device

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Clock
import kotlinx.coroutines.delay
import org.openstrap.app.R
import org.openstrap.app.data.BatteryHistory
import org.openstrap.app.data.ChargeForecast
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloNote

private const val FORECAST_REFRESH_MS = 60_000L

@Composable
internal fun BatteryForecast(history: BatteryHistory) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(Clock.systemUTC().instant().epochSecond, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = Clock.systemUTC().instant().epochSecond
                delay(FORECAST_REFRESH_MS)
            }
        }
    }
    ForecastPanel(history, now)
}

@Composable
internal fun ForecastPanel(history: BatteryHistory, now: Long) {
    val estimate = ChargeForecast.estimate(history, now)
    when {
        history.points.lastOrNull()?.charging == true -> HaloNote(stringResource(R.string.s36_plugged))
        estimate == null -> HaloNote(stringResource(R.string.s36_learning))
        else -> Column {
            val days = (estimate.emptyAt - now).coerceAtLeast(0).toDouble() / ChargeForecast.DAY
            FactRow(stringResource(R.string.s36_left), stringResource(R.string.s36_days, Units.decimal(days, 1)))
            FactRow(stringResource(R.string.s36_rate), stringResource(R.string.s36_day_rate, Units.decimal(estimate.dailyDrop, 1)))
            if (estimate.reserveAt <= now) HaloNote(stringResource(R.string.s36_charge_now))
            else HaloNote(stringResource(R.string.s36_charge_by, batteryTime(estimate.reserveAt), ChargeForecast.RESERVE))
        }
    }
}
