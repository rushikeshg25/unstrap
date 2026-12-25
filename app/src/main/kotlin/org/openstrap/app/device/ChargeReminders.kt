package org.openstrap.app.device

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.openstrap.app.MainActivity
import org.openstrap.app.OpenStrapApp
import org.openstrap.app.R
import org.openstrap.app.data.ChargePlan
import org.openstrap.app.data.settings.SettingsStore

/** One inexact check before the next event. A late delivery never posts after the event starts. */
internal object ChargeReminders {
    private const val ID = 7412
    private const val CHANNEL = "strap_charge"
    private const val SECOND = 1000L
    private const val WINDOW = 15 * 60 * SECOND
    const val ACTION = "org.openstrap.app.CHECK_CHARGE"

    fun schedule(context: Context, plan: ChargePlan) {
        val next = plan.next(ZonedDateTime.now())
        // Keep the receiver dormant on boot and clock changes until someone opts in.
        val receiver = ComponentName(context, ChargeReminderReceiver::class.java)
        val state = if (next == null) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        val pm = context.packageManager
        if (pm.getComponentEnabledSetting(receiver) != state) {
            pm.setComponentEnabledSetting(receiver, state, PackageManager.DONT_KILL_APP)
        }
        val intent = Intent(ACTION).setComponent(receiver)
        val flags = if (next == null) PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_UPDATE_CURRENT
        val alarm = PendingIntent.getBroadcast(context, ID, intent, PendingIntent.FLAG_IMMUTABLE or flags) ?: return
        val manager = context.getSystemService(AlarmManager::class.java)
        if (next == null) manager.cancel(alarm)
        else manager.setWindow(AlarmManager.RTC_WAKEUP, next.due * SECOND, WINDOW, alarm)
    }

    suspend fun deliver(context: Context, settings: SettingsStore, checkDue: Boolean) {
        val now = ZonedDateTime.now()
        val plan = settings.chargePlan.first()
        if (plan.workout != null && plan.workout <= now.toEpochSecond()) {
            settings.updateChargePlan { it.copy(workout = it.workout?.takeIf { time -> time > now.toEpochSecond() }) }
        }
        val check = plan.next(now)
        if (checkDue && check != null && check.due <= now.toEpochSecond()) {
            val history = settings.batteryHistory.first()
            var claimed = false
            settings.updateChargePlan { current ->
                claimed = current.next(now) == check
                if (claimed) current.checked(check) else current
            }
            if (claimed && history != null && check.lowBattery(history, now.toEpochSecond())) show(context, check.sleep)
        }
        schedule(context, settings.chargePlan.first())
    }

    private fun show(context: Context, sleep: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        val title = context.getString(R.string.s36_charge_title)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, title, NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_STRAP, true)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap = PendingIntent.getActivity(context, ID, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val text = context.getString(if (sleep) R.string.s36_sleep_alert else R.string.s36_workout_alert)
        manager.notify(
            ID, NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_unstrap)
                .setContentTitle(title).setContentText(text).setContentIntent(tap)
                .setAutoCancel(true).build(),
        )
    }
}

class ChargeReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = (context.applicationContext as? OpenStrapApp)?.container ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                ChargeReminders.deliver(context, app.settings, intent.action == ChargeReminders.ACTION)
            } finally {
                pending.finish()
            }
        }
    }
}
