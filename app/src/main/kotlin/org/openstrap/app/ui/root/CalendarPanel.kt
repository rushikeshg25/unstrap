package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloChip
import android.app.DatePickerDialog
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.openstrap.app.data.DailyCoach
import org.openstrap.app.data.HybridPlan
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.Routine
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.Strength
import org.openstrap.app.data.WeekPlan
import org.openstrap.app.data.WorkoutPlan
import org.openstrap.app.data.WorkoutTarget
import org.openstrap.app.data.catching
import org.openstrap.app.presentation.DayWords
import java.time.LocalDate

private val goals = listOf(
    R.string.week_maintain, R.string.week_cardio, R.string.week_strength, R.string.week_five, R.string.week_ten, R.string.training_sleep,
    R.string.hybrid_five, R.string.hybrid_ten, R.string.hybrid_half,
)
private val sessions = listOf(
    R.string.week_rest, R.string.week_easy, R.string.week_run, R.string.week_lift, R.string.week_walk, R.string.week_race,
)

@Composable
internal fun CalendarPanel(hooks: PageHooks, recovery: RecoveryResult, idle: Boolean) {
    val settings = hooks.container.settings
    val plan by settings.weekPlan.collectAsStateWithLifecycle(WeekPlan())
    val saved by settings.routines.collectAsStateWithLifecycle(emptyList())
    val routine = saved.find { it.name == plan.routine }
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    fun save(change: (WeekPlan) -> WeekPlan) {
        scope.launch { failed = catching { settings.changeWeek(change) }.isFailure }
    }
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    Choices {
        WeekPlan.Goal.entries.forEach { goal ->
            HaloChip(
                stringResource(goals[goal.ordinal]), {
                    val weeks = HybridPlan.weeks(goal)
                    save { current ->
                        if (current.goal == goal && current.event != null) return@save current
                        val end = weeks?.let { recovery.date.plusWeeks(it.toLong()).minusDays(1) }
                        current.copy(goal = goal, event = end ?: current.event.takeIf { HybridPlan.weeks(current.goal) == null })
                    }
                },
                variant = ChipVariant.Choice, selected = plan.goal == goal,
            )
        }
    }
    val hybrid = HybridPlan.weeks(plan.goal) != null
    if (hybrid) TrainingNote(stringResource(R.string.hybrid_help))
    if (hybrid || plan.goal == WeekPlan.Goal.Strength) Choices {
        saved.forEach { row ->
            HaloChip(row.name, { save { it.copy(routine = row.name) } }, variant = ChipVariant.Choice, selected = routine == row)
        }
    }
    if (hybrid || plan.goal in listOf(WeekPlan.Goal.Five, WeekPlan.Goal.Ten)) {
        RaceDay(plan.event, recovery.date) { day -> save { it.copy(event = day) } }
    }
    TrainingNote(stringResource(R.string.week_days))
    Choices {
        for (offset in weekOffsets) {
            val day = recovery.date.plusDays(offset)
            HaloChip(
                DayWords.weekdayShort(day), { save { it.toggle(day.dayOfWeek) } },
                variant = ChipVariant.Choice, selected = day.dayOfWeek in plan.days,
            )
        }
    }
    if (hybrid) HybridPanel(hooks, plan, recovery, routine, idle)
    else Schedule(plan, routine, recovery, idle, hooks.startTraining)
}

@Composable
private fun RaceDay(event: LocalDate?, today: LocalDate, select: (LocalDate?) -> Unit) {
    val context = LocalContext.current
    val initial = event ?: today
    HaloButton(event?.let { DayWords.dayMonthYear(it) } ?: stringResource(R.string.week_event), {
        DatePickerDialog(
            context, { _, y, m, d -> select(LocalDate.of(y, m + 1, d)) },
            initial.year, initial.monthValue - 1, initial.dayOfMonth,
        ).show()
    })
    if (event != null) HaloButton(stringResource(R.string.training_clear), { select(null) })
}

@Composable
private fun Schedule(plan: WeekPlan, routine: Routine?, recovery: RecoveryResult, idle: Boolean, start: (WorkoutPlan) -> Unit) {
    val today = recovery.date
    val heavy = recovery.chronicLoad?.let { it > 0 && recovery.load >= it } == true
    val reason = DailyCoach.suggest(recovery.readiness.score, recovery.readiness.strainAlert, heavy, EASY, emptyList()).reason
    val rest = reason == DailyCoach.Reason.Rest
    val light = reason != DailyCoach.Reason.Usual
    if (light) TrainingNote(stringResource(R.string.week_adjust))
    for (offset in weekOffsets) {
        val day = today.plusDays(offset)
        val session = plan.session(day, today, light, rest)
        FactRow(DayWords.weekdayDayMonth(day), stringResource(sessions[session.ordinal]))
    }
    val workout = when (plan.session(today, today, light, rest)) {
        WeekPlan.Session.Lift -> WorkoutPlan(
            SportTypes.STRENGTH_TRAINING, logSets = true, routine = routine,
            setsTarget = routine?.lifts?.size, rest = Strength.Rest.DEFAULT,
        )
        WeekPlan.Session.Event -> null
        WeekPlan.Session.Run -> WorkoutPlan(SportTypes.OUTDOOR_RUN, target = WorkoutTarget.Time(RUN_SECONDS))
        WeekPlan.Session.Walk, WeekPlan.Session.Easy -> WorkoutPlan(SportTypes.WALK, target = WorkoutTarget.Time(WALK_SECONDS))
        WeekPlan.Session.Rest -> null
    }
    if (workout != null) HaloButton(stringResource(R.string.training_start), { start(workout) }, enabled = idle)
}

private val weekOffsets = 0L..6L
private const val EASY = 20
private const val WALK_SECONDS = 1200L
private const val RUN_SECONDS = 1800L
