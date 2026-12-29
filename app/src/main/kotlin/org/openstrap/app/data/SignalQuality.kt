package org.openstrap.app.data

import kotlin.math.abs

/** Data quality hints only. Never edit source readings or infer activity from missing seconds. */
internal object SignalQuality {
    private const val JUMP = 30
    private const val RETURN = 5
    private const val SLOWEST = 8L
    private const val MIN_GAP = 3L
    private const val JITTER = 2L

    /** Both adjacent seconds must agree. Preserve sustained interval peaks. */
    fun spikes(live: List<Pair<Long, Int>>): Set<Long> {
        val times = mutableSetOf<Long>()
        for (i in 1 until live.lastIndex) {
            val (t, bpm) = live[i]
            val (left, before) = live[i - 1]
            val (right, after) = live[i + 1]
            val adjacent = left == t - 1 && right == t + 1
            val jump = minOf(abs(bpm - before), abs(bpm - after))
            if (adjacent && abs(before - after) <= RETURN && jump >= JUMP) times += t
        }
        return times
    }

    /** Infer local sampling cadence from neighboring fixes. One missed 8 s sample breaks a best effort. */
    fun breaks(points: List<Route.Point>, i: Int): Boolean {
        val gap = points[i].t - points[i - 1].t
        if (gap in 1..MIN_GAP) return false
        val left = if (i >= 2) points[i - 1].t - points[i - 2].t else 0L
        val right = if (i < points.lastIndex) points[i + 1].t - points[i].t else 0L
        val expected = maxOf(left, right).coerceIn(1, SLOWEST)
        return gap !in 1..maxOf(MIN_GAP, expected + JITTER)
    }
}
