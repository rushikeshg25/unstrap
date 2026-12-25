package org.openstrap.app.ui.device

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.Flow
import org.openstrap.app.R
import org.openstrap.app.data.BatteryHistory
import org.openstrap.app.data.BatteryPoint
import org.openstrap.app.data.ChargePlan
import org.openstrap.app.presentation.TimeOfDay
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloNote
import org.openstrap.app.ui.glow.HaloSheet
import org.openstrap.app.ui.glow.NavRow
import org.openstrap.app.ui.glow.PageGroup
import org.openstrap.app.ui.glow.SwitchRow
import org.openstrap.app.ui.theme.AppIcons
import org.openstrap.app.ui.theme.MetricColors
import org.openstrap.app.ui.theme.Space

private const val SHOWN_SESSIONS = 4
private const val HEIGHT = 108
private const val FULL_LEVEL = 100f

@Composable
internal fun BatteryHistoryRow(
    history: Flow<BatteryHistory?>, onTrack: (Boolean) -> Unit,
    plans: Flow<ChargePlan>, onPlan: ((ChargePlan) -> ChargePlan) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.s36_battery)
    PageGroup {
        NavRow(title, onClick = { open = true }, divider = false, icon = AppIcons.BatteryCharging)
    }
    if (open) HaloSheet({ open = false }, title) {
        val log by history.collectAsStateWithLifecycle(initialValue = null)
        SwitchRow(stringResource(R.string.s36_track), null, log != null, onTrack, divider = false)
        HaloNote(stringResource(R.string.s36_opt_in))
        log?.let { saved ->
            BatteryForecast(saved)
            BatteryHistoryPanel(saved)
            val plan by plans.collectAsStateWithLifecycle(ChargePlan())
            ChargeControls(plan, onPlan)
        }
    }
}

internal fun batteryTime(epoch: Long): String {
    val zone = ZoneId.systemDefault()
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).format(Instant.ofEpochSecond(epoch).atZone(zone))
    return date + " " + TimeOfDay.format(epoch, zone)
}

@Composable
internal fun BatteryHistoryPanel(history: BatteryHistory) {
    val points = history.points
    val first = points.firstOrNull()
    if (first == null) {
        HaloNote(stringResource(R.string.s36_wait))
        return
    }
    val last = points.last()
    val sessions = history.charges()
    Column(verticalArrangement = Arrangement.spacedBy(Space.S8)) {
        FactRow(stringResource(R.string.s36_level, last.level), batteryTime(last.at))
        BatteryGraph(history)
        HaloNote(stringResource(R.string.s36_graph_key, batteryTime(first.at)))
        val drop = history.trainingDrop()
        FactRow(stringResource(R.string.s36_drain), pluralStringResource(R.plurals.s36_points, drop, drop))
        FactRow(stringResource(R.string.s36_charges), sessions.size.toString())
        for (session in sessions.takeLast(SHOWN_SESSIONS).asReversed()) {
            val s = session.start
            val label = if (session.finished) R.string.s36_charge_range else R.string.s36_partial
            HaloNote(stringResource(label, batteryTime(s.at), s.level, session.last.level))
        }
    }
}

@Composable
private fun BatteryGraph(history: BatteryHistory) {
    val points = history.points
    val start = points.first().at
    val span = (points.last().at - start).coerceAtLeast(1)
    Canvas(Modifier.fillMaxWidth().height(HEIGHT.dp)) {
        fun position(p: BatteryPoint) = Offset(
            (p.at - start).toFloat() / span * size.width,
            size.height * (1 - p.level / FULL_LEVEL),
        )
        val width = Space.S2.toPx()
        points.forEachIndexed { index, p ->
            val prior = points.getOrNull(index - 1)
            if (prior != null && BatteryHistory.continuous(prior, p)) {
                val color = when {
                    prior.charging -> MetricColors.good
                    prior.training -> MetricColors.warn
                    else -> MetricColors.sleepLight
                }
                drawLine(color, position(prior), position(p), width)
            } else drawCircle(MetricColors.sleepLight, width, position(p))
        }
    }
}
