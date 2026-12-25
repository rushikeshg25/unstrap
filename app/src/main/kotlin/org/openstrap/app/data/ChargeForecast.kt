package org.openstrap.app.data

import kotlin.math.ceil

/** A blended discharge rate across observed use. No extrapolation across gaps, charges or level increases. */
internal data class ChargeForecast(val emptyAt: Long, val reserveAt: Long, val dailyDrop: Double) {
    companion object {
        const val RESERVE = 10
        const val DAY = 86_400L
        private const val MIN_DROP = 3
        private const val MIN_SPAN = 6 * 3600L
        private const val FRESH_FOR = 8 * 3600L
        private const val MAX_DAYS = 60

        fun estimate(history: BatteryHistory, now: Long): ChargeForecast? {
            val points = history.points
            val last = latestReading(history, now) ?: return null
            return project(last, points)
        }

        /** A workout boundary repeats the last level. It cannot make a stale reading fresh. */
        fun latestReading(history: BatteryHistory, now: Long): BatteryPoint? {
            val points = history.points
            var index = points.lastIndex
            while (index > 0) {
                val point = points[index]
                val previous = points[index - 1]
                if (point.newLink || point.charging != previous.charging || point.level != previous.level) break
                index--
            }
            return points.getOrNull(index)?.takeIf { !it.charging && now - it.at in 0..FRESH_FOR }
        }

        private fun project(last: BatteryPoint, points: List<BatteryPoint>): ChargeForecast? {
            var elapsed = 0L
            var drop = 0
            for (i in 1 until points.size) {
                val a = points[i - 1]
                val b = points[i]
                val discharging = !a.charging && !b.charging && b.level <= a.level
                if (!discharging || b.at <= a.at || !BatteryHistory.continuous(a, b)) continue
                elapsed += b.at - a.at
                drop += a.level - b.level
            }
            if (elapsed < MIN_SPAN || drop < MIN_DROP) return null
            val secondsPerPoint = elapsed.toDouble() / drop
            val remaining = ceil(last.level * secondsPerPoint).toLong()
            val reserve = ceil((last.level - RESERVE).coerceAtLeast(0) * secondsPerPoint).toLong()
            return if (remaining > MAX_DAYS * DAY) null
            else ChargeForecast(last.at + remaining, last.at + reserve, DAY / secondsPerPoint)
        }
    }
}
