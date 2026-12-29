package org.openstrap.app.ui.root

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import androidx.compose.runtime.mutableStateOf
import org.openstrap.app.data.SleepWeek
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.StrainGoal
import org.openstrap.app.data.strain
import org.openstrap.app.data.DailyCoach
import org.openstrap.app.data.Habit
import org.openstrap.app.data.Recovery
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.WorkoutPlan
import org.openstrap.app.data.Workouts
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.TimeOfDay
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloButtonVariant
import org.openstrap.app.ui.glow.HaloCard
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.ui.theme.Space
import java.time.LocalDate

private const val WEEK_BACK = 6L
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60
private val durations = listOf(10, 20, 30, 45, 60)
private val habits = mapOf(
    Habit.Caffeine to R.string.training_caffeine, Habit.LateMeal to R.string.training_meal,
    Habit.Alcohol to R.string.training_alcohol, Habit.EveningWorkout to R.string.training_evening,
    Habit.Sunlight to R.string.training_sun, Habit.Screens to R.string.training_screen,
)

@Composable
internal fun Choices(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.S8), verticalArrangement = Arrangement.spacedBy(Space.S8)) {
        content()
    }
}

@Composable
internal fun JournalContent(
    history: TrainingHistory, rows: TrainingRows<DayTagRow>, busy: Boolean, answer: (LocalDate, Habit, Boolean?) -> Unit,
) {
    var ago by rememberSaveable { mutableIntStateOf(1) }
    val day = history.today.minusDays(ago.toLong())
    val tags = rows.filter { it.day == day }.map { it.tag }.toSet()
    TrainingTitle(DayWords.dayMonthYear(day))
    Choices {
        HaloChip(stringResource(R.string.training_earlier), { ago++ }, enabled = ago < 90)
        HaloChip(stringResource(R.string.training_later), { ago-- }, enabled = ago > 0)
    }
    habits.forEach { (habit, title) ->
        Column(verticalArrangement = Arrangement.spacedBy(Space.S8)) {
            TrainingNote(stringResource(title))
            Choices {
                val options = listOf(true to R.string.training_yes, false to R.string.training_no, null to R.string.training_skip)
                options.forEach { (value, label) ->
                    HaloChip(
                        stringResource(label), { answer(day, habit, value) },
                        variant = ChipVariant.Choice,
                        selected = habit.answer(tags) == value, enabled = !busy,
                    )
                }
            }
        }
    }
    TrainingTitle(stringResource(R.string.training_impacts))
    TrainingNote(stringResource(R.string.training_compare_note))
    val results = remember(history, rows) { habits.keys.associateWith { history.compare(it, rows) } }
    results.forEach { (habit, result) ->
        if (result != null) {
            TrainingTitle(stringResource(habits.getValue(habit)))
            TrainingNote(stringResource(R.string.training_difference, result.minutes, result.yes, result.no))
        }
    }
}

@Composable
internal fun Report(history: TrainingHistory) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val end = history.today.minusWeeks(offset.toLong())
    Choices {
        HaloChip(stringResource(R.string.training_earlier), { offset++ }, enabled = offset < 11)
        HaloChip(stringResource(R.string.training_later), { offset-- }, enabled = offset > 0)
    }
    for (last in listOf(end, end.minusWeeks(1))) {
        val week = history.week(last)
        HaloCard {
            TrainingTitle(stringResource(R.string.training_period, DayWords.dayMonth(last.minusDays(WEEK_BACK)), DayWords.dayMonth(last)))
            FactRow(stringResource(R.string.training_sessions), week.sessions.toString())
            FactRow(stringResource(R.string.training_time), Units.duration(week.seconds))
            FactRow(
                stringResource(R.string.training_mean_sleep, week.nights),
                week.sleep?.let { Units.duration(it * SECONDS_PER_MINUTE) } ?: stringResource(R.string.training_none),
            )
            FactRow(
                stringResource(R.string.training_feeling),
                week.feeling?.let { stringResource(R.string.training_rating, it) } ?: stringResource(R.string.training_none),
            )
        }
    }
}

private val RecoveryResult.busy: Boolean get() = chronicLoad?.let { it > 0 && load >= it } == true

@Composable
internal fun Coach(history: TrainingHistory, recovery: RecoveryResult, female: Boolean, idle: Boolean, start: (WorkoutPlan) -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(20) }
    val readiness = recovery.readiness
    val recent = history.workouts.filter { it.startedByYou }.sortedByDescending { it.shownStart }.take(20)
    val initial = DailyCoach.suggest(readiness.score, readiness.strainAlert, recovery.busy, minutes, recent.map { it.workout.sportType })
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    var sound by rememberSaveable { mutableStateOf(false) }
    val suggestion = if (initial.reason == DailyCoach.Reason.Usual) initial.copy(sport = selected ?: initial.sport) else initial
    val goal = StrainGoal.plan(recovery, initial.reason, female, sound)
    if (initial.reason == DailyCoach.Reason.Usual) Choices {
        listOf(SportTypes.WALK, SportTypes.OUTDOOR_RUN, SportTypes.INDOOR_CYCLING).forEach { sport ->
            HaloChip(Workouts.sportName(sport), { selected = sport }, variant = ChipVariant.Choice, selected = sport == suggestion.sport)
        }
    }
    TrainingTitle(stringResource(R.string.training_available))
    Choices {
        durations.forEach { n ->
            HaloChip(stringResource(R.string.training_minutes, n), { minutes = n }, variant = ChipVariant.Choice, selected = minutes == n)
        }
    }
    val explanation = when (suggestion.reason) {
        DailyCoach.Reason.Learning -> R.string.training_learning
        DailyCoach.Reason.Rest -> R.string.training_rest
        DailyCoach.Reason.Load -> R.string.training_load
        DailyCoach.Reason.Easy -> R.string.training_easy
        DailyCoach.Reason.Usual -> R.string.training_usual
    }
    HaloCard {
        readiness.score?.let { FactRow(stringResource(R.string.training_readiness), it.toString()) }
        TrainingNote(stringResource(explanation))
        goal?.let {
            TrainingNote(stringResource(R.string.guide_live, recovery.strain, Recovery.strain(it.low), Recovery.strain(it.high)))
            TrainingNote(stringResource(R.string.guide_finish, it.forecast(suggestion.minutes, suggestion.zone)))
            if (it.start >= it.low) TrainingNote(stringResource(R.string.guide_done))
            else HaloChip(stringResource(R.string.guide_sound), { sound = !sound }, variant = ChipVariant.Choice, selected = sound)
        }
        if (suggestion.minutes > 0 && (goal == null || goal.start < goal.high)) {
            TrainingTitle(stringResource(R.string.training_plan, Workouts.sportName(suggestion.sport), suggestion.minutes, suggestion.zone))
            TrainingNote(stringResource(R.string.training_time_target))
            HaloButton(
                stringResource(R.string.training_start), { start(suggestion.plan().copy(goal = goal)) }, Modifier.fillMaxWidth(),
                variant = HaloButtonVariant.Primary, enabled = idle,
            )
        }
    }
}

@Composable
internal fun SleepPlan(history: TrainingHistory, recovery: RecoveryResult, plan: SleepWeek, now: Long, save: (SleepWeek) -> Unit) {
    val context = LocalContext.current
    val tomorrow = history.today.plusDays(1)
    val debt = recovery.readiness.contributors.map { it.detail }
        .filterIsInstance<Recovery.Detail.SleepShortfall>().firstOrNull()?.minutes ?: 0
    val bed = plan.bed(tomorrow, history.zone, recovery.sleepNeed, debt, recovery.busy).atZone(history.zone).toLocalTime()
    HaloCard {
        TrainingTitle(stringResource(R.string.training_lights_out, TimeOfDay.format(bed)))
        FactRow(stringResource(R.string.training_need), Units.duration(recovery.sleepNeed * SECONDS_PER_MINUTE))
        FactRow(stringResource(R.string.training_debt), Units.duration(debt * SECONDS_PER_MINUTE))
        listOf(false, true).forEach { weekend ->
            val minutes = if (weekend) plan.weekend else plan.weekday
            val wake = java.time.LocalTime.MIDNIGHT.plusMinutes(minutes.toLong())
            TrainingNote(stringResource(if (weekend) R.string.training_weekend else R.string.training_weekday))
            HaloButton(stringResource(R.string.training_wake, TimeOfDay.format(wake)), {
                TimePickerDialog(
                    context, { _, hour, minute ->
                        val value = hour * MINUTES_PER_HOUR + minute
                        save(if (weekend) plan.copy(weekend = value) else plan.copy(weekday = value))
                    }, wake.hour, wake.minute, DateFormat.is24HourFormat(context),
                ).show()
            })
        }
        TrainingNote(stringResource(R.string.sleep_latency))
        Choices {
            SleepWeek.latencyChoices.forEach { n ->
                HaloChip(
                    stringResource(R.string.training_minutes, n), { save(plan.copy(latency = n)) },
                    variant = ChipVariant.Choice, selected = n == plan.latency,
                )
            }
        }
    }
    TrainingNote(stringResource(R.string.training_bed_note))
    Bedtimes(history, plan, recovery.sleepNeed, debt, recovery.busy, now)
    TrainingTitle(stringResource(R.string.training_clock))
    val clock = history.bodyClock()
    if (clock == null) TrainingNote(stringResource(R.string.training_need_nights))
    else {
        FactRow(stringResource(R.string.training_weekday), TimeOfDay.format(clock.weekday))
        FactRow(stringResource(R.string.training_weekend), TimeOfDay.format(clock.weekend))
        TrainingNote(stringResource(R.string.training_drift, clock.drift))
    }
}
