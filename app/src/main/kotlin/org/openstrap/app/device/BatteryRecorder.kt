package org.openstrap.app.device

import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.openstrap.app.data.BatteryPoint
import org.openstrap.app.data.catching
import org.openstrap.app.data.settings.SettingsStore

/** Listen to existing state changes. Never read the strap on a timer or subscribe to live heart rate. */
internal fun CoroutineScope.recordBattery(
    settings: SettingsStore, link: StateFlow<ConnectionState>, workout: StateFlow<WorkoutState>,
) = launch {
    settings.batteryEnabled.collectLatest { enabled ->
        if (!enabled) return@collectLatest
        var fresh = true
        val recording = workout.map { it is WorkoutState.Recording && !it.paused }.distinctUntilChanged()
        combine(link, recording) { state, training ->
            val connected = state as? ConnectionState.Connected
            val level = connected?.batteryPercent
            if (level == null) null else Triple(level, connected.charging, training)
        }.distinctUntilChanged().collect { event ->
            if (event == null) fresh = true
            else {
                val (level, charging, training) = event
                val point = BatteryPoint(Instant.now().epochSecond, level, charging, training, fresh)
                fresh = catching { settings.recordBattery(point) }.isFailure
            }
        }
    }
}
