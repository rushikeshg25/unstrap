package org.openstrap.app.device

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IdleRetryTest {
    @Test fun onlyConfirmedIdleAbsenceExtendsLaterRetriesAndNeverForever() = runTest {
        val retry = IdleRetry()
        suspend fun elapsed(ms: Long): Long {
            val start = currentTime
            retry.waitForRetry(ms) { it.matches("AA:BB", 7) }
            return currentTime - start
        }
        assertEquals(30_000L, elapsed(30_000))
        retry.absent.value = AbsentStrap(id = 8)
        assertEquals(30_000L, elapsed(30_000))
        retry.absent.value = AbsentStrap(address = "aa:bb")
        assertEquals(15_000L, elapsed(15_000))
        assertEquals(600_000L, elapsed(30_000))
        retry.inUse.value = true
        assertEquals(30_000L, elapsed(30_000))
    }

    @Test fun appearanceOrActiveUseEndsTheExtraWaitAndCancellationWins() = runTest {
        val retry = IdleRetry()
        fun pending() = launch { retry.waitForRetry(60_000) { it.matches("AA:BB", 7) } }
        retry.absent.value = AbsentStrap(id = 7)
        val first = pending()
        advanceTimeBy(90_000)
        assertFalse(first.isCompleted)
        retry.absent.value = null
        runCurrent()
        assertTrue(first.isCompleted)
        retry.absent.value = AbsentStrap(id = 7)
        val second = pending()
        val stopped = pending()
        runCurrent()
        stopped.cancel()
        retry.inUse.value = true
        runCurrent()
        assertTrue(second.isCompleted)
        assertTrue(stopped.isCancelled)
    }
}
