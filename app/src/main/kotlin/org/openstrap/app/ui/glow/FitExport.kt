package org.openstrap.app.ui.glow

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openstrap.app.R
import org.openstrap.app.data.Strength
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.data.catching
import org.openstrap.app.export.FitWriter

@Composable
@Suppress("InjectDispatcher") // User-initiated document write, like GPX.
internal fun FitExport(summary: WorkoutSummaryData) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val start = summary.analysis.workout.start
    var open by rememberSaveable(start) { mutableStateOf(false) }
    var route by rememberSaveable(start) { mutableStateOf(false) }
    var hr by rememberSaveable(start) { mutableStateOf(false) }
    var sets by rememberSaveable(start) { mutableStateOf(false) }
    var saving by remember(start) { mutableStateOf(false) }
    val title = stringResource(R.string.fit_export)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            val options = FitWriter.Options(route, hr, sets)
            saving = true
            scope.launch {
                val result = catching {
                    withContext(Dispatchers.IO) {
                        val bytes = FitWriter.write(summary, options, if (options.sets) Strength.COMMON_LIFTS else emptyList())
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                    }
                }
                saving = false
                if (result.isSuccess) open = false
                Toast.makeText(context, if (result.isSuccess) R.string.fit_saved else R.string.fit_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    StravaButton(summary)
    HaloButton(title, {
        route = false
        hr = false
        sets = false
        open = true
    }, Modifier.fillMaxWidth(), enabled = !saving)
    if (open) HaloSheet({ if (!saving) open = false }, title, stringResource(R.string.fit_details)) {
        if (summary.keptRoute && summary.usedGps && summary.route.isNotEmpty()) {
            HaloChip(stringResource(R.string.fit_gps), { route = !route },
                variant = ChipVariant.Choice, selected = route, enabled = !saving)
        }
        if (summary.history.isNotEmpty()) {
            HaloChip(stringResource(R.string.fit_hr), { hr = !hr },
                variant = ChipVariant.Choice, selected = hr, enabled = !saving)
        }
        if (summary.sets.isNotEmpty()) {
            HaloChip(stringResource(R.string.fit_sets), { sets = !sets },
                variant = ChipVariant.Choice, selected = sets, enabled = !saving)
        }
        HaloButton(stringResource(R.string.fit_save), {
            runCatching { save.launch("unstrap_$start.fit") }
                .onFailure { Toast.makeText(context, R.string.fit_failed, Toast.LENGTH_SHORT).show() }
        }, Modifier.fillMaxWidth(), enabled = !saving)
    }
}
