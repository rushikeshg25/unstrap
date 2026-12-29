package org.openstrap.app.data

import org.openstrap.app.data.db.AppWorkout
import org.openstrap.app.data.db.AppWorkoutHeartRate
import org.openstrap.app.data.settings.UserProfile

/** Scoped to one recording with a fixed profile. Reuse closed minutes only while all non-live inputs match. */
internal class LiveCalories(
    private val resting: Float, private val maximum: Float, private val profile: UserProfile,
    private val age: Int?, private val vo2: Float?,
) {
    private var prior: AppWorkout? = null
    private var priorHistory = emptyList<AppWorkoutHeartRate>()
    private var priorSteps = emptyMap<Long, Int>()
    private var count = 0
    private var ordered = true
    private var time = Long.MIN_VALUE
    private var minutes = emptyList<EnergyExpenditure.WorkoutMinute>()

    /** Live samples are append-only. A new active minute can change its predecessor via motionEe. */
    fun tick(
        w: AppWorkout, live: List<Pair<Long, Int>>, history: List<AppWorkoutHeartRate>, totals: List<Pair<Long, Int>>,
        synced: Map<Long, Int>, now: Long, previous: WorkoutRecorder.Kcal?,
    ): WorkoutRecorder.Kcal? {
        if (EnergyExpenditure.bmrPerMinute(profile, age) == null) return previous
        val steps = WorkoutRecorder.minuteSteps(totals) + synced
        val sameInputs = w == prior && history == priorHistory && steps == priorSteps
        val forward = now >= time && live.size >= count && (count until live.size).all { live[it].first >= time }
        ordered = ordered && (maxOf(1, count) until live.size).all { live[it - 1].first <= live[it].first }
        val saved = if (sameInputs && forward && ordered) (minutes.size - REFRESH).coerceAtLeast(0) else 0
        // Include a neighbour for the first recalculated minute, then discard that overlap.
        val overlap = if (saved > 0) 1 else 0
        val start = if (saved > 0) minutes[saved - overlap].t else w.from
        val window = if (saved > 0) w.copy(shownStart = start) else w
        val hr = history.filter { it.fromHistory && it.timestamp + MINUTE > start } + liveWindow(w, live, start)
        val fresh = WorkoutRecorder.kcalMinutes(window, hr, steps, resting, maximum, profile, age, vo2, now)
        if (fresh != null) {
            minutes = minutes.take(saved) + fresh.drop(overlap)
            prior = w
            priorHistory = history
            priorSteps = steps
            count = live.size
            time = now
        }
        return fresh?.let { WorkoutRecorder.liveKcal(minutes, now, previous, Recovery.activeRanges(w, now)) } ?: previous
    }

    private fun liveWindow(w: AppWorkout, live: List<Pair<Long, Int>>, from: Long): List<AppWorkoutHeartRate> {
        // Only new minutes and their neighbour. Fall back to scanning on a device clock reversal.
        var i = live.size
        if (ordered) {
            while (i > 0 && live[i - 1].first >= from) i--
        } else i = 0
        return live.subList(i, live.size).map { AppWorkoutHeartRate(w.start, it.first, it.second) }
    }

    private companion object {
        const val REFRESH = 2
        const val MINUTE = 60L
    }
}
