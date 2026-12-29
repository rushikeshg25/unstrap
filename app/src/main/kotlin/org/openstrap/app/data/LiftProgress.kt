package org.openstrap.app.data

import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.DayTagRow
import java.time.LocalDate
import java.time.ZoneId

internal object LiftProgress {
    const val MAX_RESERVE = 5
    const val HISTORY = 12
    private const val MAX_REPS = 10
    private const val EPLEY = 30f
    private const val WEEK = 7
    private const val PRIOR_WEEKS = 3
    private const val HIGH_VOLUME = 1.5f

    fun key(set: AppWorkoutSet) = "reserve.${set.workoutStart}.${set.index}.${set.start}"

    fun reserve(set: AppWorkoutSet, rows: List<DayTagRow>) = rows.entry(key(set))?.toIntOrNull()?.takeIf { it in 0..MAX_RESERVE }

    /** Epley for logged reps plus reported reserve. Never extrapolate from high-rep or unweighted sets. */
    fun estimate(set: AppWorkoutSet, reserve: Int?): Float? {
        val reps = set.reps ?: 0
        val load = set.weightKg ?: 0f
        val potential = reps + (reserve ?: 0)
        val valid = set.end != null && reps > 0 && load.isFinite() && load > 0
        return when {
            !valid || potential !in 1..MAX_REPS -> null
            potential == 1 -> load
            else -> load * (1f + potential / EPLEY)
        }
    }

    data class Volume(val sets: Int, val average: Float, val elevated: Boolean)

    fun volume(sets: List<AppWorkoutSet>, today: LocalDate, zone: ZoneId): Volume {
        val weeks = IntArray(PRIOR_WEEKS + 1)
        for (set in sets) {
            val age = today.toEpochDay() - Days.date(set.start, zone).toEpochDay()
            if (age in 0 until WEEK * weeks.size && set.end != null) weeks[age.toInt() / WEEK]++
        }
        val average = weeks.drop(1).average().toFloat()
        return Volume(weeks.first(), average, weeks.drop(1).all { it > 0 } && weeks.first() >= average * HIGH_VOLUME)
    }
}
