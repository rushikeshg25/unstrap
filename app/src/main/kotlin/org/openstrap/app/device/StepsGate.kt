package org.openstrap.app.device

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One writer per connection. The push collector must never wait for a subscription acknowledgement. */
internal class StepsGate {
    private val lock = Mutex()
    private var offAt = Long.MIN_VALUE / 2
    private var subscribed = false

    suspend fun change(on: Boolean, now: Long, send: suspend () -> Boolean): Boolean = lock.withLock {
        subscribed = on
        if (!on) offAt = now
        send()
    }

    suspend fun onPush(payload: ByteArray, now: Long, wanted: () -> Boolean, stop: suspend () -> Unit) {
        if (!lock.tryLock()) return
        try {
            if (StepsNotify.offOnPush(payload, wanted(), false, now - offAt, subscribed)) {
                offAt = now
                stop()
            }
        } finally {
            lock.unlock()
        }
    }
}
