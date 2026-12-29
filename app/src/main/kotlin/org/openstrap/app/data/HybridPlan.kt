package org.openstrap.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Count backwards from the selected event. An earlier or later start never extends the progression. */
internal data class HybridPlan(val event: LocalDate, val weeks: Int, val peak: Int) {
    enum class Kind { Rest, Easy, Quality, LongRun, Gym, Race }
    data class Day(val kind: Kind, val minutes: Int = 0)

    fun week(date: LocalDate) = weeks - Math.floorDiv(ChronoUnit.DAYS.between(date, event), WEEK.toLong()).toInt()

    fun day(date: LocalDate, runs: Set<DayOfWeek>): Day {
        val left = ChronoUnit.DAYS.between(date, event)
        val number = week(date)
        val rest = Day(Kind.Rest)
        return when {
            left == 0L -> Day(Kind.Race)
            number !in 1..weeks || left < 0 -> rest
            left <= TAPER -> rest
            date.dayOfWeek in runs -> run(date, runs, number)
            date.dayOfWeek in gymDays(runs) -> Day(Kind.Gym)
            else -> rest
        }
    }

    private fun gymDays(runs: Set<DayOfWeek>) = DayOfWeek.entries.filter { it !in runs && it.minus(1) in runs }
        .sortedBy { it.plus(1) in runs }.take(2)

    private fun run(date: LocalDate, runs: Set<DayOfWeek>, number: Int): Day {
        val lighter = number == weeks || number % CUTBACK == 0
        val minutes = (peak * (START + (1 - START) * number / weeks)).roundToInt()
        val longDay = runs.maxBy { it.value }
        return when {
            lighter -> Day(Kind.Easy, EASY)
            date.dayOfWeek == longDay -> Day(Kind.LongRun, minutes)
            date.dayOfWeek == runs.minBy { it.value } -> Day(Kind.Quality, QUALITY)
            else -> Day(Kind.Easy, EASY)
        }
    }

    fun adapt(day: Day, strain: Boolean, readiness: Int?, legs: Boolean): Day {
        val hard = day.kind in setOf(Kind.LongRun, Kind.Quality)
        val tired = readiness != null && readiness < LOW
        return when {
            day.kind == Kind.Rest -> day
            strain || tired -> Day(Kind.Rest)
            hard && legs -> Day(Kind.Easy, EASY)
            else -> day
        }
    }

    fun conflict(yesterday: Day, day: Day) =
        day.kind in setOf(Kind.Quality, Kind.LongRun) && yesterday.kind in setOf(Kind.Gym, Kind.Quality, Kind.LongRun)

    companion object {
        private const val START = 0.55
        private const val WEEK = 7
        private const val TAPER = 2
        private const val EASY = 25
        private const val QUALITY = 30
        private const val LOW = 40
        private const val CUTBACK = 4
        private val programmes = mapOf(
            WeekPlan.Goal.HybridFive to (6 to 40), WeekPlan.Goal.HybridTen to (8 to 65), WeekPlan.Goal.HybridHalf to (12 to 100),
        )
        fun weeks(goal: WeekPlan.Goal) = programmes[goal]?.first
        fun from(plan: WeekPlan): HybridPlan? {
            val spec = programmes[plan.goal] ?: return null
            return plan.event?.let { HybridPlan(it, spec.first, spec.second) }
        }
    }
}
