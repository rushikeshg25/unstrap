package org.openstrap.app.data

import org.openstrap.app.data.HeartTimeline.Source

internal data class WorkoutQuality(
    val active: Int,
    val missing: Int,
    val live: Int,
    val longestGap: Int,
    val gpsSeconds: Int?,
) {
    val recovered get() = (active - live - missing).coerceAtLeast(0)

    enum class Advice { Gap, Recovered, Live }

    val advice get() = when {
        missing > 0 -> Advice.Gap
        recovered > 0 -> Advice.Recovered
        else -> Advice.Live
    }

    companion object {
        fun measure(timeline: HeartTimeline, route: List<Route.Point>?): WorkoutQuality {
            var longest = 0
            var gap = 0
            for (i in 0 until timeline.length) {
                gap = if (timeline.at(i) == Source.Missing) gap + 1 else 0
                longest = maxOf(gap, longest)
            }
            // One usable saved fix covers its own second. Never interpolate across reception gaps.
            val gps = route?.let { points ->
                Route.clean(points).count { p ->
                    val offset = p.t - timeline.start
                    offset in 0 until timeline.length.toLong() && timeline.at(offset.toInt()) != Source.Paused
                }
            }
            return WorkoutQuality(
                timeline.length - timeline.seconds(Source.Paused), timeline.seconds(Source.Missing),
                timeline.seconds(Source.Live), longest, gps,
            )
        }
    }
}
