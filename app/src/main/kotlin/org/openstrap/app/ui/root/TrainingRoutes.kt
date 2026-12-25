package org.openstrap.app.ui.root

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.withContext
import org.openstrap.app.R
import org.openstrap.app.data.Days
import org.openstrap.app.data.RaceTrack
import org.openstrap.app.data.RouteHeat
import org.openstrap.app.data.WorkoutPlan
import org.openstrap.app.data.WorkoutTarget
import org.openstrap.app.data.Workouts
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloButtonVariant
import org.openstrap.app.ui.glow.HaloCard
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.ui.glow.NavRow
import org.openstrap.app.ui.theme.AppIcons
import org.openstrap.app.ui.theme.MetricColors
import java.time.ZoneId

private const val HEAT_RADIUS = 0.85f
private const val CELL_CENTER = 0.5f

private fun RaceTrack.date() = DayWords.dayMonthYear(Days.date(workout.from, ZoneId.systemDefault()))
private fun RaceTrack.summary() = listOfNotNull(
    Units.distance(length.toFloat(), Units.Precision.Workout), Units.clockDuration(duration),
).joinToString(", ")

@Composable
internal fun Courses(routes: TrainingRows<RaceTrack>, idle: Boolean, start: (WorkoutPlan) -> Unit, worker: CoroutineContext) {
    TrainingNote(stringResource(R.string.training_routes_explain))
    if (routes.isEmpty()) return
    var selected by rememberSaveable { mutableLongStateOf(routes.first().workout.start) }
    val course = routes.find { it.workout.start == selected } ?: routes.first()
    val matched = remember(routes, course) { TrainingRows(routes.filter { course.matches(it) }.sortedBy { it.duration }) }
    var all by rememberSaveable { mutableStateOf(true) }
    var hidden by rememberSaveable { mutableStateOf(true) }
    HaloCard {
        TrainingTitle(stringResource(R.string.training_heatmap))
        Choices {
            HaloChip(stringResource(R.string.training_all), { all = true }, variant = ChipVariant.Choice, selected = all)
            HaloChip(stringResource(R.string.training_similar), { all = false }, variant = ChipVariant.Choice, selected = !all)
            HaloChip(stringResource(R.string.training_hide), { hidden = !hidden }, variant = ChipVariant.Choice, selected = hidden)
        }
        HeatMap(if (all) routes else matched, hidden, worker)
        TrainingNote(stringResource(R.string.training_heat_note))
    }
    HaloCard {
        TrainingTitle(Workouts.sportName(course.workout.sportType))
        TrainingNote(course.date())
        TrainingTitle(course.summary())
        if (matched.size > 1) {
            val best = matched.first()
            TrainingNote(stringResource(R.string.training_matched, matched.size, Units.clockDuration(best.duration)))
            Choices {
                HaloChip(stringResource(R.string.training_fastest), { selected = best.workout.start })
                HaloChip(stringResource(R.string.training_latest), { selected = matched.maxOf { it.workout.start } })
            }
        }
        TrainingNote(stringResource(R.string.training_race_note))
        HaloButton(
            stringResource(R.string.training_race), {
                start(
                    WorkoutPlan(
                        course.workout.sportType, useGps = true, keepRoute = false, raceStart = course.workout.start,
                        target = WorkoutTarget.Distance(course.length.toInt()),
                    ),
                )
            }, Modifier.fillMaxWidth(), variant = HaloButtonVariant.Primary, enabled = idle,
        )
    }
    TrainingTitle(stringResource(R.string.training_pick))
    routes.forEach { row ->
        NavRow(
            Workouts.sportName(row.workout.sportType), listOf(row.date(), row.summary()).joinToString(", "),
            { selected = row.workout.start }, below = true, icon = AppIcons.PersonSimpleRun, selected = course === row,
        )
    }
}

@Composable
private fun HeatMap(routes: TrainingRows<RaceTrack>, hidden: Boolean, worker: CoroutineContext) {
    val heat by produceState<Map<RouteHeat.Cell, Int>?>(null, routes, hidden) {
        value = null
        value = withContext(worker) { RouteHeat.grid(routes, hidden) }
    }
    val map = heat
    when {
        map == null -> TrainingNote(stringResource(R.string.training_loading))
        map.isEmpty() -> TrainingNote(stringResource(R.string.training_masked))
        else -> Canvas(Modifier.fillMaxWidth().aspectRatio(RouteHeat.COLUMNS.toFloat() / RouteHeat.ROWS)) {
            val cell = size.width / RouteHeat.COLUMNS
            val peak = (map.values.max() - 1).coerceAtLeast(1)
            map.forEach { (point, n) ->
                val color = lerp(MetricColors.hrv, MetricColors.warn, (n - 1f) / peak)
                drawCircle(color, cell * HEAT_RADIUS, Offset((point.column + CELL_CENTER) * cell, (point.row + CELL_CENTER) * cell))
            }
        }
    }
}
