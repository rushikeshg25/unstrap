package org.openstrap.app.device

import org.openstrap.app.data.Route

/** Keep every raw fix. After settlement, validate only the new point. Late fixes restart the canonical filter. */
internal class LiveRoute private constructor(
    private val points: RecordingList<Route.Point>,
    override val accepted: RecordingList<Route.Point>,
    private val latest: Long,
    val series: Any = Any(),
) : AbstractList<Route.Point>(), Route.Filtered {
    override val size get() = points.size
    override fun get(index: Int) = points[index]

    fun append(point: Route.Point): LiveRoute {
        val next = points.append(point)
        if (point.t <= latest) return from(next)
        val last = accepted.lastOrNull()
        val kept = when {
            point.accuracy.isNaN() || point.accuracy > Route.MAX_ACCURACY_M -> accepted
            last == null -> RecordingList.from(Route.clean(next))
            Route.meters(last, point) / (point.t - last.t) > Route.MAX_SPEED_MS -> accepted
            else -> accepted.append(point)
        }
        return LiveRoute(next, kept, point.t, series)
    }

    companion object {
        fun from(raw: List<Route.Point> = emptyList()) = LiveRoute(
            RecordingList.from(raw), RecordingList.from(Route.clean(raw)), raw.maxOfOrNull { it.t } ?: Long.MIN_VALUE,
        )
    }
}

/**
 * Adaptive mode's live distance only. Recompute the recent tail with overlap on both sides of the seam.
 * A late fix starts a new series. Saving, trimming, map display and export always use the full smoother.
 */
internal class RollingTrack {
    private val line = ArrayList<Route.Point>()
    private var series: Any? = null
    private var moving: List<Route.Point> = emptyList()

    fun update(route: LiveRoute): List<Route.Point> {
        val points = route.accepted
        if (series !== route.series) {
            series = route.series
            line.clear()
            moving = emptyList()
        }
        if (line.size == points.size) return moving
        val keep = (line.size - WINDOW).coerceAtLeast(0)
        val begin = (keep - WINDOW).coerceAtLeast(0)
        val tail = Route.smooth(points.subList(begin, points.size))
        line.subList(keep, line.size).clear()
        line.addAll(tail.subList(keep - begin, tail.size))
        moving = Route.moving(line)
        return moving
    }

    private companion object {
        const val WINDOW = 60
    }
}
