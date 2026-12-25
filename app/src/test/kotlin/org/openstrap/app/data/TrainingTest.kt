package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstrap.app.data.db.AppWorkout
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.db.SleepSession
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class TrainingTest {
    private val today = LocalDate.of(2026, 11, 30)
    private val zone = ZoneOffset.UTC
    private val days = (1L..10).map { today.minusDays(it) }
    private val habit = Habit.Caffeine

    private fun sleep(day: LocalDate, minutes: Int): SleepSession {
        val end = day.atTime(7, 0).toEpochSecond(zone)
        return SleepSession(end - minutes * 60L, end)
    }

    @Test fun answersMatchTheFollowingMorningAndMissingAnswersStayUnknown() {
        val rows = days.mapIndexed { index, day -> DayTagRow(day, habit.tag(index < 5)) }
        val nights = days.map { it.plusDays(1) }.associateWith { sleep(it, if (it.isAfter(today.minusDays(5))) 400 else 460) }
        val history = TrainingHistory(today, nights, mapOf(today to 4), emptyList(), zone)
        assertEquals(HabitComparison(5, 5, -60), history.compare(habit, rows))
        assertNull(history.compare(habit, rows.drop(1)))
        assertNull(history.compare(Habit.Alcohol, rows))
        assertNull(habit.answer(setOf(habit.tag(true), habit.tag(false))))
        assertEquals(7, history.week(today).nights)
        assertEquals(4.0, history.week(today).feeling)
        assertNull(history.week(today.minusDays(15)).sleep)
    }

    @Test fun clockWrapsAroundMidnightAndRequiresBothKindsOfDay() {
        val nights = days.associateWith {
            val middle = it.atStartOfDay().toEpochSecond(zone) + if (it.dayOfWeek.value > 5) 1800 else -1800
            SleepSession(middle - 14400, middle + 14400)
        }
        val history = TrainingHistory(today, nights, emptyMap(), emptyList(), zone)
        assertEquals(BodyClock(LocalTime.of(23, 30), LocalTime.of(0, 30), 60), history.bodyClock())
        assertNull(history.copy(nights = nights.filterKeys { it.dayOfWeek.value < 6 }).bodyClock())
    }

    @Test fun dailyPlanRespectsRestSignalsTimeAndSleepDebt() {
        val sports = listOf(SportTypes.OUTDOOR_RUN, SportTypes.OUTDOOR_RUN, SportTypes.WALK)
        assertEquals(0, DailyCoach.suggest(90, true, false, 30, sports).minutes)
        assertEquals(0, DailyCoach.suggest(30, false, false, 30, sports).minutes)
        assertEquals(20, DailyCoach.suggest(90, false, true, 60, sports).minutes)
        assertEquals(SportTypes.WALK, DailyCoach.suggest(null, false, false, 15, sports).sport)
        val plan = DailyCoach.suggest(80, false, false, 10, sports).plan()
        assertEquals(WorkoutTarget.Time(600), plan.target)
        assertEquals(SportTypes.OUTDOOR_RUN, plan.sportType)
        assertFalse(plan.useGps)
        assertEquals(LocalTime.of(22, 0), DailyCoach.bedtime(LocalTime.of(7, 0), 480, 300, true))
    }

    @Test fun routineAndWeightsRoundTrip() {
        val routine = Routine("A|B", listOf(0, 0, 3))
        assertEquals(routine, Routine.parse(routine.encode()))
        assertNull(Routine.parse("Bench|1,98"))
        assertNull(Routine.parse("|1"))
        assertEquals(Strength.COMMON_LIFTS.size, Gym.groups.size)
        val set = AppWorkoutSet(100, 0, 100, 120, exercise = "Press", reps = 5, weightKg = 40f)
        val sets = listOf(set, set.copy(weightKg = 50f), set.copy(weightKg = 70f, end = null))
        assertEquals(Gym.Volume(Muscle.Chest, 2, 450f), Gym.volumes(sets, mapOf("press" to Muscle.Chest)).single())
        assertEquals(50f, Gym.records(sets).single().weight)
    }

    private fun course(offset: Double = 0.0, paused: Boolean = false): RaceTrack {
        val w = AppWorkout(100, 300, SportTypes.OUTDOOR_RUN, useGps = true, keepRoute = true)
        val points = (0L..200L).map { t -> Route.Point(100 + t, 18.0 + offset, 73.0 + t * 0.00004, 3f, 4f) }
        return requireNotNull(RaceTrack.from(if (paused) w.withPause(140, 160) else w, points))
    }

    @Test fun raceChecksLocationAndMovingTime() {
        val race = course(paused = true)
        assertEquals(180L, race.duration)
        val ref = race.samples.first { it.point.t >= 220 }
        assertEquals(ref.point.t - 120, ref.seconds)
        assertEquals(8, race.gap(ref.meters, ref.seconds - 8, ref.point))
        assertNull(race.gap(ref.meters, ref.seconds, ref.point.copy(lat = 19.0)))
        assertNull(race.gap(ref.meters, ref.seconds, ref.point.copy(accuracy = 200f)))
        assertFalse(race.matches(course(0.01)))
        assertTrue(race.matches(course(paused = true)))
        assertNull(RaceTrack.from(race.workout.copy(keepRoute = false), race.samples.map { it.point }))
        val ahead = LiveRace(race).update(7)
        assertEquals(true, ahead.update(-2).ahead)
        assertEquals(false, ahead.update(-7).ahead)
        assertNull(ahead.update(null).ahead)
    }

    @Test fun heatCountsVisitsNotFixesAndCanMaskEndpoints() {
        val race = course()
        val heat = RouteHeat.grid(listOf(race, race), false)
        assertTrue(heat.isNotEmpty())
        assertTrue(heat.values.all { it == 2 })
        val hidden = RouteHeat.grid(listOf(race), true)
        assertTrue(hidden.isNotEmpty())
        assertNotNull(hidden.keys.firstOrNull { it.column in 0 until RouteHeat.COLUMNS && it.row in 0 until RouteHeat.ROWS })
    }
}
