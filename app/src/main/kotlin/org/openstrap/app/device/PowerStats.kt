package org.openstrap.app.device

/** Timers for this process only. No health readings, addresses, persistent writes or sampling job. */
internal class UsageTimer(private val clock: () -> Long = { System.nanoTime() / NANOS_PER_MS }) {
    data class Reading(val starts: Int, val millis: Long)
    private var starts = 0
    private var elapsed = 0L
    private var since: Long? = null
    private var limit = Long.MAX_VALUE

    @Synchronized
    fun start(timeout: Long = Long.MAX_VALUE) {
        if (since == null) {
            since = clock()
            starts++
            limit = timeout
        }
    }

    @Synchronized
    fun stop() {
        elapsed = snapshot().millis
        since = null
    }

    @Synchronized
    fun snapshot() = Reading(starts, elapsed + (since?.let { (clock() - it).coerceIn(0, limit) } ?: 0L))

    private companion object {
        const val NANOS_PER_MS = 1_000_000L
    }
}

internal object PowerStats {
    val rateChanges = java.util.concurrent.atomic.AtomicInteger()
    val reposts = java.util.concurrent.atomic.AtomicInteger()
    val skipped = java.util.concurrent.atomic.AtomicInteger()
    val connection = UsageTimer()
    val stream = UsageTimer()
    val location = UsageTimer()
    val wake = UsageTimer()
    val sync = UsageTimer()
    val export = UsageTimer()
}
