package org.openstrap.app.data

import org.openstrap.app.data.db.DayTagRow
import java.time.LocalDate
import kotlin.math.sqrt

internal data class LoadFocus(
    val low: Long, val high: Long, val peak: Long, val strength: Long,
    val days: Int, val effort: Int, val rated: Int, val monotony: Double?,
) {
    companion object {
        private const val WEEK = 7
        private const val SECONDS = 60
        const val MAX_RATING = 10
        fun key(session: WorkoutAnalysis) = "effort.${session.fromPhone}.${session.workout.start}"

        fun week(history: TrainingHistory, end: LocalDate, tags: List<DayTagRow>): LoadFocus {
            val sessions = history.workouts.filter {
                it.startedByYou && it.activeSeconds > 0 && Days.date(it.shownStart, history.zone) in end.minusDays(6)..end
            }
            val (gym, cardio) = sessions.partition { it.workout.sportType in SportTypes.STRENGTH }
            val rated = sessions.mapNotNull { w ->
                tags.entry(key(w))?.toIntOrNull()?.takeIf { it in 1..MAX_RATING }?.let { w.activeSeconds * it }
            }
            val daily = sessions.groupBy { Days.date(it.shownStart, history.zone) }.mapValues { it.value.sumOf { w -> w.activeSeconds } }
            return LoadFocus(
                cardio.sumOf { it.zoneSeconds.take(2).sum().toLong() },
                cardio.sumOf { it.zoneSeconds.drop(2).take(2).sum().toLong() },
                cardio.sumOf { it.zoneSeconds.lastOrNull()?.toLong() ?: 0 },
                gym.sumOf { it.activeSeconds }, daily.size, (rated.sum() / SECONDS).toInt(), rated.size,
                monotony(List(WEEK) { daily[end.minusDays(it.toLong())] ?: 0L }),
            )
        }

        fun monotony(seconds: List<Long>): Double? {
            val mean = seconds.average()
            val deviation = sqrt(seconds.map { (it - mean) * (it - mean) }.average())
            return if (deviation > 0) mean / deviation else null
        }
    }
}
