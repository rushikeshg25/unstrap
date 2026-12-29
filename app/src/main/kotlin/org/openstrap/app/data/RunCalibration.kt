package org.openstrap.app.data

import org.openstrap.app.data.db.ActivityMinute
import kotlin.math.abs
import kotlin.math.roundToInt

/** Centimetres per step at a measured cadence. Never apply to walking or replace a measured GPS segment. */
internal data class RunCalibration(val cm: Int, val cadence: Int) {
    fun encode() = "$cm,$cadence"

    fun metresAt(spm: Int): Float? =
        if (abs(cadence - spm) <= TOLERANCE) cm / CM else null

    companion object {
        private const val CM = 100f
        private const val MINUTE = 60L
        private const val MIN_MINUTES = 10
        private const val TOLERANCE = 10
        private val length = 45..220
        private val rate = 120..230

        fun parse(value: String?): RunCalibration? {
            val fields = value?.split(',')?.takeIf { it.size == 2 } ?: return null
            val cm = fields[0].toIntOrNull()?.takeIf { it in length }
            val cadence = fields[1].toIntOrNull()?.takeIf { it in rate }
            return if (cm != null && cadence != null) RunCalibration(cm, cadence) else null
        }

        /** Compare full, aligned minutes. Never credit missing minutes with zero steps. */
        fun learn(points: List<Route.Point>, activity: List<ActivityMinute>): RunCalibration? {
            val valid = points.size >= 2 && points.all { it.lat in -90.0..90.0 && it.lon in -180.0..180.0 } &&
                (1..points.lastIndex).none { SignalQuality.breaks(points, it) }
            if (!valid) return null
            val first = points.first().t
            val last = points.last().t
            val minutes = activity.filter { it.timestamp >= first && it.timestamp + MINUTE <= last }
            val continuous = minutes.size >= MIN_MINUTES && minutes.all { it.steps in rate } &&
                minutes.zipWithNext().all { (a, b) -> b.timestamp - a.timestamp == MINUTE }
            return if (continuous) estimate(points, minutes) else null
        }

        private fun estimate(points: List<Route.Point>, minutes: List<ActivityMinute>): RunCalibration? {
            val begin = minutes.first().timestamp
            val end = minutes.last().timestamp + MINUTE
            val aligned = listOf(Route.positionAt(points, begin)) + points.filter { it.t > begin && it.t < end } +
                Route.positionAt(points, end)
            val steps = minutes.sumOf { it.steps }
            val cm = Route.distanceOnTrack(aligned, emptyList()) * CM / steps
            return if (cm.isFinite() && cm.roundToInt() in length) RunCalibration(cm.roundToInt(), steps / minutes.size) else null
        }
    }
}
