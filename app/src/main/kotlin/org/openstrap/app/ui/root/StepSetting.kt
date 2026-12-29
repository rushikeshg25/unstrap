package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openstrap.app.R
import org.openstrap.app.data.Route
import org.openstrap.app.data.RunCalibration
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.catching
import org.openstrap.app.ui.glow.HaloChip

@Composable
internal fun StepSetting(hooks: PageHooks) {
    val step by hooks.container.settings.runCalibration.collectAsStateWithLifecycle(null)
    step?.let {
        TrainingNote(stringResource(R.string.stride_active, it.cm, it.cadence))
        ApplyStep(hooks, null)
    }
}

@Composable
internal fun LearnStep(hooks: PageHooks, start: Long) = key(start) {
    val used by hooks.container.settings.runCalibration.collectAsStateWithLifecycle(null)
    val value by produceState<RunCalibration?>(null, start) {
        value = catching {
            withContext(hooks.container.appScope.coroutineContext.minusKey(Job)) {
                val dao = hooks.container.database.healthDao()
                val w = dao.appWorkoutOnce(start) ?: return@withContext null
                val end = w.end ?: return@withContext null
                if (!w.keepRoute || w.sportType != SportTypes.OUTDOOR_RUN || w.pauses.isNotEmpty()) return@withContext null
                val points = dao.routeOnce(start).map { it.point }.filter { it.t in w.from..end }
                RunCalibration.learn(Route.track(points), dao.activityOnce(w.from, end))
            }
        }.getOrNull()
    }
    value?.takeIf { it != used }?.let {
        TrainingNote(stringResource(R.string.stride_suggest, it.cm, it.cadence))
        ApplyStep(hooks, it)
    }
}

@Composable
private fun ApplyStep(hooks: PageHooks, step: RunCalibration?) {
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    HaloChip(stringResource(if (step == null) R.string.stride_clear else R.string.stride_accept), {
        scope.launch { failed = catching { hooks.container.settings.calibrateRun(step) }.isFailure }
    })
    if (failed) TrainingNote(stringResource(R.string.training_write_error))
}
