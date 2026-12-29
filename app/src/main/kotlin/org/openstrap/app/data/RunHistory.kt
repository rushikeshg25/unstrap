package org.openstrap.app.data

import androidx.room.InvalidationTracker
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.openstrap.app.data.db.HealthDao
import java.util.concurrent.atomic.AtomicLong

/** Keep only derived values, for one date window. Any relevant Room invalidation expires the snapshot. */
internal class RunHistory(private val dao: HealthDao, tracker: InvalidationTracker) {
    private val generation = AtomicLong()
    private val lock = Mutex()
    private var cached: List<RunReview> = emptyList()
    private var window: LongRange? = null
    private var version = -1L

    init {
        tracker.addObserver(object : InvalidationTracker.Observer("app_workout", "app_workout_route", "app_workout_hr") {
            override fun onInvalidated(tables: Set<String>) { generation.incrementAndGet() }
        })
    }

    suspend fun recent(from: Long, to: Long): List<RunReview> = lock.withLock {
        val current = generation.get()
        if (window != from..to || version != current) {
            cached = RunReview.recent(dao, from, to)
            window = from..to
            version = current
        }
        cached
    }
}
