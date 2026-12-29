package org.openstrap.app.device

import kotlin.math.roundToInt
import org.openstrap.app.data.Route
import org.openstrap.app.data.WorkoutRecorder
import org.openstrap.app.data.db.AppWorkout

/**
 * A phone workout's distance over the range it shows, pauses left out: GPS once its fixes settle, else the strap's
 * steps times a stride. An early End, a trim and its undo all work it out again, so what lies outside the range (a car
 * drive after a walk, say) never counts.
 */
internal object WorkoutDistance {

    /**
     * What a workout's distance is worked out from. [route] and [stepTotals] (the strap's running totals, oldest
     * first) begin at [routeSince] and [stepsSince]: the start, or where a restart picked the workout up. [before] is
     * the workout as stored at that restart, whose distance covers the time memory doesn't.
     */
    data class Track(
        val route: List<Route.Point>,
        val stepTotals: List<Pair<Long, Int>>,
        val heightCm: Int?,
        val routeSince: Long,
        val stepsSince: Long,
        val before: AppWorkout? = null,
        val calibration: org.openstrap.app.data.RunCalibration? = null,
    )

    /**
     * Metres over [w]'s shown range (to [now] while it records), and whether any came from steps. Null when nothing
     * says, so the stored figure stands.
     */
    fun shown(w: AppWorkout, now: Long, track: Track, preview: List<Route.Point>? = null): Pair<Float, Boolean>? {
        val from = w.from
        val to = w.end ?: now
        // Smoothing retains the first settled timestamp. Reuse this snapshot for the distance and the step prefix.
        val course = preview ?: Route.track(track.route)
        val gps = course.isNotEmpty()
        val since = if (gps) track.routeSince else track.stepsSince
        val lo = maxOf(from, since)
        val memory = when {
            lo >= to -> null
            gps -> withSteps(w, track, course, lo, to)
            else -> steps(w, track, lo, to)?.let { it to true }
        }
        // Before a restart only the stored total is left, so the part of it the range keeps is its share of the time.
        val earlier = track.before?.takeIf { from < since }?.let { b ->
            b.distanceMeters?.let { m -> scaled(m, active(b, b.from, since), active(w, from, minOf(to, since))) to b.distanceFromSteps }
        }
        if (memory == null && earlier == null) return null
        return (memory?.first ?: 0f) + (earlier?.first ?: 0f) to (memory?.second == true || earlier?.second == true)
    }

    /**
     * The route's metres from [lo] to [to], with the steps walked before its first fix in front of them, since GPS
     * takes a while to settle and those metres are real. Counted as from steps only when they are most of the
     * distance, so a run GPS followed nearly all the way stays a GPS run.
     */
    private fun withSteps(w: AppWorkout, track: Track, course: List<Route.Point>, lo: Long, to: Long): Pair<Float, Boolean> {
        val metres = route(course, lo, to, w.pauseRanges)
        val fix = course.first().t
        val start = maxOf(lo, track.stepsSince)
        val before = if (fix > start) steps(w, track, start, minOf(fix, to)) ?: 0f else 0f
        return metres + before to (before > metres)
    }

    /** [w] with its distance over the range it shows ([shown]), or as it was when nothing says. */
    fun withShown(w: AppWorkout, now: Long, track: Track): AppWorkout =
        shown(w, now, track)?.let { (m, steps) -> w.copy(distanceMeters = m, distanceFromSteps = steps) } ?: w

    /**
     * [new]'s distance when nothing it was worked out from is left (a route that wasn't kept, after the app restarted):
     * [old]'s, by the share of moving time the new range keeps. Undo gives the old figure back.
     */
    fun scaledTo(old: AppWorkout, new: AppWorkout): Float? = old.distanceMeters?.let { m ->
        scaled(m, active(old, old.from, old.end ?: return@let m), active(new, new.from, new.end ?: return@let m))
    }

    /** Along the whole route's track, so a range cut from the middle settles no differently. */
    private fun route(points: List<Route.Point>, from: Long, to: Long, pauses: List<LongRange>): Float =
        Route.distanceOnTrack(points, pauses + listOf(Long.MIN_VALUE..from, to..Long.MAX_VALUE)).toFloat()

    /**
     * The strap's steps over [from] to [to] times a stride for their cadence and the wearer's height. Null without
     * either, and for sports not done on foot ([org.openstrap.app.data.SportTypes.ON_FOOT]).
     */
    private fun steps(w: AppWorkout, track: Track, from: Long, to: Long): Float? {
        val height = track.heightCm
        if (w.sportType !in org.openstrap.app.data.SportTypes.ON_FOOT) return null
        val pauses = w.pauseRanges + listOfNotNull(w.pausedAt?.let { it..to })
        val taken = taken(track.stepTotals, from, to, pauses)
        val minutes = (active(w, from, to) / SECONDS_PER_MINUTE).coerceAtLeast(1f)
        val cadence = (taken / minutes).toInt()
        val personal = if (w.sportType in org.openstrap.app.data.SportTypes.RUNS) track.calibration?.metresAt(cadence) else null
        val length = personal ?: height?.let { org.openstrap.app.data.Activity.stepLength(cadence, it) }
        return if (taken > 0 && length != null) taken * length else null
    }

    /**
     * A rise covers the interval between two totals. As in WorkoutRecorder.minuteSteps, spread it evenly
     * when the samples straddle a boundary. Count only the active share and round once across the workout.
     */
    fun taken(totals: List<Pair<Long, Int>>, from: Long, to: Long, pauses: List<LongRange> = emptyList()): Int {
        var steps = 0.0
        for (i in 1 until totals.size) {
            val (start, before) = totals[i - 1]
            val (end, after) = totals[i]
            val lo = maxOf(start, from)
            val hi = minOf(end, to)
            if (hi <= lo || after <= before) continue
            val paused = pauses.sumOf { (minOf(it.last, hi) - maxOf(it.first, lo)).coerceAtLeast(0) }
            steps += (after - before) * (hi - lo - paused).coerceAtLeast(0).toDouble() / (end - start)
        }
        return steps.roundToInt()
    }

    /** [w]'s moving seconds from [from] to [to]. */
    private fun active(w: AppWorkout, from: Long, to: Long): Long =
        WorkoutRecorder.activeSeconds(w.copy(shownStart = from, end = to), to)

    private fun scaled(meters: Float, oldSeconds: Long, newSeconds: Long): Float =
        if (oldSeconds <= 0) meters else meters * newSeconds / oldSeconds

    private const val SECONDS_PER_MINUTE = 60f
}
