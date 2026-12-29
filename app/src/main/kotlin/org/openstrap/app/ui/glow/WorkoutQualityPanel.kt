package org.openstrap.app.ui.glow

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.data.HeartTimeline
import org.openstrap.app.data.Route
import org.openstrap.app.data.SignalQuality
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.HeartRate
import org.openstrap.app.data.WorkoutAnalysis
import org.openstrap.app.data.WorkoutQuality
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.presentation.Units
import java.text.NumberFormat

@Composable
internal fun WorkoutQualityButton(a: WorkoutAnalysis, summary: WorkoutSummaryData?) {
    var open by rememberSaveable(a.workout.start) { mutableStateOf(false) }
    val title = stringResource(R.string.s36_report)
    HaloButton(title, { open = true }, Modifier.fillMaxWidth())
    if (open) HaloSheet({ open = false }, title) {
        val result = remember(a, summary) {
            val points = summary?.takeIf { it.usedGps && it.keptRoute }?.route
            HeartTimeline.forWorkout(a, summary)?.let { WorkoutQuality.measure(it, points) }
        }
        if (result == null || result.active <= 0) HaloNote(stringResource(R.string.s36_unavailable))
        else {
            WorkoutQualityPanel(result, a.fromPhone, summary?.usedGps == true, a.distanceMeters, a.distanceFromSteps,
                a.workout.sportType == SportTypes.TREADMILL)
            if (summary != null) SignalNotes(summary, result)
        }
    }
}

@Composable
private fun SignalNotes(s: WorkoutSummaryData, quality: WorkoutQuality) {
    val spikes = remember(s) {
        SignalQuality.spikes(s.history.filter { (t, bpm) ->
            t in s.analysis.shownStart until s.analysis.end && HeartRate.isValid(bpm) &&
                s.pauses.none { t >= it.first && t < it.last }
        }.distinctBy { it.first }.sortedBy { it.first }).size
    }
    if (spikes > 0) HaloNote(stringResource(R.string.signal_spikes, spikes))
    if (quality.live < quality.active * MIN_LIVE) HaloNote(stringResource(R.string.signal_low))
    if (s.usedGps && s.keptRoute) {
        val gaps = remember(s) {
            val points = Route.clean(s.route)
            (1..points.lastIndex).count { i ->
                SignalQuality.breaks(points, i) && s.pauses.none { it.first < points[i].t && it.last > points[i - 1].t }
            }
        }
        if (gaps > 0) HaloNote(stringResource(R.string.signal_route, gaps))
    }
}

private const val MIN_LIVE = 0.85

@Composable
internal fun WorkoutQualityPanel(
    q: WorkoutQuality, phone: Boolean, gps: Boolean, metres: Float?, steps: Boolean, treadmill: Boolean = false,
) {
    val format = NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 }
    fun percent(seconds: Int) = format.format(seconds.toDouble() / q.active)
    Column {
        FactRow(stringResource(R.string.s36_hr_cover), percent(q.active - q.missing))
        if (phone) {
            FactRow(stringResource(R.string.s36_hr_live), percent(q.live))
            FactRow(stringResource(R.string.quality_history), Units.workoutClock(q.recovered.toLong()))
            val message = when (q.advice) {
                WorkoutQuality.Advice.Gap -> R.string.quality_gaps
                WorkoutQuality.Advice.Recovered -> R.string.quality_coarse
                WorkoutQuality.Advice.Live -> R.string.quality_live
            }
            HaloNote(stringResource(message))
        }
        FactRow(stringResource(R.string.s36_gaps), Units.workoutClock(q.missing.toLong()))
        FactRow(stringResource(R.string.s36_longest), Units.workoutClock(q.longestGap.toLong()))
        val gpsLabel = when {
            q.gpsSeconds != null -> percent(q.gpsSeconds)
            !phone -> stringResource(R.string.s36_no_route)
            gps -> stringResource(R.string.s36_private_route)
            else -> stringResource(R.string.s36_no_gps)
        }
        FactRow(stringResource(R.string.s36_gps), gpsLabel)
        if (q.gpsSeconds != null) HaloNote(stringResource(R.string.gps_density))
        val distance = metres?.let { Units.distance(it, Units.Precision.Workout, steps) }
        val distanceLabel = when {
            steps -> R.string.s36_step_dist
            treadmill -> R.string.treadmill_edit
            else -> R.string.s36_gps_dist
        }
        if (distance != null) FactRow(stringResource(distanceLabel), distance)
        HaloNote(stringResource(if (phone) R.string.s36_report_note else R.string.s36_strap_note))
    }
}
