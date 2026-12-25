package org.openstrap.app.device

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.openstrap.app.data.BatteryPoint
import org.openstrap.app.data.settings.PairedDevice
import org.openstrap.app.data.settings.SettingsStore
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChargeReminderTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun schedulesOnceAndChecksCurrentStateBeforePosting() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val notifications = app.getSystemService(NotificationManager::class.java)
        val store = SettingsStore.of(PreferenceDataStoreFactory.create(scope = backgroundScope) {
            folder.root.resolve("charge.preferences_pb")
        })
        store.savePairedDevice(PairedDevice("A", "sample", "test"))
        store.setBatteryHistory(true)
        val now = Instant.now().epochSecond
        store.recordBattery(BatteryPoint(now, 8, false, false))
        store.updateChargePlan { it.copy(workout = now + 1800) }
        repeat(2) { ChargeReminders.schedule(app, store.chargePlan.first()) }
        val receiver = ComponentName(app, ChargeReminderReceiver::class.java)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, app.packageManager.getComponentEnabledSetting(receiver))
        assertEquals(1, alarms.scheduledAlarms.size)
        ChargeReminders.deliver(app, store, true)
        assertEquals(1, notifications.activeNotifications.size)
        assertNull(store.chargePlan.first().workout)
        assertEquals(0, alarms.scheduledAlarms.size)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, app.packageManager.getComponentEnabledSetting(receiver))
        notifications.cancelAll()
        ChargeReminders.deliver(app, store, true)
        assertEquals(0, notifications.activeNotifications.size)
        store.updateChargePlan { it.copy(workout = now + 1200) }
        store.recordBattery(BatteryPoint(now, 9, true, false))
        ChargeReminders.deliver(app, store, true)
        assertEquals(0, notifications.activeNotifications.size)
        store.updateChargePlan { it.copy(workout = now - 1) }
        ChargeReminders.deliver(app, store, true)
        assertNull(store.chargePlan.first().workout)
    }
}
