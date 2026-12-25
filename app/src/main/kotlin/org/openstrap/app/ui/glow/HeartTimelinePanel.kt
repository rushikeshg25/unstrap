package org.openstrap.app.ui.glow

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.data.HeartTimeline
import org.openstrap.app.data.HeartTimeline.Source
import org.openstrap.app.data.WorkoutAnalysis
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.presentation.TimeOfDay
import org.openstrap.app.presentation.Units
import org.openstrap.app.ui.theme.MetricColors
import org.openstrap.app.ui.theme.Space
import java.time.ZoneId

@Composable
internal fun HeartTimelineButton(a: WorkoutAnalysis, summary: WorkoutSummaryData?) {
    var open by rememberSaveable(a.workout.start) { mutableStateOf(false) }
    val title = stringResource(R.string.s36_heart_timeline)
    HaloButton(title, { open = true }, Modifier.fillMaxWidth())
    if (open) HaloSheet({ open = false }, title) {
        val timeline = remember(a, summary) { HeartTimeline.forWorkout(a, summary) }
        if (timeline == null) HaloNote(stringResource(R.string.s36_unavailable))
        else HeartTimelinePanel(timeline, a.fromPhone)
    }
}

private val Source.ink: Color get() = when (this) {
    Source.Live -> MetricColors.hrv
    Source.Synced -> MetricColors.sleepLight
    Source.Missing -> MetricColors.warn
    Source.Paused -> GlowType.noteColor
}

@Composable
internal fun HeartTimelinePanel(timeline: HeartTimeline, phone: Boolean) {
    val zone = ZoneId.systemDefault()
    Column(verticalArrangement = Arrangement.spacedBy(Space.S8)) {
        FactRow(TimeOfDay.format(timeline.start, zone), TimeOfDay.format(timeline.start + timeline.length, zone))
        // Group consecutive seconds into solid runs. Totals below also work without colour.
        Canvas(Modifier.fillMaxWidth().height(Space.S24)) {
            val scale = size.width / timeline.length
            var start = 0
            while (start < timeline.length) {
                val source = timeline.at(start)
                var end = start + 1
                while (end < timeline.length && timeline.at(end) == source) end++
                drawRect(source.ink, Offset(start * scale, 0f), Size((end - start) * scale, size.height))
                start = end
            }
        }
        for (source in Source.entries) {
            if (!phone && (source == Source.Live || source == Source.Paused)) continue
            val label = when (source) {
                Source.Live -> R.string.s36_live
                Source.Synced -> R.string.s36_synced
                Source.Missing -> R.string.s36_missing
                Source.Paused -> R.string.s36_paused
            }
            HaloNote(
                stringResource(label, Units.workoutClock(timeline.seconds(source).toLong())),
                Modifier.fillMaxWidth(), color = source.ink,
            )
        }
        HaloNote(stringResource(if (phone) R.string.s36_hr_note else R.string.s36_strap_note))
    }
}
