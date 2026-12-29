package org.openstrap.app.export

import android.net.Uri
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.openstrap.app.data.Strength
import org.openstrap.app.data.WorkoutRepository
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.data.catching

internal data class LinkScreen(
    val athlete: Long = 0, val since: Long = 0, val uploads: Map<Long, Long> = emptyMap(),
    val busy: Boolean = false, val failed: Boolean = false,
) {
    fun automatic(start: Long) = athlete > 0 && since > 0 && start > since && start !in uploads
}

/** Positive values are remote upload IDs, never permission to send another file. */
internal object Receipt {
    const val UNCERTAIN = -1L
    const val SENT = -2L
    const val REJECTED = -3L

    fun parse(reply: JSONObject): Long = when {
        reply.optLong("activity_id") > 0 -> SENT
        !reply.isNull("error") && reply.optString("error").isNotBlank() -> REJECTED
        reply.optLong("id") > 0 -> reply.getLong("id")
        else -> UNCERTAIN
    }
}

private fun JSONObject.screen(): LinkScreen {
    val uploads = optJSONObject("uploads") ?: JSONObject()
    val receipts = uploads.keys().asSequence().associate { it.toLong() to uploads.getLong(it) }
    return LinkScreen(optLong("athlete"), optLong("since"), receipts)
}

private const val EARLY_SECONDS = 120L
private fun now() = Instant.now().epochSecond

private fun JSONObject.updateTokens(reply: JSONObject, vault: StravaStore) {
    put("access", reply.getString("access_token"))
    put("refresh", reply.getString("refresh_token"))
    put("expires", reply.getLong("expires_at"))
    vault.save(this)
}

private fun JSONObject.token(api: StravaApi, vault: StravaStore): String {
    if (getLong("expires") <= now() + EARLY_SECONDS) {
        updateTokens(api.exchange(getString("client"), getString("secret"), "refresh_token", getString("refresh")), vault)
    }
    return getString("access")
}

private fun JSONObject.record(vault: StravaStore, start: Long, value: Long) {
    getJSONObject("uploads").put(start.toString(), value)
    vault.save(this)
}

internal class StravaLink(
    private val vault: StravaStore, private val scope: CoroutineScope, private val api: StravaApi,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val pending = AtomicReference<Consent?>()
    private val mutex = Mutex()
    private val screen = MutableStateFlow(LinkScreen())
    val state: StateFlow<LinkScreen> = screen

    fun authorize(id: String, secret: String): Uri {
        val request = Consent(id, secret, now())
        pending.set(request)
        return request.authorize()
    }

    fun cancel() { pending.set(null) }

    fun receive(uri: Uri) {
        val request = pending.get() ?: return
        if (request.matches(uri, now()) && pending.compareAndSet(request, null)) {
            run {
                check(optLong("athlete") == 0L)
                val reply = api.exchange(request.id, request.secret, "authorization_code", request.code(uri))
                val athlete = reply.getJSONObject("athlete").getLong("id")
                check(athlete > 0)
                put("athlete", athlete).put("client", request.id).put("secret", request.secret)
                put("uploads", JSONObject())
                updateTokens(reply, vault)
            }
        }
    }

    fun open() = run { }
    fun auto(enabled: Boolean) = run {
        check(getLong("athlete") > 0)
        put("since", if (enabled) now() else 0L)
        vault.save(this)
    }

    fun forget(revoke: Boolean) {
        cancel()
        run(clear = !revoke) {
            if (revoke) {
                // Keep automatic sharing off even if token refresh or revocation fails.
                put("since", 0L)
                vault.save(this)
                api.revoke(token(api, vault))
            }
            vault.clear()
        }
    }

    /** No backfill, no periodic work and no automatic retry after a network failure. */
    fun finished(start: Long, repository: WorkoutRepository) = run {
        if (screen().automatic(start)) {
            val summary = repository.phoneSummary(start).first()
            if (summary != null && summary.analysis.workout.start == start) upload(summary, FitWriter.Options())
        }
    }

    fun send(summary: WorkoutSummaryData, options: FitWriter.Options) = run {
        val start = summary.analysis.workout.start
        val receipt = screen().uploads[start]
        when {
            receipt == null -> upload(summary, options)
            receipt > 0 -> {
                val result = Receipt.parse(api.status(token(api, vault), receipt))
                if (result != Receipt.UNCERTAIN) record(vault, start, result)
            }
        }
    }

    /** Explicitly unlock only uncertain or rejected attempts after the user has checked the account. */
    fun unlock(start: Long) = run {
        val marker = screen().uploads[start]
        if (marker == Receipt.UNCERTAIN || marker == Receipt.REJECTED) {
            getJSONObject("uploads").remove(start.toString())
            vault.save(this)
        }
    }

    private fun JSONObject.upload(summary: WorkoutSummaryData, options: FitWriter.Options) {
        val start = summary.analysis.workout.start
        val file = FitWriter.write(summary, options.copy(hideEnds = true), Strength.COMMON_LIFTS)
        val bearer = token(api, vault)
        record(vault, start, Receipt.UNCERTAIN)
        record(vault, start, Receipt.parse(api.upload(bearer, start, file)))
    }

    private fun run(clear: Boolean = false, action: suspend JSONObject.() -> Unit) {
        scope.launch(io) {
            mutex.withLock {
                screen.value = screen.value.copy(busy = true, failed = false)
                val result = catching { (if (clear) JSONObject() else vault.load()).action() }
                val fresh = catching { vault.load().screen() }
                screen.value = (fresh.getOrNull() ?: LinkScreen()).copy(failed = fresh.isFailure || result.isFailure)
            }
        }
    }

}
