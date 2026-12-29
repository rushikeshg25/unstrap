package org.openstrap.app.data

import org.openstrap.app.data.db.DayTagRow

internal data class EffortReview(val lowCount: Int, val highCount: Int, val difference: Double?) {
    companion object {
        private const val READY = 65
        private const val MIN_DAYS = 5

        /** At most one vote per morning. Only workout days with a score and an explicit effort rating count. */
        fun read(history: TrainingHistory, nights: List<Morning>, rows: List<DayTagRow>): EffortReview {
            val ratings = history.workouts.filter { it.activeSeconds > 0 && it.startedByYou }
                .groupBy { Days.date(it.shownStart, history.zone) }.mapValues { (_, sessions) ->
                    sessions.mapNotNull { w ->
                        rows.entry(LoadFocus.key(w))?.toIntOrNull()?.takeIf { it in 1..LoadFocus.MAX_RATING }
                    }.takeIf { it.isNotEmpty() }?.average()
                }
            return compare(nights.mapNotNull { night ->
                val score = night.score ?: return@mapNotNull null
                ratings[night.day]?.let { score to it }
            })
        }

        fun compare(pairs: List<Pair<Int, Double>>): EffortReview {
            val (low, high) = pairs.partition { it.first < READY }
            val delta = if (minOf(low.size, high.size) < MIN_DAYS) null
            else low.map { it.second }.average() - high.map { it.second }.average()
            return EffortReview(low.size, high.size, delta)
        }
    }
}
