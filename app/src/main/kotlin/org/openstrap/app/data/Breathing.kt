package org.openstrap.app.data

import org.openstrap.app.data.db.DayTagRow

internal data class Breathing(val start: Long, val seconds: Int) {
    val end get() = start + seconds
    fun inhale(elapsed: Int) = elapsed % CYCLE < INHALE
    fun left(elapsed: Int) = (if (inhale(elapsed)) INHALE else CYCLE) - elapsed % CYCLE
    fun compare(rows: List<Pair<Long, Int>>): Pair<Int, Int>? {
        val before = rows.filter { it.first in start - WINDOW until start }.map { it.second }
        val after = rows.filter { it.first in end until end + WINDOW }.map { it.second }
        val from = StressReview.summarize(before).mean
        val to = StressReview.summarize(after).mean
        return if (from == null || to == null) null else from to to
    }

    companion object {
        const val MINUTE = 60
        const val TICK = 1000L
        private const val WINDOW = 30L * MINUTE
        private const val SECONDS_PER_DAY = 86_400L
        private const val INHALE = 4
        private const val CYCLE = 10
        val durations = listOf(1, 3, 5)

        fun latest(rows: List<DayTagRow>): Breathing? = rows.mapNotNull { row ->
            val text = row.tag.removePrefix("local.breathe.")
            if (text == row.tag) return@mapNotNull null
            // Imported tags must describe a real instant on the recorded local day, in some time zone.
            val day = row.day.toEpochDay()
            val start = text.substringBefore('=').toLongOrNull()?.takeIf {
                Math.floorDiv(it, SECONDS_PER_DAY) in day - 1..day + 1
            }
            val duration = text.substringAfter('=', "").toIntOrNull()
            if (start != null && duration in durations.map { it * MINUTE }) Breathing(start, requireNotNull(duration)) else null
        }.maxByOrNull { it.start }
    }
}
