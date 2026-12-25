package org.openstrap.app.device

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** A paused workout's active time is fixed. A sync can still fill an earlier gap. */
internal suspend fun awaitCalorieChange(state: StateFlow<WorkoutState>, syncs: StateFlow<Long>, start: Long, version: Long) {
    combine(state, syncs) { current, latest ->
        val same = current is WorkoutState.Recording && current.workout.start == start && current.paused
        !same || latest != version
    }.first { it }
}

internal suspend fun StateFlow<WorkoutState>.waitWhilePaused() {
    if ((value as? WorkoutState.Recording)?.paused == true) {
        first { it !is WorkoutState.Recording || !it.paused }
    }
}
