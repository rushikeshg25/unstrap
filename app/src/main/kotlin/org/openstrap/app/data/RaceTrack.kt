package org.openstrap.app.data

import org.openstrap.app.R
import org.openstrap.app.i18n.Strings
import org.openstrap.app.data.db.AppWorkout
import kotlin.math.abs
import kotlin.math.roundToInt

private const val START_METERS = 10
private const val FINISH_TOLERANCE = 40
private const val OFF_COURSE_METERS = 65
private const val MATCH_TOLERANCE = 85
private const val MATCH_CHECKS = 20
private const val MAX_LENGTH_DIFFERENCE = 0.08
private const val SAMPLE_METERS = 5
private const val MIN_COURSE = 100
private const val MIDPOINT = 0.5

/** Keep the previous lead through a five-second dead band to avoid repeated buzzes at a tie. */
data class LiveRace(val course: RaceTrack, val seconds: Int? = null, val ahead: Boolean? = null) {
    fun update(gap: Int?): LiveRace = copy(
        seconds = gap, ahead = when {
            gap == null -> null
            gap > 5 -> true
            gap < -5 -> false
            else -> ahead
        },
    )

    fun label(strings: Strings = Strings.app): String = when {
        seconds == null -> strings.get(R.string.training_align)
        seconds == 0 -> strings.get(R.string.training_even)
        seconds > 0 -> strings.format(R.string.training_ahead, seconds)
        else -> strings.format(R.string.training_behind, -seconds)
    }
}

/** A saved, trimmed course. Time is moving time from the displayed start, excluding pauses. */
class RaceTrack private constructor(val workout: AppWorkout, val samples: List<Sample>) {
    data class Sample(val point: Route.Point, val meters: Double, val seconds: Long)
    val length get() = samples.last().meters
    val duration get() = WorkoutRecorder.activeSeconds(workout, requireNotNull(workout.end))

    /** Interpolate the reference at the same distance. Never compare an off-course or step-only position. */
    fun gap(meters: Double, seconds: Long, fix: Route.Point): Int? {
        if (meters < START_METERS || meters > length + FINISH_TOLERANCE || fix.accuracy > Route.MAX_ACCURACY_M) return null
        val target = at(meters)
        return (target.seconds - seconds).toInt().takeIf { Route.meters(target.point, fix) <= OFF_COURSE_METERS }
    }

    private fun at(meters: Double): Sample {
        val index = samples.binarySearchBy(meters) { it.meters }
        val right = if (index >= 0) index else -index - 1
        if (index >= 0 || right >= samples.size) return samples[right.coerceAtMost(samples.lastIndex)]
        val a = samples[right - 1]
        val b = samples[right]
        val ratio = (meters - a.meters) / (b.meters - a.meters)
        return Sample(if (ratio < MIDPOINT) a.point else b.point, meters, a.seconds + ((b.seconds - a.seconds) * ratio).roundToInt())
    }

    /** Direction matters. A similar distance alone doesn't make this the same course. */
    fun matches(other: RaceTrack): Boolean {
        if (workout.sportType != other.workout.sportType || abs(length - other.length) > length * MAX_LENGTH_DIFFERENCE) return false
        return (0..MATCH_CHECKS).all { i ->
            val fraction = i.toDouble() / MATCH_CHECKS
            Route.meters(at(length * fraction).point, other.at(other.length * fraction).point) <= MATCH_TOLERANCE
        }
    }

    companion object {
        fun from(workout: AppWorkout, points: List<Route.Point>): RaceTrack? {
            val end = workout.end
            if (!workout.keepRoute || end == null || end <= workout.from) return null
            val track = Route.track(points.filter { it.t in workout.from..end && it.lat in -90.0..90.0 && it.lon in -180.0..180.0 })
            return if (Route.mappable(track)) sample(workout, track) else null
        }

        private fun sample(workout: AppWorkout, track: List<Route.Point>): RaceTrack? {
            val pauses = workout.pauseRanges
            fun elapsed(t: Long) = t - workout.from - pauses.sumOf { (minOf(t, it.last) - maxOf(it.first, workout.from)).coerceAtLeast(0) }
            val samples = mutableListOf(Sample(track.first(), 0.0, elapsed(track.first().t)))
            var total = 0.0
            for (i in 1 until track.size) {
                val a = track[i - 1]
                val b = track[i]
                if (pauses.any { it.first < b.t && it.last > a.t }) continue
                total += Route.meters(a, b)
                if (total - samples.last().meters >= SAMPLE_METERS || (i == track.lastIndex && total > samples.last().meters)) {
                    samples.add(Sample(b, total, elapsed(b.t)))
                }
            }
            return if (total >= MIN_COURSE) RaceTrack(workout, samples) else null
        }
    }
}
