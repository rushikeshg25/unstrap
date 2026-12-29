package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import org.openstrap.app.R
import org.openstrap.app.data.NightDetail
import org.openstrap.app.data.SleepReport
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.catching
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.TimeOfDay
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloChip

@Composable
internal fun SleepDashboard(hooks: PageHooks, history: TrainingHistory) {
    var open by rememberSaveable { mutableStateOf(false) }
    HaloChip(stringResource(R.string.night_title), { open = !open })
    if (!open) return
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.from(history.today).minusMonths(offset.toLong())
    val db = hooks.container.database.healthDao()
    var failed by remember { mutableStateOf(false) }
    val report by produceState<SleepReport?>(null, history, month.year) {
        value = null
        val result = catching {
            withContext(hooks.container.appScope.coroutineContext.minusKey(Job)) { SleepReport.load(db, history, month.year) }
        }
        failed = result.isFailure
        value = result.getOrNull()
    }
    Choices {
        HaloChip(stringResource(R.string.training_earlier), { offset++ }, enabled = offset < MAX_MONTH)
        HaloChip(stringResource(R.string.training_later), { offset-- }, enabled = offset > 0)
    }
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
    report?.let { data ->
        TrainingTitle(month.toString())
        val windows = remember(data, month) { listOf(false, true).map { data.window(month, it) } }
        windows.forEachIndexed { i, window ->
            if (window != null) {
                TrainingNote(stringResource(if (i == 0) R.string.night_month else R.string.night_year,
                    window.n, Units.duration(window.average), Units.duration(window.naps)))
            }
        }
        if (windows.first() == null) TrainingNote(stringResource(R.string.training_empty))
        NightCalendar(hooks, data, month, history.today)
        SleepEffects(data)
    }
}

private const val MAX_MONTH = 120
private const val DIP_FROM = 6L
private const val DIP_TO = 8L

@Composable
private fun NightCalendar(hooks: PageHooks, report: SleepReport, month: YearMonth, today: LocalDate) {
    var pick by rememberSaveable(month.toString()) { mutableIntStateOf(0) }
    val selected = report.nights.keys.filter { YearMonth.from(it) == month }.maxOrNull() ?: return
    val day = if (pick in 1..month.lengthOfMonth()) month.atDay(pick) else selected
    Choices {
        for (n in 1..month.lengthOfMonth()) {
            val date = month.atDay(n)
            HaloChip(n.toString(), { pick = n }, variant = ChipVariant.Choice, selected = date == day, enabled = date in report.nights)
        }
    }
    val night = report.nights[day] ?: return
    TrainingTitle(DayWords.dayMonthYear(day))
    SleepReport.asleep(night)?.let { FactRow(stringResource(R.string.night_asleep), Units.duration(it)) }
    report.naps[day]?.let { FactRow(stringResource(R.string.night_nap), Units.duration(it)) }
    val edited = night.start in report.edits
    if (edited) TrainingNote(stringResource(R.string.night_edited))
    val detail by produceState<NightDetail?>(null, night) {
        value = null
        value = catching {
            withContext(hooks.container.appScope.coroutineContext.minusKey(Job)) {
                NightDetail.load(hooks.container.database.healthDao(), night)
            }
        }.getOrNull()
    }
    detail?.let { Details(it, edited) }
    if (day == today && report.shortNight(night) == true) {
        val wake = Instant.ofEpochSecond(night.end).atZone(report.zone)
        TrainingNote(stringResource(R.string.night_dip, TimeOfDay.format(wake.plusHours(DIP_FROM).toLocalTime()),
            TimeOfDay.format(wake.plusHours(DIP_TO).toLocalTime())))
    }
}

@Composable
private fun Details(detail: NightDetail, edited: Boolean) {
    detail.efficient?.let { TrainingNote(stringResource(R.string.night_eff, it)) }
    detail.longest?.let { FactRow(stringResource(R.string.night_long), Units.duration(it)) }
    detail.interruptions?.let { FactRow(stringResource(R.string.night_breaks), it.toString()) }
    TrainingNote(stringResource(R.string.night_conf, detail.coverage))
    if (edited || detail.coverage < NightDetail.RELIABLE || detail.longest == null) TrainingNote(stringResource(R.string.night_low))
    val missing = stringResource(R.string.training_none)
    fun trend(values: List<Int?>) = values.joinToString(" → ") { it?.toString() ?: missing }
    FactRow(stringResource(R.string.night_hr), trend(detail.pulse))
    FactRow(stringResource(R.string.night_hrv), trend(detail.hrv))
}

@Composable
private fun SleepEffects(data: SleepReport) {
    TrainingTitle(stringResource(R.string.night_effect))
    TrainingNote(stringResource(R.string.night_sample))
    val days = remember(data) { listOf(SportTypes.RUNS, SportTypes.STRENGTH, emptySet()).map { data.following(it) } }
    val labels = listOf(R.string.week_run, R.string.week_lift, R.string.week_rest)
    days.forEachIndexed { i, value ->
        val result = value?.let { stringResource(R.string.night_average, Units.duration(it.second), it.first) }
        FactRow(stringResource(labels[i]), result ?: stringResource(R.string.training_none))
    }
    TrainingNote(stringResource(R.string.night_split))
    val run = remember(data) { data.runComparison() }
    val lift = remember(data) { data.liftComparison() }
    if (run == null && lift == null) TrainingNote(stringResource(R.string.training_empty))
    run?.let { TrainingNote(stringResource(R.string.night_run, it.shorter, it.a, it.usual, it.b)) }
    lift?.let { TrainingNote(stringResource(R.string.night_lift, it.name.orEmpty(), it.shorter, it.a, it.usual, it.b)) }
}
