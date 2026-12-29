package org.openstrap.app.ui.glow.live

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.openstrap.app.R
import org.openstrap.app.data.HeartTrace
import org.openstrap.app.presentation.Units
import org.openstrap.app.presentation.WorkoutCopy
import org.openstrap.app.ui.dashboard.LocalHeartZones
import org.openstrap.app.ui.glow.HaloNote
import org.openstrap.app.ui.glow.HaloSheet
import org.openstrap.app.ui.glow.ZonesBlock
import org.openstrap.app.ui.workout.ZONE_COLORS
import org.openstrap.app.ui.workout.ZoneSeconds

/** Both lists are frozen snapshots published by the recording, never mutated in place. */
@Immutable
internal data class SessionSamples(val history: List<Pair<Long, Int>>, val recent: List<Pair<Long, Int>>)

/** Build only while open. Reuse the recording's periodic history snapshot and append just its new live seconds. */
@Composable
internal fun SessionHeart(
    start: Long, maxHr: Int, bpm: Int?, seconds: ZoneSeconds, samples: SessionSamples, onDismiss: () -> Unit,
) {
    val (history, recent) = samples
    val trace = remember(start, history) { HeartTrace().apply { append(history) } }
    var line by remember(trace) { mutableStateOf(trace.points()) }
    SideEffect(trace, recent) {
        trace.append(recent)
        line = trace.points()
    }
    val zones = LocalHeartZones.current
    val zone = bpm?.let { zones.zoneOf(it, maxHr) }
    HaloSheet(onDismiss, stringResource(R.string.session_heart)) {
        if (bpm != null) HaloNote(stringResource(R.string.workout_live_bpm, bpm))
        if (zone != null) HaloNote(WorkoutCopy.zoneLine(zone))
        if (line.isEmpty()) {
            HaloNote(stringResource(R.string.session_heart_empty))
        } else {
            val elapsed = (line.last().first - start).coerceAtLeast(1L)
            val peak = maxOf(maxHr, line.maxOf { it.second ?: 0 }, 1)
            Canvas(Modifier.fillMaxWidth().height(144.dp)) {
                var previous: Offset? = null
                for ((time, value) in line) {
                    if (value == null) {
                        previous = null
                        continue
                    }
                    val x = size.width * (time - start).coerceIn(0, elapsed) / elapsed
                    val y = size.height * (1f - value.toFloat() / peak)
                    val point = Offset(x, y)
                    val ink = zones.zoneOf(value, maxHr)?.let { ZONE_COLORS[it] } ?: Color.Gray
                    previous?.let { drawLine(ink, it, point, strokeWidth = 2.dp.toPx()) }
                    drawCircle(ink, radius = 2.dp.toPx(), center = point)
                    previous = point
                }
            }
            HaloNote(Units.workoutClock(elapsed))
        }
        ZonesBlock(seconds, maxHr)
    }
}
