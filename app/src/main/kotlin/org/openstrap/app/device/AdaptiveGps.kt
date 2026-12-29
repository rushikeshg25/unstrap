package org.openstrap.app.device

import org.openstrap.app.data.GpsRate
import org.openstrap.app.data.Route
import kotlin.math.abs

/** Adaptive mode starts at 1 s on every start/resume. Slow down only after a sustained, straight track. */
internal class AdaptiveGps(private val walking: Boolean) {
    private var previous: Route.Point? = null
    private var stableSince: Long? = null
    private var heading: Float? = null

    fun next(point: Route.Point): GpsRate {
        val last = previous
        previous = point
        val speed = point.speed
        val bearing = point.bearing
        val elapsed = if (last == null) 0 else point.t - last.t
        val straight = bearing != null && heading?.let { abs(Math.IEEEremainder((bearing - it).toDouble(), CIRCLE)) <= TURN } == true
        val consistent = point.accuracy in 0f..Route.SETTLED_ACCURACY_M && elapsed in 1..MAX_GAP &&
            speed != null && speed in MIN_SPEED..Route.MAX_SPEED_MS.toFloat() &&
            last?.speed?.let { abs(it - speed) <= SPEED_DELTA } == true && straight
        if (!consistent) {
            stableSince = point.t
            heading = bearing
        }
        return when {
            !consistent || point.t - (stableSince ?: point.t) < STABLE_SECONDS -> GpsRate.Precision
            walking && speed <= WALK_SPEED -> GpsRate.Endurance
            else -> GpsRate.Balanced
        }
    }

    private companion object {
        const val CIRCLE = 360.0
        const val TURN = 22.0
        const val SPEED_DELTA = 1.0f
        const val WALK_SPEED = 2.0f
        const val MIN_SPEED = 0.5f
        const val MAX_GAP = 10L
        const val STABLE_SECONDS = 24L
    }
}

/** Fixed battery-saving modes first try to settle at the same rate as Precision. */
internal class GpsStartup(private val selected: GpsRate) {
    private val recent = ArrayDeque<Route.Point>()
    private var settled = false

    fun next(point: Route.Point): GpsRate {
        if (!settled) {
            if (recent.size == Route.SETTLE_FIXES) recent.removeFirst()
            recent.addLast(point)
            settled = recent.size == Route.SETTLE_FIXES && Route.clean(recent).size == Route.SETTLE_FIXES
        }
        return if (settled) selected else GpsRate.Precision
    }
}
