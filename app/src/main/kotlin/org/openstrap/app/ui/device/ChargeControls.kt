package org.openstrap.app.ui.device

import android.app.NotificationManager
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import java.time.ZonedDateTime
import org.openstrap.app.R
import org.openstrap.app.data.ChargePlan
import org.openstrap.app.presentation.TimeOfDay
import org.openstrap.app.ui.glow.ActionRow
import org.openstrap.app.ui.glow.HaloNote
import org.openstrap.app.ui.glow.NavRow

private const val MINUTES_PER_HOUR = 60
private const val SLEEP_HOUR = 22
private const val TRAIN_HOUR = 7

@Composable
internal fun ChargeControls(plan: ChargePlan, onPlan: ((ChargePlan) -> ChargePlan) -> Unit) {
    val context = LocalContext.current
    fun pick(sleep: Boolean) {
        val minutes = if (sleep) plan.bedtime ?: SLEEP_HOUR * MINUTES_PER_HOUR else TRAIN_HOUR * MINUTES_PER_HOUR
        TimePickerDialog(
            context, { _, hour, minute ->
                val selected = hour * MINUTES_PER_HOUR + minute
                if (sleep) onPlan { it.copy(bedtime = selected, checkedBed = null) }
                else {
                    val session = ChargePlan.upcoming(selected, ZonedDateTime.now()).toEpochSecond()
                    onPlan { it.copy(workout = session) }
                }
            }, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR, DateFormat.is24HourFormat(context),
        ).show()
    }
    Column {
        HaloNote(stringResource(R.string.s36_reminder_note))
        if (!context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            HaloNote(stringResource(R.string.s36_notify_off))
        }
        val off = stringResource(R.string.s36_not_set)
        NavRow(
            stringResource(R.string.s36_bedtime), plan.bedtime?.let { TimeOfDay.minutes(it) } ?: off,
            onClick = { pick(true) }, below = true, divider = false,
        )
        if (plan.bedtime != null) ActionRow(
            stringResource(R.string.s36_bed_off), { onPlan { it.copy(bedtime = null, checkedBed = null) } },
        )
        NavRow(
            stringResource(R.string.s36_training_time), plan.workout?.let { batteryTime(it) } ?: off,
            onClick = { pick(false) }, below = true,
        )
        if (plan.workout != null) ActionRow(
            stringResource(R.string.s36_training_off), { onPlan { it.copy(workout = null) } },
        )
    }
}
