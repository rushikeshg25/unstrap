package org.openstrap.app.export

import org.openstrap.app.data.Route
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.WorkoutRecorder
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.export.FitFile.Type.Byte
import org.openstrap.app.export.FitFile.Type.Enum
import org.openstrap.app.export.FitFile.Type.LongWord
import org.openstrap.app.export.FitFile.Type.Short
import org.openstrap.app.export.FitFile.Type.Signed
import kotlin.math.roundToLong

/** FIT Activity profile field and enum numbers. No user profile, device identifiers or synthetic heart readings. */
@Suppress("MagicNumber") // Field numbers and scale factors are fixed by the FIT profile.
internal object FitWriter {
    data class Options(val route: Boolean = false, val heart: Boolean = false, val sets: Boolean = false, val hideEnds: Boolean = false)

    private const val FIT_EPOCH = 631065600L
    private const val SEMICIRCLES = 2147483648.0 / 180.0

    fun write(summary: WorkoutSummaryData, options: Options, lifts: List<String> = emptyList()): ByteArray {
        val a = summary.analysis
        val start = a.shownStart
        val end = a.end
        require(start >= FIT_EPOCH && end > start)
        val (sport, sub) = sport(a.workout.sportType)
        val pauses = summary.pauses.mapNotNull {
            val lo = maxOf(start, it.first)
            val hi = minOf(end, it.last)
            if (lo < hi) lo until hi else null
        }.sortedBy { it.first }
        require(pauses.zipWithNext().all { (x, y) -> x.last < y.first })
        fun active(from: Long, to: Long) = (to - from - pauses.sumOf {
            (minOf(to, it.last + 1) - maxOf(from, it.first)).coerceAtLeast(0)
        }) * 1000
        val timer = active(start, end)
        require(timer > 0)
        val file = FitFile()
        file.Message(0, 0, 0 to Enum, 1 to Short, 2 to Short, 4 to LongWord)
            .write(4, 255, 0, start - FIT_EPOCH) // activity, development
        file.samples(summary, options, pauses)
        if (options.sets && a.workout.sportType in SportTypes.STRENGTH) file.sets(summary, pauses, lifts)

        val laps = file.Message(4, 19, 253 to LongWord, 254 to Short, 2 to LongWord, 7 to LongWord, 8 to LongWord,
            0 to Enum, 1 to Enum, 25 to Enum, 39 to Enum)
        val cuts = (summary.laps.map { it.end } + summary.rounds.flatMap { listOfNotNull(it.workStart, it.workEnd, it.restEnd) })
            .filter { it > start && it < end }.distinct().sorted()
        val boundaries = listOf(start) + cuts + end
        boundaries.zipWithNext().forEachIndexed { index, (from, to) ->
            laps.write(to - FIT_EPOCH, index, from - FIT_EPOCH, (to - from) * 1000, active(from, to), 9, 1, sport, sub)
        }
        val distance = summary.distanceMeters?.takeIf { it.isFinite() && it > 0 }?.let { (it * 100.0).roundToLong() }
        val kcal = a.workout.calories?.takeIf { it in 1..65534 }
        file.Message(5, 18, 253 to LongWord, 254 to Short, 2 to LongWord, 7 to LongWord, 8 to LongWord, 9 to LongWord,
            11 to Short, 0 to Enum, 1 to Enum, 5 to Enum, 6 to Enum, 25 to Short, 26 to Short)
            .write(end - FIT_EPOCH, 0, start - FIT_EPOCH, (end - start) * 1000, timer, distance, kcal, 8, 1, sport, sub, 0, cuts.size + 1)
        file.Message(6, 34, 253 to LongWord, 0 to LongWord, 1 to Short, 2 to Enum, 3 to Enum, 4 to Enum)
            .write(end - FIT_EPOCH, timer, 1, 0, 26, 1)
        return file.bytes()
    }

    /** Apply after smoothing. A loop may pass either endpoint more than once. */
    internal fun crop(points: List<Route.Point>): List<Route.Point> = points.filter {
        Route.meters(it, points.first()) > 200 && Route.meters(it, points.last()) > 200
    }

    private fun routePoints(s: WorkoutSummaryData, options: Options): Map<Long, Route.Point> {
        if (!options.route || !s.keptRoute || !s.usedGps) return emptyMap()
        val range = s.analysis.shownStart..s.analysis.end
        val track = Route.track(s.route.filter { it.t in range && it.lat in -90.0..90.0 && it.lon in -180.0..180.0 })
        return (if (options.hideEnds) crop(track) else track).associateBy { it.t }
    }

    private fun FitFile.samples(s: WorkoutSummaryData, options: Options, pauses: List<LongRange>) {
        val start = s.analysis.shownStart
        val end = s.analysis.end
        val events = Message(1, 21, 253 to LongWord, 0 to Enum, 1 to Enum)
        val record = Message(2, 20, 253 to LongWord, 0 to Signed, 1 to Signed, 2 to Short, 3 to Byte)
        val points = routePoints(s, options)
        val hr = if (options.heart) s.history.filter {
            it.first in start until end && WorkoutRecorder.isValid(it.second)
        }.toMap() else emptyMap()
        // A trim can begin or end inside a pause. Only emit paired timer events for real active spans.
        val changes = mutableMapOf<Long, Int>()
        var resume = start
        for (pause in pauses) {
            if (resume < pause.first) {
                changes[resume] = 0
                changes[pause.first] = 4
            }
            resume = pause.last + 1
        }
        if (resume < end) {
            changes[resume] = 0
            changes[end] = 4
        }
        for (time in (changes.keys + points.keys + hr.keys).sorted()) {
            val stamp = time - FIT_EPOCH
            if (changes[time] == 0) events.write(stamp, 0, 0)
            if ((time < end || resume < end) && pauses.none { time in it }) {
                val p = points[time]
                val alt = p?.altitude?.takeIf { it in -500.0..12606.8 }?.let { ((it + 500) * 5).roundToLong() }
                val lon = p?.lon?.let { (it * SEMICIRCLES).roundToLong().coerceAtMost(Int.MAX_VALUE - 1L) }
                record.write(stamp, p?.lat?.let { (it * SEMICIRCLES).roundToLong() }, lon, alt, hr[time])
            }
            if (changes[time] == 4) events.write(stamp, 0, 4)
        }
    }

    private fun FitFile.sets(s: WorkoutSummaryData, pauses: List<LongRange>, lifts: List<String>) {
        val sets = Message(3, 225, 254 to LongWord, 6 to LongWord, 0 to LongWord, 5 to Enum, 3 to Short, 4 to Short, 7 to Short)
        // Strength.COMMON_LIFTS order. Unknown/custom names have no category and never leave the device.
        val categories = listOf(0, 28, 8, 24, 23, 21, 21, 8, 10, 28, 17, 7, 30, 22, 30, 19)
        for (set in s.sets.filter { it.start >= s.analysis.shownStart }.sortedBy { it.start }) {
            val end = set.end
            val complete = end != null && end > set.start && end <= s.analysis.end
            if (!complete || pauses.any { it.first < end && it.last >= set.start }) continue
            val category = categories.getOrNull(lifts.indexOfFirst { it.equals(set.exercise, ignoreCase = true) })
            val weight = set.weightKg?.takeIf { it in 0f..500f }?.let { (it * 16.0).roundToLong() }
            sets.write(end - FIT_EPOCH, set.start - FIT_EPOCH, (end - set.start) * 1000, 1,
                set.reps?.takeIf { it in 1..65534 }, weight, category)
        }
    }

    private fun sport(id: Int) = when (id) {
        SportTypes.TREADMILL -> 1 to 1
        SportTypes.TRAIL_RUN -> 1 to 3
        SportTypes.OUTDOOR_RUN -> 1 to 0
        SportTypes.INDOOR_CYCLING, SportTypes.SPINNING -> 2 to 6
        SportTypes.OUTDOOR_CYCLING -> 2 to 0
        in SportTypes.STRENGTH -> 10 to 20
        in SportTypes.HIKES -> 17 to 0
        in SportTypes.WALKS -> 11 to 0
        else -> 0 to 0
    }
}
