package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import org.openstrap.app.R
import org.openstrap.app.data.Route
import org.openstrap.app.data.RunFitness
import org.openstrap.app.data.RunReview
import org.openstrap.app.data.catching
import org.openstrap.app.presentation.Pace
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloChip

private val paceLabels = listOf(
    R.string.pace_recovery, R.string.pace_easy, R.string.pace_steady, R.string.pace_threshold, R.string.pace_interval, R.string.pace_sprint,
)

@Composable
internal fun FitnessPanel(runs: TrainingRows<RunReview>) {
    var open by rememberSaveable { mutableStateOf(false) }
    HaloChip(stringResource(R.string.run_fitness), { open = !open })
    if (!open) return
    RunReview.extra.forEach { metres ->
        val best = runs.mapNotNull { it.best[metres] }.minOrNull()
        if (best != null) FactRow(stringResource(R.string.run_metres, metres), Units.workoutClock(best))
    }
    val five = runs.mapNotNull { it.best[FIVE_KM] }.minOrNull()
    if (five != null) {
        TrainingNote(stringResource(R.string.run_zones_note))
        RunFitness.zones(five).forEachIndexed { i, pace ->
            FactRow(stringResource(paceLabels[i]), Pace.text(pace) ?: stringResource(R.string.training_none))
        }
    } else TrainingNote(stringResource(R.string.run_need_five))
    val recent = runs.mapNotNull { it.efficiency }.take(RECENT)
    if (recent.size >= 2) TrainingNote(stringResource(R.string.run_economy, recent.last(), recent.first()))
    val drift = runs.mapNotNull { it.drift }.take(RECENT)
    if (drift.size >= 2) TrainingNote(stringResource(R.string.run_decouple, drift.last(), drift.first()))
}

private const val FIVE_KM = 5
private const val RECENT = 6

@Composable
internal fun RunTechnique(hooks: PageHooks, start: Long) {
    val row by produceState<Pair<RunFitness.Technique?, Int?>?>(null, start) {
        value = null
        value = catching {
            withContext(hooks.container.appScope.coroutineContext.minusKey(Job)) {
                val dao = hooks.container.database.healthDao()
                val w = dao.appWorkoutOnce(start) ?: return@withContext null
                val end = w.end ?: return@withContext null
                val points = dao.routeOnce(start).map { it.point }.filter { it.t in w.from..end }
                val intervals = dao.roundsOnce(start).mapNotNull { r ->
                    r.workEnd?.takeIf { r.workStart >= w.from && it <= end }?.minus(r.workStart)
                }
                RunFitness.technique(Route.track(points), dao.activityOnce(w.from, end)) to RunFitness.intervalSpread(intervals)
            }
        }.getOrNull()
    }
    row?.first?.let { technique ->
        technique.stride?.let { TrainingNote(stringResource(R.string.run_stride_stats, it.cadence, it.cm)) }
        if (technique.up != null && technique.down != null) {
            TrainingNote(stringResource(R.string.run_climb_stats, technique.up, technique.down))
        }
        technique.adjusted?.let {
            TrainingNote(stringResource(R.string.run_adjusted, Pace.text(it) ?: stringResource(R.string.training_none)))
        }
    }
    row?.second?.let { TrainingNote(stringResource(R.string.run_interval_delta, it)) }
}
