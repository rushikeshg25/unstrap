package org.openstrap.app.device

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Zepp's `yt00` on a step push: notify goes off only behind the app, with no phone workout, once per 1.5 s. */
@OptIn(ExperimentalCoroutinesApi::class)
class StepsNotifyTest {
    @Test fun firmwareDefersBothChangesAndRechecksDemandWhenItFinishes() = runTest {
        val visible = MutableStateFlow(true)
        val recording = MutableStateFlow(false)
        val updating = MutableStateFlow(true)
        val trial = MutableStateFlow(false)
        val sent = mutableListOf<Boolean>()
        backgroundScope.launch { StepsNotify.follow(visible, recording, updating, trial) { sent.add(it) } }
        advanceTimeBy(2_000)
        assertTrue(sent.isEmpty())
        updating.value = false
        advanceTimeBy(2_000)
        assertEquals(listOf(true), sent)
        visible.value = false
        advanceTimeBy(500)
        updating.value = true
        advanceTimeBy(2_000)
        assertEquals(listOf(true), sent)
        updating.value = false
        advanceTimeBy(2_000)
        assertEquals(listOf(true, false), sent)
    }

    @Test fun hiddenStartNeedsOptInButAnActiveWorkoutKeepsItsSubscription() = runTest {
        val recording = MutableStateFlow(false)
        val trial = MutableStateFlow(false)
        val sent = mutableListOf<Boolean>()
        backgroundScope.launch {
            StepsNotify.follow(MutableStateFlow(false), recording, MutableStateFlow(false), trial) { sent.add(it) }
        }
        runCurrent()
        recording.value = true
        advanceTimeBy(2_000)
        assertTrue(sent.isEmpty())
        trial.value = true
        advanceTimeBy(2_000)
        trial.value = false
        advanceTimeBy(2_000)
        assertEquals(listOf(true), sent)
        recording.value = false
        advanceTimeBy(2_000)
        assertEquals(listOf(true, false), sent)
    }

    @Test fun pushCannotRaceAnInFlightSubscribeOrDeadlockItsReply() = runTest {
        val gate = StepsGate()
        val sent = mutableListOf<Boolean>()
        suspend fun stray(t: Long) = gate.onPush(byteArrayOf(7), t, { false }) { sent.add(false) }
        gate.change(true, 10) {
            stray(11)
            sent.add(true)
        }
        stray(2000)
        gate.change(false, 2100) { sent.add(false) }
        stray(2200)
        stray(4000)
        assertEquals(listOf(true, false, false), sent)
    }

    @Test fun `a workout keeps one subscription across app visibility changes`() = runTest {
        val visible = MutableStateFlow(true)
        val recording = MutableStateFlow(false)
        val sent = mutableListOf<Boolean>()
        backgroundScope.launch { StepsNotify.follow(visible, recording, MutableStateFlow(false), MutableStateFlow(true)) { sent.add(it) } }
        runCurrent()
        assertEquals(listOf(true), sent)
        visible.value = false
        advanceTimeBy(500)
        recording.value = true
        advanceTimeBy(2_000)
        visible.value = true
        advanceTimeBy(2_000)
        visible.value = false
        advanceTimeBy(2_000)
        assertEquals(listOf(true), sent)
        recording.value = false
        advanceTimeBy(1_501)
        assertEquals(listOf(true, false), sent)
    }

    @Test fun `a background workout subscribes and disconnect cancels a pending change`() = runTest {
        val visible = MutableStateFlow(false)
        val recording = MutableStateFlow(false)
        val sent = mutableListOf<Boolean>()
        val link = backgroundScope.launch { StepsNotify.follow(visible, recording, MutableStateFlow(false), MutableStateFlow(true)) { sent.add(it) } }
        runCurrent()
        visible.value = true
        advanceTimeBy(500)
        visible.value = false
        advanceTimeBy(2_000)
        assertTrue(sent.isEmpty())
        recording.value = true
        advanceTimeBy(1_501)
        assertEquals(listOf(true), sent)
        recording.value = false
        advanceTimeBy(500)
        link.cancel()
        advanceTimeBy(2_000)
        assertEquals(listOf(true), sent)
    }

    @Test fun `a missing reply does not suppress the next request or start an endless retry`() = runTest {
        val visible = MutableStateFlow(false)
        val recording = MutableStateFlow(false)
        val sent = mutableListOf<Boolean>()
        backgroundScope.launch {
            StepsNotify.follow(visible, recording, MutableStateFlow(false), MutableStateFlow(true)) {
                sent += it
                sent.size > 1
            }
        }
        runCurrent()
        visible.value = true
        advanceTimeBy(30_000)
        assertEquals(listOf(true), sent)
        recording.value = true
        advanceTimeBy(2_000)
        assertEquals(listOf(true, true), sent)
        visible.value = false
        advanceTimeBy(2_000)
        recording.value = false
        advanceTimeBy(2_000)
        assertEquals(listOf(true, true, false), sent)
    }

    private val push = byteArrayOf(0x07, 0x01, 0x10, 0x27, 0x00, 0x00)
    private val longAgo = 10_000L

    @Test fun `a push cannot close the subscription during a handoff`() {
        assertFalse(StepsNotify.offOnPush(push, appVisible = false, workoutActive = false, sinceLastOffMs = longAgo, subscribed = true))
    }

    @Test fun `a push behind the app with no workout turns notify off`() {
        assertTrue(StepsNotify.offOnPush(push, appVisible = false, workoutActive = false, sinceLastOffMs = longAgo))
    }

    @Test fun `a push with the app in front or a workout recording leaves it on`() {
        assertFalse(StepsNotify.offOnPush(push, appVisible = true, workoutActive = false, sinceLastOffMs = longAgo))
        assertFalse(StepsNotify.offOnPush(push, appVisible = false, workoutActive = true, sinceLastOffMs = longAgo))
    }

    @Test fun `a query reply or an ack is not a push`() {
        val reply = byteArrayOf(0x04, 0x01, 0x01, 0x10, 0x27, 0x00, 0x00)
        assertFalse(StepsNotify.offOnPush(reply, appVisible = false, workoutActive = false, sinceLastOffMs = longAgo))
        assertFalse(StepsNotify.offOnPush(byteArrayOf(0x06, 0x01), appVisible = false, workoutActive = false, sinceLastOffMs = longAgo))
        assertFalse(StepsNotify.offOnPush(ByteArray(0), appVisible = false, workoutActive = false, sinceLastOffMs = longAgo))
    }

    @Test fun `a second push within 1_5 s sends no second off`() {
        assertFalse(StepsNotify.offOnPush(push, appVisible = false, workoutActive = false, sinceLastOffMs = 1_000))
        assertTrue(StepsNotify.offOnPush(push, appVisible = false, workoutActive = false, sinceLastOffMs = 1_500))
    }
}
