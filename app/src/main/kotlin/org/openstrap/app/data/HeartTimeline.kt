package org.openstrap.app.data

import org.openstrap.app.data.db.WorkoutHeartRate

/** Seconds in [start, end). A synced history minute represents sixty seconds, never sixty live samples. */
internal class HeartTimeline private constructor(
    val start: Long,
    private val sources: ByteArray,
) {
    enum class Source { Live, Synced, Missing, Paused }

    val length = sources.size
    private val counts = IntArray(Source.entries.size).also { totals -> sources.forEach { totals[it.toInt()]++ } }

    fun seconds(source: Source): Int = counts[source.ordinal]

    fun at(offset: Int): Source = Source.entries[sources[offset].toInt()]

    companion object {
        // Refuse corrupt imported timestamps before allocating. Recording normally runs for at most twelve hours.
        private const val MAX_SECONDS = 7 * 24 * 60 * 60

        fun forWorkout(a: WorkoutAnalysis, summary: WorkoutSummaryData?): HeartTimeline? =
            build(a.shownStart, a.end, summary?.history.orEmpty(), a.historyRanges, summary?.pauses.orEmpty(),
                if (a.fromPhone) emptyList() else a.heartRate)

        fun build(
            from: Long, end: Long, live: List<Pair<Long, Int>>, minutes: List<LongRange>,
            pauses: List<LongRange>, strap: List<WorkoutHeartRate> = emptyList(),
        ): HeartTimeline? {
            if (end <= from || end - from !in 1..MAX_SECONDS.toLong()) return null
            val cells = ByteArray((end - from).toInt()) { Source.Missing.ordinal.toByte() }
            fun mark(lo: Long, hi: Long, source: Source) {
                val left = maxOf(lo, from)
                val right = minOf(hi, end)
                if (right > left) cells.fill(source.ordinal.toByte(), (left - from).toInt(), (right - from).toInt())
            }
            // History ranges are inclusive. A pause ends at the first resumed second.
            minutes.forEach { mark(it.first, minOf(it.last, end - 1) + 1, Source.Synced) }
            for (s in strap) if (s.timestamp in from until end && WorkoutRecorder.isValid(s.bpm)) {
                cells[(s.timestamp - from).toInt()] = Source.Synced.ordinal.toByte()
            }
            for ((t, bpm) in live) if (t in from until end && WorkoutRecorder.isValid(bpm)) {
                cells[(t - from).toInt()] = Source.Live.ordinal.toByte()
            }
            pauses.forEach { mark(it.first, it.last, Source.Paused) }
            return HeartTimeline(from, cells)
        }
    }
}
