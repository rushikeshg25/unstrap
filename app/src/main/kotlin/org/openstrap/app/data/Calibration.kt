package org.openstrap.app.data

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

data class Morning(val day: LocalDate, val score: Int?, val strap: Int?, val hrv: Float?)

internal data class Calibration(val pairs: Int, val difference: Int?, val checkIns: Int, val change: Int?) {
    companion object {
        private const val FORTNIGHT = 14L
        private const val MIN_PAIRS = 5

        fun compare(history: TrainingHistory, nights: List<Morning>): Calibration {
            val cutoff = history.today.minusDays(FORTNIGHT)
            val pairs = nights.mapNotNull { row ->
                val score = row.score ?: return@mapNotNull null
                row.strap?.let { abs(score - it) }
            }
            val scores = nights.filter { it.score != null && it.day > cutoff.minusDays(FORTNIGHT) }
            val (recent, before) = scores.partition { it.day > cutoff }
            val trend = if (minOf(recent.size, before.size) >= MIN_PAIRS) {
                (recent.mapNotNull { it.score }.average() - before.mapNotNull { it.score }.average()).roundToInt()
            } else null
            return Calibration(
                pairs.size, pairs.takeIf { it.size >= MIN_PAIRS }?.average()?.roundToInt(),
                nights.count { it.day in history.feelings && it.score != null && it.strap != null }, trend,
            )
        }
    }
}
