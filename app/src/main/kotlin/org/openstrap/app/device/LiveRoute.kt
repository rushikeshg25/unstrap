package org.openstrap.app.device

import org.openstrap.app.data.Route

/** Keep every raw fix. After settlement, validate only the new point. Late fixes restart the canonical filter. */
internal class LiveRoute private constructor(
    private val points: RecordingList<Route.Point>,
    override val accepted: RecordingList<Route.Point>,
    private val latest: Long,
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
        return LiveRoute(next, kept, point.t)
    }

    companion object {
        fun from(raw: List<Route.Point> = emptyList()) = LiveRoute(
            RecordingList.from(raw), RecordingList.from(Route.clean(raw)), raw.maxOfOrNull { it.t } ?: Long.MIN_VALUE,
        )
    }
}
