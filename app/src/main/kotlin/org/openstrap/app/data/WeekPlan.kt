package org.openstrap.app.data

import java.time.DayOfWeek
import java.time.LocalDate

data class WeekPlan(
    val goal: Goal = Goal.Maintain,
    val days: Set<DayOfWeek> = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY),
    val event: LocalDate? = null,
    val routine: String? = null,
) {
    enum class Goal { Maintain, Cardio, Strength, Five, Ten, Sleep, HybridFive, HybridTen, HybridHalf }
    enum class Session { Rest, Easy, Run, Lift, Walk, Event }

    fun session(day: LocalDate, today: LocalDate, light: Boolean, rest: Boolean): Session {
        val race = event.takeIf { goal == Goal.Five || goal == Goal.Ten }
        return when {
            today == day && rest -> Session.Rest
            day == race -> Session.Event
            day.dayOfWeek !in days -> Session.Rest
            today == day && light -> Session.Easy
            race != null && kotlin.math.abs(day.toEpochDay() - race.toEpochDay()) <= 2 -> Session.Easy
            goal == Goal.Sleep -> Session.Walk
            goal == Goal.Strength -> Session.Lift
            goal == Goal.Maintain -> Session.Easy
            else -> Session.Run
        }
    }

    fun toggle(day: DayOfWeek) = copy(days = if (day in days) days - day else days + day)

    fun encode() = listOf(goal.name, days.joinToString(",") { it.name }, event ?: "", routine.orEmpty()).joinToString("|")

    companion object {
        private const val PARTS = 4
        // Match the supported years of the calendar picker when restoring a plan.
        private val eventYears = 1900..2100
        private const val ROUTINE = 3
        fun parse(text: String?): WeekPlan {
            val fields = text.orEmpty().split('|', limit = PARTS)
            val goal = Goal.entries.find { it.name == fields.first() }
            if (fields.size != PARTS || goal == null) return WeekPlan()
            val days = DayOfWeek.entries.filter { it.name in fields[1].split(',') }.toSet()
            val race = runCatching { LocalDate.parse(fields[2]) }.getOrNull()?.takeIf { it.year in eventYears }
            return WeekPlan(goal, days, race, fields[ROUTINE].takeIf { it.isNotEmpty() })
        }
    }
}
