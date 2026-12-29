package org.openstrap.app.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.HealthDao
import org.openstrap.app.data.db.HeartRateSample
import org.openstrap.app.data.db.HrvSample
import org.openstrap.app.data.db.SleepSession
import org.openstrap.app.data.db.SleepStage

/** All dates use the same waking-day rule as the main sleep screen. */
internal data class SleepReport(
    val nights: Map<LocalDate, SleepSession>, val edits: Set<Long>, val naps: Map<LocalDate, Long>,
    val training: Map<LocalDate, List<WorkoutAnalysis>>, val strength: List<AppWorkoutSet>, val zone: ZoneId,
) {
    data class Window(val n: Int, val average: Long, val naps: Long)
    data class Pairing(val shorter: Double, val usual: Double, val a: Int, val b: Int, val name: String? = null)

    fun window(month: YearMonth, year: Boolean): Window? {
        fun include(day: LocalDate) = if (year) day.year == month.year else YearMonth.from(day) == month
        val seconds = nights.filterKeys { include(it) }.values.mapNotNull(::asleep)
        return if (seconds.isEmpty()) null
        else Window(seconds.size, seconds.average().toLong(), naps.filterKeys { include(it) }.values.sum())
    }

    private val valid = nights.filterValues { it.start !in edits }.mapNotNull { (day, night) ->
        asleep(night)?.let { day to it }
    }.toMap()

    /** Assess only groups with enough observations. The split is the median duration on recorded nights. */
    private fun split(rows: Map<LocalDate, Double>): Pairing? {
        val times = valid.values.sorted()
        val middle = times.getOrNull(times.size / 2) ?: return null
        val (a, b) = rows.entries.filter { it.key in valid }.partition { valid.getValue(it.key) < middle }
        return if (minOf(a.size, b.size) < REQUIRED) null
        else Pairing(a.map { it.value }.average(), b.map { it.value }.average(), a.size, b.size)
    }

    fun runComparison(): Pairing? {
        val samples = training.mapNotNull { (day, list) ->
            val runs = list.filter { it.workout.sportType == SportTypes.OUTDOOR_RUN && !it.distanceFromSteps }
            val paces = runs.mapNotNull { w ->
                w.distanceMeters?.takeIf { it in DISTANCES }?.let { w.activeSeconds * KM / it }
            }
            if (paces.isEmpty()) null else day to paces.average()
        }.toMap()
        return split(samples)
    }

    fun liftComparison(): Pairing? {
        val lifts = strength.filter { !it.exercise.isNullOrBlank() }.groupBy { it.exercise?.trim()?.lowercase() }
        return lifts.values.sortedByDescending { it.size }.firstNotNullOfOrNull { group ->
            val best = group.groupBy { Days.date(it.start, zone) }.mapNotNull { (day, sets) ->
                sets.mapNotNull { LiftProgress.estimate(it, null) }.maxOrNull()?.let { day to it.toDouble() }
            }.toMap()
            split(best)?.copy(name = group.first().exercise)
        }
    }

    fun following(sports: Set<Int>): Pair<Int, Long>? {
        val examples = valid.filter { (day, _) ->
            val prior = training[day.minusDays(1)].orEmpty()
            val beforeBed = prior.filter { it.end <= nights.getValue(day).start }
            if (sports.isEmpty()) prior.isEmpty() else beforeBed.any { it.workout.sportType in sports }
        }.values
        return if (examples.size >= REQUIRED) examples.size to examples.average().toLong() else null
    }

    fun shortNight(current: SleepSession): Boolean? {
        val history = valid.filterKeys { it < Days.date(current.end, zone) }.values
        val duration = asleep(current)
        return if (current.start in edits || duration == null || history.size < BASELINE) null
        else duration + SHORTFALL < history.average()
    }

    companion object {
        private const val REQUIRED = 5
        private const val BASELINE = 14
        private const val SHORTFALL = 3600L
        private const val KM = 1000.0
        private val DISTANCES = 4500f..5500f

        fun asleep(night: SleepSession): Long? {
            val complete = night.deepMinutes != null && night.lightMinutes != null && night.remMinutes != null
            val seconds = if (complete) SleepHistory.asleepSeconds(night) else night.awakeMinutes?.let {
                night.end - night.start - it * SECONDS
            }
            return seconds?.takeIf { it in 1..(night.end - night.start) }
        }

        suspend fun load(dao: HealthDao, history: TrainingHistory, year: Int): SleepReport {
            val january = LocalDate.of(year, 1, 1)
            val from = Days.start(january, history.zone)
            val to = Days.start(january.plusYears(1), history.zone)
            val results = SleepSource(dao).resolvedOnce(from, to - 1)
            val sessions = results.mapNotNull { it.shown }.filter { it.end in from until to }
            val naps = sessions.filter { it.nap }.groupBy { Days.date(it.end, history.zone) }
                .mapValues { (_, rows) -> rows.mapNotNull(::asleep).sum() }
            val workouts = history.workouts.filter { it.startedByYou && it.activeSeconds > 0 }.groupBy {
                Days.date(it.shownStart, history.zone)
            }
            return SleepReport(SleepHistory.mainSleeps(sessions, history.zone), results.filter { it.moved }.map { it.start }.toSet(),
                naps, workouts, dao.trainingSets(from, to), history.zone)
        }
    }
}

private const val SECONDS = 60L

internal data class NightDetail(
    val efficient: Int?, val longest: Long?, val interruptions: Int?, val coverage: Int, val pulse: List<Int?>, val hrv: List<Int?>,
) {
    companion object {
        private const val PERCENT = 100
        private const val MIN_READINGS = 3
        private const val MAX_HRV = 300
        const val RELIABLE = 75
        suspend fun load(dao: HealthDao, night: SleepSession) = calculate(
            night, SleepSource(dao).stagesOnce(night), dao.heartRateOnce(night.start, night.end), dao.hrvOnce(night.start, night.end),
        )

        fun calculate(s: SleepSession, stages: List<SleepStage>, hr: List<HeartRateSample>, variability: List<HrvSample>): NightDetail {
            val duration = s.end - s.start
            require(duration > 0)
            val mid = s.start + duration / 2
            val good = hr.filter { it.timestamp in s.start until s.end && HeartRate.isValid(it.bpm) }
            val hrv = variability.filter { it.timestamp in s.start until s.end && it.milliseconds in 1..MAX_HRV }
            val minutes = good.map { (it.timestamp - s.start) / SECONDS }.distinct().size
            val coverage = (minutes * PERCENT / ((duration + SECONDS - 1) / SECONDS)).toInt()
            val efficient = SleepReport.asleep(s)?.let { (it * PERCENT / duration).toInt() }
            val (longest, breaks) = uninterrupted(stages, s)
            val pulse = halves(good.map { it.timestamp to it.bpm }, mid)
            val trend = halves(hrv.map { it.timestamp to it.milliseconds }, mid)
            return NightDetail(efficient, longest, breaks ?: s.wakeCount, coverage, pulse, trend)
        }

        private fun halves(values: List<Pair<Long, Int>>, mid: Long) = listOf(true, false).map { firstHalf ->
            values.filter { (it.first < mid) == firstHalf }.takeIf { it.size >= MIN_READINGS }?.map { it.second }?.average()?.roundToInt()
        }

        private fun uninterrupted(rows: List<SleepStage>, s: SleepSession): Pair<Long?, Int?> {
            val line = rows.sortedBy { it.start }
            if (line.firstOrNull()?.start != s.start || line.lastOrNull()?.end != s.end) return null to null
            var cursor = s.start
            var longest = 0L
            var current = 0L
            var count = 0
            var paused = false
            var good = true
            for (stage in line) {
                if (stage.start != cursor || stage.end <= cursor || stage.stage !in SleepStage.AWAKE..SleepStage.REM) good = false
                if (stage.stage == SleepStage.AWAKE) {
                    paused = paused || current > 0
                    current = 0
                } else {
                    if (paused) count++
                    paused = false
                    current += stage.end - cursor
                }
                longest = maxOf(longest, current)
                cursor = stage.end
            }
            return if (good) longest to count else null to null
        }
    }
}
