package org.openstrap.app.ui.glow

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch
import org.openstrap.app.R
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.data.catching
import org.openstrap.app.presentation.Units

typealias TreadmillEdit = suspend (start: Long, from: Long, end: Long, metres: Float) -> Boolean

@Composable
internal fun TreadmillDistance(summary: WorkoutSummaryData, edit: TreadmillEdit?) {
    val a = summary.analysis
    if (a.workout.sportType != SportTypes.TREADMILL || edit == null) return
    val scope = rememberCoroutineScope()
    var open by rememberSaveable(a.workout.start) { mutableStateOf(false) }
    val label = stringResource(R.string.treadmill_edit)
    HaloButton(label, { open = true })
    if (!open) return
    var value by rememberSaveable(a.shownStart, a.end) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val metres = value.replace(',', '.').toFloatOrNull()?.times(Units.majorMeters)
    HaloSheet({ if (!saving) open = false }, label, stringResource(R.string.treadmill_note)) {
        PageField(value, { value = it }, label, unit = Units.majorUnit(), enabled = !saving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        if (failed) HaloNote(stringResource(R.string.training_write_error))
        HaloButton(stringResource(R.string.treadmill_save), {
            if (metres != null) {
                saving = true
                scope.launch {
                    failed = catching { edit(a.workout.start, a.shownStart, a.end, metres) }.getOrNull() != true
                    saving = false
                    open = failed
                }
            }
        }, enabled = !saving && metres != null && metres in org.openstrap.app.device.SavedWorkoutEditor.TREADMILL_METRES)
    }
}
