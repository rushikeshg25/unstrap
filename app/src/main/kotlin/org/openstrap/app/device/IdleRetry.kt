package org.openstrap.app.device

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Android 12 reports an address. Later versions can supply just an association ID. */
internal data class AbsentStrap(val address: String? = null, val id: Int? = null) {
    fun matches(paired: String?, association: Int?): Boolean =
        paired != null && (address.equals(paired, ignoreCase = true) || (id != null && id == association))
}

/** Only extends a pending retry. Cancellation, manual disconnect and final errors stay with ConnectionManager. */
internal class IdleRetry {
    val absent = MutableStateFlow<AbsentStrap?>(null)
    val inUse = MutableStateFlow(false)

    suspend fun waitForRetry(normalMs: Long, scheduled: (Long) -> Unit = {}, paired: suspend (AbsentStrap) -> Boolean) {
        val missing = absent.value
        val keepNormal = normalMs <= QUICK_RETRY_MS || inUse.value
        if (keepNormal || missing == null || !paired(missing)) {
            scheduled(normalMs)
            delay(normalMs)
        } else {
            // Keep a bounded fallback in case Android misses the next appearance.
            scheduled(MAX_WAIT_MS)
            withTimeoutOrNull(MAX_WAIT_MS) {
                combine(absent, inUse) { current, active -> active || current != missing }.first { it }
            }
        }
    }

    private companion object {
        const val QUICK_RETRY_MS = 15_000L
        const val MAX_WAIT_MS = 600_000L
    }
}
