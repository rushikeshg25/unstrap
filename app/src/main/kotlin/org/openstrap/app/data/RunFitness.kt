package org.openstrap.app.data

import kotlin.math.roundToInt
import org.openstrap.app.data.db.ActivityMinute

/** Pace is always seconds per kilometre until the presentation layer converts it. */
internal object RunFitness {
    private const val KM = 1000
    private const val MIN_ALTITUDE = 0.8
    private const val MIN_STEP_RATE = 90
    private const val MAX_STEP_RATE = 250
    private const val MINUTE = 60L
    private const val SAMPLE = 3
    private const val HALF = 2
    private const val CLIMB_COST = 8
    private const val MIN_METRES = 500
    private const val MAX_GRADE = 0.15
    private const val FIVE = 5
    private const val THRESHOLD_FACTOR = 1.07
    private val ratios = listOf(1.38, 1.24, 1.12, 1.0, 0.91, 0.82)

    /** Illustrative training paces, not a lab threshold. */
    fun zones(seconds: Long) = ratios.map { it * seconds * THRESHOLD_FACTOR / FIVE }

    data class Technique(val stride: RunCalibration?, val up: Int?, val down: Int?, val adjusted: Double?)

    fun technique(track: List<Route.Point>, minutes: List<ActivityMinute>): Technique? {
        if (track.size < 2 || (1..track.lastIndex).any { SignalQuality.breaks(track, it) }) return null
        val stride = stride(track, minutes)
        val heights = track.filter { it.altitude?.isFinite() == true }
        val distance = Route.distanceOnTrack(track, emptyList())
        val reliable = heights.size >= MIN_ALTITUDE * track.size && distance >= MIN_METRES
        val up = if (reliable) Route.climb(heights) else null
        val down = if (reliable) Route.climb(heights.asReversed()) else null
        val adjusted = up?.takeIf { it <= distance * MAX_GRADE }?.let {
            (track.last().t - track.first().t) * KM.toDouble() / (distance + CLIMB_COST * it)
        }
        return Technique(stride, up?.roundToInt(), down?.roundToInt(), adjusted)
    }

    private fun stride(points: List<Route.Point>, rows: List<ActivityMinute>): RunCalibration? {
        val data = rows.filter { it.timestamp >= points.first().t && it.timestamp + MINUTE <= points.last().t }
        if (data.size < SAMPLE || data.any { it.steps !in MIN_STEP_RATE..MAX_STEP_RATE }) return null
        val continuous = data.zipWithNext().all { (a, b) -> b.timestamp - a.timestamp == MINUTE }
        val from = data.first().timestamp
        val until = data.last().timestamp + MINUTE
        val line = listOf(Route.positionAt(points, from)) + points.filter { it.t in (from + 1) until until } +
            Route.positionAt(points, until)
        val cm = Route.distanceOnTrack(line, emptyList()) * CM / data.sumOf { it.steps }
        return if (continuous && cm in lengths) RunCalibration(cm.roundToInt(), data.sumOf { it.steps } / data.size) else null
    }

    private val lengths = 30.0..260.0
    private const val CM = 100

    fun intervalSpread(seconds: List<Long>): Int? {
        val usable = seconds.filter { it > 0 }
        return if (usable.size < HALF) null else (usable.max() - usable.min()).toInt()
    }
}
