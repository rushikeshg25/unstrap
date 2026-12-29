package org.openstrap.app.ui.root

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openstrap.app.R
import org.openstrap.app.data.answerHabit
import org.openstrap.app.data.Days
import org.openstrap.app.data.JOURNAL_DAYS
import org.openstrap.app.data.RaceTrack
import org.openstrap.app.data.RecoveryResult
import org.openstrap.app.data.SleepHistory
import org.openstrap.app.data.RunReview
import org.openstrap.app.data.SleepSource
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.device.WorkoutState
import org.openstrap.app.ui.glow.GlowType
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloPageColumn
import org.openstrap.app.ui.glow.HaloPageHeader
import org.openstrap.app.ui.glow.HeaderVariant
import org.openstrap.app.ui.glow.NavRow
import org.openstrap.app.ui.glow.PageVariant
import org.openstrap.app.ui.theme.AppIcons
import java.time.LocalDate
import java.time.ZoneId

private enum class Tool(val title: Int, val note: Int) {
    Journal(R.string.training_journal, R.string.training_journal_note),
    Report(R.string.training_report, R.string.training_report_note),
    Coach(R.string.training_coach, R.string.training_coach_note),
    Sleep(R.string.training_sleep, R.string.training_sleep_note),
    Routines(R.string.training_gym, R.string.training_gym_note),
    Records(R.string.training_records, R.string.training_records_note),
    Calibration(R.string.compare_title, R.string.compare_title_note),
    Experiments(R.string.trial_title, R.string.trial_title_note),
    Focus(R.string.focus_title, R.string.focus_title_note),
    Power(R.string.phone_power, R.string.phone_power_note),
    Stress(R.string.balance_title, R.string.balance_title_note),
    Breathe(R.string.breathe_title, R.string.breathe_title_note),
    Lifts(R.string.lift_title, R.string.lift_title_note),
    Running(R.string.run_title, R.string.run_title_note),
    Calendar(R.string.week_title, R.string.week_title_note),
    Reminders(R.string.remind_title, R.string.remind_title_note),
    Answers(R.string.answer_title, R.string.answer_title_note),
    Routes(R.string.training_routes, R.string.training_routes_note),
}

/** A snapshot of immutable database rows. Each edit produces a new list for Compose. */
@androidx.compose.runtime.Immutable
internal class TrainingRows<T>(source: Collection<T>) : AbstractList<T>() {
    private val values = source.toList()
    override val size get() = values.size
    override fun get(index: Int) = values[index]
}

private data class Snapshot(
    val history: TrainingHistory,
    val tags: TrainingRows<DayTagRow>,
    val recovery: RecoveryResult?,
    val sets: TrainingRows<AppWorkoutSet>,
    val courses: TrainingRows<RaceTrack>,
    val female: Boolean,
    val runs: TrainingRows<RunReview>,
)

private suspend fun PageHooks.readTraining(tool: Tool, today: LocalDate): Snapshot {
    val dao = container.database.healthDao()
    val zone = ZoneId.systemDefault()
    val since = today.minusDays(JOURNAL_DAYS)
    val journal = tool in setOf(Tool.Journal, Tool.Report, Tool.Sleep, Tool.Experiments)
    val nights = if (journal) SleepSource(dao).sessionsOnce(
        since.minusDays(1).atStartOfDay(zone).toEpochSecond(), today.plusDays(1).atStartOfDay(zone).toEpochSecond() - 1,
    ) else emptyList()
    val scores = if (tool == Tool.Report || tool == Tool.Calibration) {
        dao.checkInsOnce(since, today).associate { it.day to it.feeling }
    } else emptyMap()
    val scoreTools = setOf(
        Tool.Coach, Tool.Sleep, Tool.Calibration, Tool.Experiments, Tool.Stress, Tool.Breathe, Tool.Calendar, Tool.Answers,
    )
    val profile = if (tool in scoreTools) container.settings.profile.first() else null
    val recovery = profile?.let { container.health.recovery(today, it) }
    val sets = when (tool) {
        Tool.Lifts -> dao.trainingSets(Days.start(since, zone), Days.end(today, zone))
        Tool.Records -> dao.trainingSets(Long.MIN_VALUE, Long.MAX_VALUE)
        Tool.Routines -> dao.trainingSets(Days.start(today.minusDays(6), zone), Days.end(today, zone))
        else -> emptyList()
    }
    val courses = if (tool == Tool.Routes) {
        dao.recentRouteWorkouts().mapNotNull { w ->
            RaceTrack.from(w, dao.routeOnce(w.start).map { it.point })
        }
    } else emptyList()
    val runs = if (tool == Tool.Running) {
        container.runs.recent(Days.start(since.plusDays(1), zone), Days.end(today, zone))
    } else emptyList()
    return Snapshot(
        TrainingHistory(today, SleepHistory.mainSleeps(nights, zone), scores, workoutsVm.workouts.value, zone),
        TrainingRows(
            if (tool in setOf(Tool.Journal, Tool.Experiments, Tool.Focus, Tool.Breathe, Tool.Lifts, Tool.Reminders, Tool.Answers)) {
                dao.dayTagsOnce(since, today)
            } else emptyList(),
        ),
        recovery,
        TrainingRows(sets), TrainingRows(courses), profile?.sex == org.openstrap.app.data.settings.UserProfile.Sex.Female,
        TrainingRows(runs),
    )
}

@Composable
internal fun TrainingHost(hooks: PageHooks, padding: PaddingValues, close: () -> Unit) {
    var tool by rememberSaveable { mutableStateOf<Tool?>(null) }
    val selected = tool
    val back = { if (selected == null) close() else tool = null }
    BackHandler(enabled = selected != null) { tool = null }
    key(selected) {
        HaloPageColumn(padding, PageVariant.Detail) {
            HaloPageHeader(stringResource(selected?.title ?: R.string.training_title), back, variant = HeaderVariant.Detail)
            if (selected == null) {
                Tool.entries.forEach {
                    NavRow(stringResource(it.title), stringResource(it.note), { tool = it }, below = true, icon = AppIcons.CalendarBlank)
                }
            } else {
                TrainingTool(hooks, selected)
            }
        }
    }
}

@Composable
private fun TrainingTool(hooks: PageHooks, tool: Tool) {
    val today by hooks.dayVm.today.collectAsStateWithLifecycle()
    val workouts by hooks.workoutsVm.workouts.collectAsStateWithLifecycle()
    val state by hooks.container.workout.state.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    val snapshot by produceState<Result<Snapshot>?>(null, tool, today, refresh, state is WorkoutState.Recording) {
        value = catching {
            withContext(hooks.container.appScope.coroutineContext.minusKey(Job)) { hooks.readTraining(tool, today) }
        }
    }
    val data = snapshot?.getOrNull()
    if (data == null) {
        if (snapshot == null) TrainingNote(stringResource(R.string.training_loading))
        else HaloButton(stringResource(R.string.training_retry), { refresh++ })
        return
    }
    val history = remember(data, workouts) { data.history.copy(workouts = workouts) }
    TrainingContent(hooks, tool, history, data, state is WorkoutState.Idle)
}

@Composable
private fun TrainingContent(hooks: PageHooks, tool: Tool, history: TrainingHistory, data: Snapshot, idle: Boolean) {
    when (tool) {
        Tool.Journal -> Journal(hooks, history, data.tags)
        Tool.Report -> Report(history)
        Tool.Coach -> Coach(history, requireNotNull(data.recovery), data.female, idle, hooks.startTraining)
        Tool.Sleep -> WeeklySleep(hooks, history, requireNotNull(data.recovery))
        Tool.Routines -> Routines(hooks, data.sets, idle)
        Tool.Records -> Records(hooks, data.sets, history)
        Tool.Calibration -> CalibrationPanel(history, requireNotNull(data.recovery))
        Tool.Experiments -> Experiments(hooks, history, data.tags, requireNotNull(data.recovery))
        Tool.Focus -> LoadPanel(hooks, history, data.tags)
        Tool.Power -> PhonePower(hooks)
        Tool.Stress -> StressPanel(history, requireNotNull(data.recovery), trainingMinute(hooks))
        Tool.Breathe -> BreathingPanel(hooks, data.tags, requireNotNull(data.recovery))
        Tool.Lifts -> LiftPanel(hooks, history, data.sets, data.tags)
        Tool.Running -> RunPanel(hooks, history, data.runs)
        Tool.Calendar -> CalendarPanel(hooks, requireNotNull(data.recovery), idle)
        Tool.Reminders -> ReminderPanel(hooks, history.today, data.tags)
        Tool.Answers -> TrainingAnswers(history, requireNotNull(data.recovery), data.tags)
        Tool.Routes -> Courses(data.courses, idle, hooks.startTraining, hooks.container.appScope.coroutineContext.minusKey(Job))
    }
}

@Composable
private fun Journal(hooks: PageHooks, history: TrainingHistory, initial: TrainingRows<DayTagRow>) {
    var rows by remember(initial) { mutableStateOf(initial) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    JournalContent(history, rows, busy) { day, habit, answer ->
        if (!busy) {
            busy = true
            scope.launch {
                failed = catching {
                    val dao = hooks.container.database.healthDao()
                    hooks.container.database.answerHabit(day, habit, answer)
                    rows = TrainingRows(dao.dayTagsOnce(history.today.minusDays(JOURNAL_DAYS), history.today))
                }.isFailure
                busy = false
            }
        }
    }
}

@Composable
internal fun TrainingNote(text: String) {
    Text(text, Modifier.fillMaxWidth(), style = GlowType.body, color = GlowType.noteColor)
}

@Composable
internal fun TrainingTitle(text: String) {
    Text(text, Modifier.fillMaxWidth(), style = GlowType.pageTitle, color = Color.White)
}
