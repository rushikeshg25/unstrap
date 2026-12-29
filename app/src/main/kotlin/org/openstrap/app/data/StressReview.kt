package org.openstrap.app.data

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

internal object StressReview {
    private const val POINT_SECONDS = 300L
    private const val MINUTE = 60
    private const val WORK_START = 9
    private const val WORK_END = 17
    private const val WEEKEND_START = 6
    private const val EVENING_HOURS = 2L
    private const val MIN_SAMPLES = 3

    data class Slice(val calm: Int, val high: Int)
    data class Samples(val count: Int, val mean: Int?)

    /** Do not stretch a sample over a longer gap or over the open end of today. */
    fun hours(points: List<Recovery.ChargePoint>, zone: ZoneId, now: Long): Map<Int, Slice> {
        val totals = sortedMapOf<Int, Slice>()
        points.forEachIndexed { index, point ->
            val stop = minOf(now, point.t + POINT_SECONDS, points.getOrNull(index + 1)?.t ?: now)
            val length = ((stop - point.t).coerceAtLeast(0) / MINUTE).toInt()
            if (length == 0) return@forEachIndexed
            if (point.state != Recovery.State.Relax && point.state != Recovery.State.Stress) return@forEachIndexed
            val start = Instant.ofEpochSecond(point.t).atZone(zone)
            // A partial first sample or an offset change can straddle a local hour.
            val first = minOf(length, MINUTE - start.minute)
            add(totals, start.hour, point.state, first)
            if (first < length) add(totals, start.plusMinutes(first.toLong()).hour, point.state, length - first)
        }
        return totals
    }

    private fun add(totals: MutableMap<Int, Slice>, hour: Int, state: Recovery.State, length: Int) {
        val old = totals[hour] ?: Slice(0, 0)
        totals[hour] = if (state == Recovery.State.Relax) old.copy(calm = old.calm + length)
        else old.copy(high = old.high + length)
    }

    fun summarize(values: List<Int>) = Samples(values.size, values.takeIf { it.size >= MIN_SAMPLES }?.average()?.roundToInt())

    fun byPeriod(readings: List<Pair<Long, Int>>, zone: ZoneId, bed: LocalTime?): List<Samples> {
        val local = readings.map { Instant.ofEpochSecond(it.first).atZone(zone) to it.second }
        val (weekends, weekdays) = local.partition { it.first.dayOfWeek.value >= WEEKEND_START }
        val work = weekdays.filter { it.first.hour in WORK_START until WORK_END }
        val evening = local.filter { (at, _) ->
            bed != null && java.time.Duration.between(at.toLocalTime(), bed).seconds.let {
                Math.floorMod(it, DAY_SECONDS) in 1..EVENING_HOURS * HOUR_SECONDS
            }
        }
        return listOf(weekdays, weekends, work, evening).map { rows -> summarize(rows.map { it.second }) }
    }

    private const val HOUR_SECONDS = 3600L
    private const val DAY_SECONDS = 86400L
}
