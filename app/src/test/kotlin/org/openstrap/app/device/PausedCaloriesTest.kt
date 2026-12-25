package org.openstrap.app.device

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstrap.app.data.db.AppWorkout

@OptIn(ExperimentalCoroutinesApi::class)
class PausedCaloriesTest {
    @Test fun waitsThroughIdleTimeAndWakesOnSyncResumeOrEnd() = runTest {
        val paused = WorkoutState.Recording(AppWorkout(10, null, 1, pausedAt = 60), 190)
        val state = MutableStateFlow<WorkoutState>(paused)
        val synced = MutableStateFlow(0L)
        fun waiting(version: Long = synced.value) = launch { awaitCalorieChange(state, synced, 10, version) }
        val clock = launch { state.waitWhilePaused() }
        val first = waiting()
        advanceTimeBy(600_000)
        state.value = paused.copy(restExtra = 5)
        runCurrent()
        assertFalse(first.isCompleted)
        synced.value++
        runCurrent()
        assertTrue(first.isCompleted)
        val late = waiting(version = 0)
        runCurrent()
        assertTrue(late.isCompleted)
        assertFalse(clock.isCompleted)
        val second = waiting()
        runCurrent()
        state.value = paused.copy(workout = paused.workout.withPause(60, 90))
        runCurrent()
        assertTrue(second.isCompleted)
        assertTrue(clock.isCompleted)
        state.value = paused
        val last = waiting()
        runCurrent()
        state.value = WorkoutState.Idle
        runCurrent()
        assertTrue(last.isCompleted)
    }
}
