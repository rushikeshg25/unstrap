package org.openstrap.app.data

import androidx.room.withTransaction
import org.openstrap.app.data.db.OpenStrapDatabase
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.db.SleepSession
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MIN_PAIRS = 5
private const val WEEKDAY_NIGHTS = 3
private const val HALF_DAY = 720
private const val MINUTES_PER_DAY = 1440
internal const val JOURNAL_DAYS = 90L
private const val EASY_MINUTES = 20

suspend fun OpenStrapDatabase.answerHabit(day: LocalDate, habit: Habit, answer: Boolean?) = withTransaction {
    val dao = healthDao()
    dao.deleteDayTag(day, habit.tag(true))
    dao.deleteDayTag(day, habit.tag(false))
    if (answer != null) dao.insertDayTags(listOf(DayTagRow(day, habit.tag(answer))))
}

/** Stable keys in the existing, backed-up day_tag table. Absence means unanswered. */
enum class Habit {
    Caffeine, LateMeal, Alcohol, EveningWorkout, Sunlight, Screens;

    fun tag(yes: Boolean): String = "habit.$name.$yes"

    fun answer(tags: Set<String>): Boolean? = when {
        tag(true) in tags && tag(false) !in tags -> true
        tag(false) in tags && tag(true) !in tags -> false
        else -> null
    }
}

data class HabitComparison(val yes: Int, val no: Int, val minutes: Int)
data class WeekReport(val sessions: Int, val seconds: Long, val nights: Int, val sleep: Int?, val feeling: Double?)
data class BodyClock(val weekday: LocalTime, val weekend: LocalTime, val drift: Int)

/** A day in the journal precedes the sleep ending the following morning. */
data class TrainingHistory(
    val today: LocalDate,
    val nights: Map<LocalDate, SleepSession>,
    val feelings: Map<LocalDate, Int>,
    val workouts: List<WorkoutAnalysis>,
    val zone: ZoneId,
) {
    private val sessions = workouts.filter { it.startedByYou && it.activeSeconds > 0 }.groupBy { Days.date(it.shownStart, zone) }
    private val asleep = nights.mapValues { (SleepHistory.asleepSeconds(it.value) / 60).toInt() }.filterValues { it > 0 }

    /** Keep training and rest days separate. Weight each contrast by its smaller sample. */
    fun compare(habit: Habit, rows: List<DayTagRow>): HabitComparison? {
        val answers = rows.groupBy({ it.day }, { it.tag }).mapNotNull { (date, tags) ->
            val answer = habit.answer(tags.toSet()) ?: return@mapNotNull null
            val minutes = asleep[date.plusDays(1)] ?: return@mapNotNull null
            Triple(date in sessions, answer, minutes)
        }
        val groups = answers.groupBy { it.first }.values.map { group -> group.partition { it.second } }
            .filter { (yes, no) -> yes.isNotEmpty() && no.isNotEmpty() }
        val yes = groups.sumOf { it.first.size }
        val no = groups.sumOf { it.second.size }
        if (minOf(yes, no) < MIN_PAIRS) return null
        val difference = groups.sumOf { (a, b) ->
            (a.map { it.third }.average() - b.map { it.third }.average()) * minOf(a.size, b.size)
        }
        val pairs = groups.sumOf { minOf(it.first.size, it.second.size) }
        return if (pairs < MIN_PAIRS) null else HabitComparison(yes, no, (difference / pairs).roundToInt())
    }

    fun week(ending: LocalDate): WeekReport {
        val dates = (0L..6L).map { ending.minusDays(it) }
        val active = dates.flatMap { sessions[it].orEmpty() }
        val sleep = dates.mapNotNull { asleep[it] }
        val rating = dates.mapNotNull { feelings[it] }
        return WeekReport(
            active.size, active.sumOf { it.activeSeconds }, sleep.size,
            sleep.takeIf { it.isNotEmpty() }?.average()?.roundToInt(), rating.takeIf { it.isNotEmpty() }?.average(),
        )
    }

    /** Clock times wrap at midnight. Unwrap around the first midpoint before taking the median. */
    fun bodyClock(): BodyClock? {
        val recent = nights.filterKeys { it in today.minusDays(27)..today }.filterValues { it.end > it.start }
        val (weekend, weekday) = recent.entries.partition { it.key.dayOfWeek >= java.time.DayOfWeek.SATURDAY }
        if (weekend.size < 2 || weekday.size < WEEKDAY_NIGHTS) return null
        fun middle(entries: List<Map.Entry<LocalDate, SleepSession>>): Int {
            val times = entries.map { (_, s) ->
                Instant.ofEpochSecond(s.start + (s.end - s.start) / 2).atZone(zone).toLocalTime().toSecondOfDay() / 60
            }
            val ordered = times.map { times.first() + clockDelta(it, times.first()) }.sorted()
            return (ordered[ordered.lastIndex / 2] + ordered[ordered.size / 2]) / 2
        }
        val work = middle(weekday)
        val off = middle(weekend)
        return BodyClock(
            LocalTime.MIDNIGHT.plusMinutes(work.toLong()), LocalTime.MIDNIGHT.plusMinutes(off.toLong()), abs(clockDelta(work, off)),
        )
    }

    private fun clockDelta(a: Int, b: Int) = Math.floorMod(a - b + HALF_DAY, MINUTES_PER_DAY) - HALF_DAY
}

/** Planning heuristics. No new recovery score and no change to the user's saved workout defaults. */
object DailyCoach {
    enum class Reason { Learning, Rest, Load, Easy, Usual }
    data class Suggestion(val reason: Reason, val sport: Int, val minutes: Int, val zone: Int) {
        fun plan() = WorkoutPlan(sportType = sport, target = WorkoutTarget.Time(java.time.Duration.ofMinutes(minutes.toLong()).seconds))
    }

    fun suggest(score: Int?, alert: Boolean, busy: Boolean, available: Int, recentSports: List<Int>): Suggestion {
        val reason = when {
            alert || (score != null && score < 35) -> Reason.Rest
            score == null -> Reason.Learning
            busy -> Reason.Load
            score < 65 -> Reason.Easy
            else -> Reason.Usual
        }
        val usual = recentSports.filter { it in listOf(SportTypes.OUTDOOR_RUN, SportTypes.INDOOR_CYCLING, SportTypes.WALK) }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: SportTypes.WALK
        val minutes = available.coerceIn(5, 60)
        return when (reason) {
            Reason.Usual -> Suggestion(reason, usual, minutes, 2)
            Reason.Rest -> Suggestion(reason, SportTypes.WALK, 0, 1)
            else -> Suggestion(reason, SportTypes.WALK, minOf(EASY_MINUTES, minutes), 1)
        }
    }

    fun bedtime(wake: LocalTime, need: Int, debt: Int, busy: Boolean): LocalTime {
        val extra = (debt.coerceAtLeast(0) / 3).coerceAtMost(45) + if (busy) 15 else 0
        return wake.minusMinutes(need.toLong() + extra)
    }
}
