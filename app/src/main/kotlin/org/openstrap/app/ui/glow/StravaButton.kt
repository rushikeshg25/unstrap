package org.openstrap.app.ui.glow

import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.openstrap.app.OpenStrapApp
import org.openstrap.app.R
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.export.FitWriter
import org.openstrap.app.export.LinkScreen
import org.openstrap.app.export.Receipt
import org.openstrap.app.export.StravaLink

@Composable
internal fun StravaButton(summary: WorkoutSummaryData) {
    val context = LocalContext.current
    val title = stringResource(R.string.strava_title)
    var open by rememberSaveable { mutableStateOf(false) }
    HaloButton(title, { open = true }, Modifier.fillMaxWidth())
    if (open) {
        val link = (context.applicationContext as OpenStrapApp).container.strava
        val state by link.state.collectAsStateWithLifecycle()
        LaunchedEffect(link) { link.open() }
        HaloSheet({ link.cancel(); open = false }, title, stringResource(R.string.strava_details)) {
            if (state.failed) HaloNote(stringResource(R.string.strava_failed))
            if (state.busy) HaloNote(stringResource(R.string.strava_busy))
            if (state.athlete == 0L) StravaLogin(link, state.busy)
            else {
                HaloNote(stringResource(R.string.strava_athlete, state.athlete.toString()))
                StravaUpload(link, state, summary)
                HaloNote(stringResource(R.string.strava_auto_note))
                HaloChip(stringResource(R.string.strava_auto), { link.auto(state.since == 0L) },
                    variant = ChipVariant.Choice, selected = state.since > 0, enabled = !state.busy)
                HaloButton(stringResource(R.string.strava_disconnect), { link.forget(true) }, enabled = !state.busy)
            }
            if (state.failed || state.athlete != 0L) ForgetLink(link, state.busy)
        }
    }
}

@Composable
private fun ForgetLink(link: StravaLink, busy: Boolean) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) HaloNote(stringResource(R.string.strava_forget_note))
    HaloButton(stringResource(if (confirm) R.string.strava_confirm else R.string.strava_forget), {
        if (confirm) link.forget(false) else confirm = true
    }, enabled = !busy)
}

@Composable
private fun StravaLogin(link: StravaLink, busy: Boolean) {
    val context = LocalContext.current
    var id by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    HaloNote(stringResource(R.string.strava_config))
    PageField(id, { id = it.filter(Char::isDigit) }, stringResource(R.string.strava_client))
    PageField(secret, { secret = it.trim() }, stringResource(R.string.strava_secret),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
    if (failed) HaloNote(stringResource(R.string.strava_failed))
    HaloButton(stringResource(R.string.strava_connect), {
        val target = link.authorize(id, secret)
        secret = ""
        failed = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, target)) }.onFailure { link.cancel() }.isFailure
    }, enabled = !busy && id.toLongOrNull() != null && secret.isNotBlank())
}

@Composable
private fun StravaUpload(link: StravaLink, state: LinkScreen, summary: WorkoutSummaryData) {
    val start = summary.analysis.workout.start
    val receipt = state.uploads[start]
    when {
        receipt == null -> SendOptions(summary, state.busy) { link.send(summary, it) }
        receipt == Receipt.SENT -> HaloNote(stringResource(R.string.strava_sent))
        receipt > 0 -> {
            HaloNote(stringResource(R.string.strava_wait))
            HaloButton(stringResource(R.string.strava_check), { link.send(summary, FitWriter.Options()) }, enabled = !state.busy)
        }
        else -> {
            HaloNote(stringResource(if (receipt == Receipt.REJECTED) R.string.strava_rejected else R.string.strava_unknown))
            HaloButton(stringResource(R.string.strava_unlock), { link.unlock(start) }, enabled = !state.busy)
        }
    }
}

@Composable
private fun SendOptions(summary: WorkoutSummaryData, busy: Boolean, send: (FitWriter.Options) -> Unit) {
    val start = summary.analysis.workout.start
    var gps by remember(start) { mutableStateOf(false) }
    var pulse by remember(start) { mutableStateOf(false) }
    var sets by remember(start) { mutableStateOf(false) }
    if (summary.keptRoute && summary.usedGps && summary.route.isNotEmpty()) {
        HaloChip(stringResource(R.string.strava_gps), { gps = !gps }, variant = ChipVariant.Choice, selected = gps, enabled = !busy)
        if (gps) HaloNote(stringResource(R.string.strava_route_note))
    }
    if (summary.history.isNotEmpty()) {
        HaloChip(stringResource(R.string.fit_hr), { pulse = !pulse }, variant = ChipVariant.Choice, selected = pulse, enabled = !busy)
    }
    if (summary.sets.isNotEmpty()) {
        HaloChip(stringResource(R.string.fit_sets), { sets = !sets }, variant = ChipVariant.Choice, selected = sets, enabled = !busy)
    }
    HaloButton(stringResource(R.string.strava_upload), { send(FitWriter.Options(gps, pulse, sets)) }, enabled = !busy)
}
