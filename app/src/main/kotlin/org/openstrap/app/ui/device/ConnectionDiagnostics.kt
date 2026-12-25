package org.openstrap.app.ui.device

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.device.LinkStats
import org.openstrap.app.presentation.TimeOfDay
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloNote
import org.openstrap.app.ui.glow.HaloSheet
import org.openstrap.app.ui.glow.NavRow
import org.openstrap.app.ui.glow.PageGroup
import org.openstrap.app.ui.theme.AppIcons
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun ConnectionDiagnostics(stats: LinkStats, lastSync: Long?) {
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.s36_link)
    PageGroup {
        NavRow(title, onClick = { open = true }, divider = false, icon = AppIcons.Bluetooth)
    }
    if (open) HaloSheet({ open = false }, title) { ConnectionReport(stats, lastSync) }
}

@Composable
internal fun ConnectionReport(stats: LinkStats, lastSync: Long?) {
    val zone = ZoneId.systemDefault()
    val none = stringResource(R.string.s36_no_data)
    fun stamp(epoch: Long?): String {
        if (epoch == null) return none
        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).format(Instant.ofEpochSecond(epoch).atZone(zone))
        return date + " " + TimeOfDay.format(epoch, zone)
    }
    Column {
        FactRow(stringResource(R.string.s36_sync), stamp(lastSync))
        FactRow(stringResource(R.string.s36_since), stamp(stats.firstConnection))
        FactRow(stringResource(R.string.s36_losses), Units.count(stats.losses))
        FactRow(stringResource(R.string.s36_last_gap), stats.lastDuration?.let { Units.workoutClock(it) } ?: none)
        FactRow(stringResource(R.string.s36_avg_gap), stats.averageDuration?.let { Units.workoutClock(it) } ?: none)
        if (stats.lostAt != null) HaloNote(stringResource(R.string.s36_await_link))
        HaloNote(stringResource(R.string.s36_link_note))
    }
}
