package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.ZoneId
import org.openstrap.app.R
import org.openstrap.app.data.Days
import org.openstrap.app.data.catching
import org.openstrap.app.data.HybridPlan
import org.openstrap.app.data.Muscle
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.Routine
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.Strength
import org.openstrap.app.data.WeekPlan
import org.openstrap.app.data.WorkoutPlan
import org.openstrap.app.data.WorkoutTarget
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloButton

private val labels = listOf(
    R.string.week_rest, R.string.week_easy, R.string.hybrid_quality, R.string.hybrid_long, R.string.week_lift, R.string.week_race,
)
private const val WEEK = 7L
private const val MINUTE = 60L
private const val KM = 1000.0

@Composable
internal fun HybridPanel(hooks: PageHooks, week: WeekPlan, recovery: RecoveryResult, routine: Routine?, idle: Boolean) {
    val plan = HybridPlan.from(week) ?: return
    val today = recovery.date
    val ids = exerciseIdsForLegs()
    val zone = ZoneId.systemDefault()
    val from = Days.start(today.minusDays(1), zone)
    val legWork by produceState(false, today, ids, idle) {
        value = catching { hooks.container.database.healthDao().trainingSets(from, Days.end(today, zone)) }.getOrNull().orEmpty().any {
            it.end != null && it.exercise?.lowercase() in ids
        }
    }
    val workouts by hooks.workoutsVm.workouts.collectAsStateWithLifecycle()
    val start = Days.start(today.minusDays(WEEK), zone)
    val end = Days.start(today, zone)
    val recent = workouts.filter { it.startedByYou && it.activeSeconds > 0 && it.shownStart in start until end }
    val running = recent.filter { it.workout.sportType in SportTypes.RUNS }
    val distance = running.sumOf { it.distanceMeters?.toDouble() ?: 0.0 } / KM
    val lifting = recent.filter { it.workout.sportType in SportTypes.STRENGTH }
    TrainingNote(stringResource(R.string.hybrid_summary, running.size, distance, lifting.size))
    if (week.days.size !in 2..MAX_RUNS) {
        TrainingNote(stringResource(R.string.hybrid_choose))
        return
    }
    val report = plan.review(today, week.days, running.map { Days.date(it.shownStart, zone) }.toSet(),
        lifting.map { Days.date(it.shownStart, zone) }.toSet())
    if (report.hasPlan) {
        TrainingNote(stringResource(R.string.hybrid_done, report.runs, report.plannedRuns, report.lifts, report.plannedLifts))
        TrainingNote(stringResource(if (report.missed) R.string.hybrid_missed else R.string.hybrid_met))
    }
    val number = plan.week(today)
    if (number in 1..plan.weeks) TrainingTitle(stringResource(R.string.hybrid_week, number, plan.weeks))
    else TrainingNote(stringResource(R.string.hybrid_outside))
    HybridDays(plan, week, today)
    val original = plan.day(today, week.days)
    val ready = recovery.readiness
    val change = plan.adapt(original, ready.strainAlert, ready.score, legWork)
    if (legWork) TrainingNote(stringResource(R.string.hybrid_legs))
    if (change != original) TrainingNote(stringResource(R.string.hybrid_swap, stringResource(labels[change.kind.ordinal])))
    val session = hybridWorkout(change, routine)
    if (session != null) HaloButton(stringResource(R.string.training_start), { hooks.startTraining(session) }, enabled = idle)
}

private const val MAX_RUNS = 4

@Composable
private fun exerciseIdsForLegs() = muscleLookup().filterValues { it == Muscle.Legs || it == Muscle.Glutes }.keys

@Composable
private fun HybridDays(plan: HybridPlan, week: WeekPlan, today: LocalDate) {
    for (offset in 0L until WEEK) {
        val date = today.plusDays(offset)
        val row = plan.day(date, week.days)
        val name = stringResource(labels[row.kind.ordinal])
        val label = if (row.minutes > 0) stringResource(R.string.hybrid_time, name, row.minutes) else name
        FactRow(DayWords.weekdayDayMonth(date), label)
        if (plan.conflict(plan.day(date.minusDays(1), week.days), row)) TrainingNote(stringResource(R.string.hybrid_clash))
    }
}

private fun hybridWorkout(row: HybridPlan.Day, routine: Routine?) = when (row.kind) {
    HybridPlan.Kind.Gym -> WorkoutPlan(SportTypes.STRENGTH_TRAINING, logSets = true, routine = routine,
        setsTarget = routine?.lifts?.size, rest = Strength.Rest.DEFAULT)
    HybridPlan.Kind.Easy, HybridPlan.Kind.LongRun -> WorkoutPlan(SportTypes.OUTDOOR_RUN, target = WorkoutTarget.Time(row.minutes * MINUTE))
    HybridPlan.Kind.Quality -> WorkoutPlan(SportTypes.OUTDOOR_RUN, structure = "r:120s/90x6:w",
        target = WorkoutTarget.Time(row.minutes * MINUTE))
    else -> null
}
