package org.openstrap.app.device

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.openstrap.app.data.db.AppWorkout
import org.openstrap.app.data.settings.PairedDevice
import org.openstrap.app.data.settings.SettingsStore

@OptIn(ExperimentalCoroutinesApi::class)
class BatteryRecorderTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun changesAreRecordedOnlyWhileEnabledAndReconnectBreaksTheGraph() = runTest {
        val store = SettingsStore.of(PreferenceDataStoreFactory.create(scope = backgroundScope) {
            folder.root.resolve("battery.preferences_pb")
        })
        val connected = ConnectionState.Connected(88, null)
        val link = MutableStateFlow<ConnectionState>(connected)
        val workout = MutableStateFlow<WorkoutState>(WorkoutState.Idle)
        store.savePairedDevice(PairedDevice("A", "sample", "test"))
        backgroundScope.recordBattery(store, link, workout)
        runCurrent()
        assertNull(store.batteryHistory.first())
        store.setBatteryHistory(true)
        suspend fun read() = store.batteryHistory.first { it?.points?.isNotEmpty() == true }!!.points
        assertEquals(true, read().single().newLink)
        val w = AppWorkout(10L, null, 1)
        workout.value = WorkoutState.Recording(w, 190)
        store.batteryHistory.first { it?.points?.lastOrNull()?.training == true }
        link.value = connected.copy(batteryPercent = 84)
        store.batteryHistory.first { it?.trainingDrop() == 4 }
        workout.value = WorkoutState.Recording(w.copy(pausedAt = 20), 190)
        store.batteryHistory.first { it?.points?.lastOrNull()?.training == false }
        link.value = ConnectionState.Disconnected
        runCurrent()
        link.value = connected.copy(batteryPercent = 81)
        val rows = store.batteryHistory.first { it?.points?.lastOrNull()?.level == 81 }!!.points
        assertEquals(listOf(true, false, false, false, true), rows.map { it.newLink })
    }
}
