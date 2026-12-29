package org.openstrap.app.export

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.openstrap.app.data.WorkoutAnalysis
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.db.Workout
import android.app.Application
import android.net.Uri
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.openstrap.app.data.Route
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StravaTest {
    @Test fun callbackRequiresMatchingFreshStateAndWriteConsent() {
        val auth = Consent("1", "never-send-in-browser", 100L)
        val url = auth.authorize()
        assertFalse(url.toString().contains(auth.secret))
        val state = url.getQueryParameter("state")
        val callback = Uri.parse("$CALLBACK?code=login&state=$state&scope=read,activity:write")
        assertTrue(auth.matches(callback, 101L))
        assertEquals("login", auth.code(callback))
        assertFalse(auth.matches(callback, 701L))
        assertFalse(auth.matches(Uri.parse("$callback&state=$state"), 110L))
        assertFalse(auth.matches(Uri.parse("$CALLBACK?state=wrong"), 110L))
        assertFalse(auth.matches(Uri.parse("$CALLBACK/extra?state=$state"), 110L))
        assertTrue(runCatching { auth.code(Uri.parse("$CALLBACK?code=ok&scope=read")) }.isFailure)
        assertTrue(runCatching { auth.code(Uri.parse("$callback&error=access_denied")) }.isFailure)
    }

    @Test fun neverReplayUncertainOrPendingSendsOrBackfill() {
        val state = LinkScreen(7, 12, mapOf(13L to Receipt.UNCERTAIN, 14L to 85L, 15L to Receipt.SENT))
        assertFalse(LinkScreen(7).automatic(50))
        for (start in 9L..15L) assertFalse(state.automatic(start))
        assertTrue(state.automatic(16))
        assertEquals(85L, Receipt.parse(JSONObject().put("id", 85).put("error", JSONObject.NULL)))
        assertEquals(Receipt.SENT, Receipt.parse(JSONObject().put("activity_id", 99)))
        assertEquals(Receipt.REJECTED, Receipt.parse(JSONObject().put("error", "duplicate").put("id", 85)))
        assertEquals(Receipt.UNCERTAIN, Receipt.parse(JSONObject()))
    }

    @Test fun multipartIsPrivateAndCropHidesBothEndsEvenOnRepeatVisits() {
        val body = StravaApi.multipart("test", 123L, "FIT".encodeToByteArray()).decodeToString()
        assertTrue(body.contains("name=\"visibility\"\r\n\r\nonly_me\r\n"))
        assertTrue(body.contains("unstrap_123.fit"))
        assertTrue(body.endsWith("\r\n\r\nFIT\r\n--test--\r\n"))
        val route = listOf(0.0, 0.001, 0.005, 0.0001, 0.01, 0.009, 0.006, 0.01).mapIndexed { i, lat ->
            Route.Point(i.toLong(), lat, 0.0, 5f)
        }
        assertEquals(listOf(2L, 6L), FitWriter.crop(route).map { it.t })
        assertTrue(FitWriter.crop(emptyList()).isEmpty())
    }

    private class Memory : StravaStore {
        private var value = "{}"
        override fun load() = JSONObject(value)
        override fun save(data: JSONObject) { value = data.toString() }
        override fun clear() { value = "{}" }
    }

    @Test fun offlineDisconnectStopsAutomaticUploadsBeforeRevocationAndAcrossRestart() = runBlocking {
        val memory = Memory()
        memory.save(JSONObject().put("athlete", 27).put("since", 12).put("access", "example").put("expires", Long.MAX_VALUE))
        var duringRequest: Long? = null
        val api = StravaApi { _, _, _, _ ->
            duringRequest = memory.load().optLong("since")
            throw java.io.IOException("offline")
        }
        val link = StravaLink(memory, this, api, Dispatchers.Unconfined)
        link.forget(revoke = true)
        assertTrue(link.state.value.failed)
        val reopened = StravaLink(memory, this, api, Dispatchers.Unconfined)
        reopened.open()
        assertEquals(27L, reopened.state.value.athlete)
        assertFalse(reopened.state.value.automatic(13L))
        assertEquals(0L, duringRequest)
    }

    @Test fun repeatedCallbackAndDroppedResponseCannotRepeatAnUpload() = runBlocking {
        val start = 1700000000L
        val workout = Workout(start, start + 600, SportTypes.OUTDOOR_RUN, 95, 50, null, null, null, null, null, null, null, null)
        val analysis = WorkoutAnalysis(workout, workout.end, emptyList(), null, null, null, null, emptyList(), 185, true)
        val summary = WorkoutSummaryData(analysis, emptyList(), start, workout.end, null)
        val memory = Memory()
        val requests = mutableListOf<String>()
        val transport = StravaApi { url, token, _, body ->
            requests.add(url)
            when {
                url.endsWith("/token") -> {
                    val refresh = requireNotNull(body).decodeToString().contains("grant_type=refresh_token")
                    JSONObject().put("athlete", JSONObject().put("id", 17)).put("expires_at", if (refresh) Long.MAX_VALUE else 0)
                        .put("access_token", if (refresh) "renewed" else "old").put("refresh_token", if (refresh) "second" else "first")
                }
                url.endsWith("/uploads") -> {
                    assertEquals("renewed", token)
                    assertEquals("second", memory.load().getString("refresh"))
                    throw java.io.IOException("disconnected")
                }
                else -> error("Unexpected request")
            }
        }
        val link = StravaLink(memory, this, transport, Dispatchers.Unconfined)
        val nonce = link.authorize("12", "test").getQueryParameter("state")
        val callback = Uri.parse("$CALLBACK?code=login&state=$nonce&scope=activity:write")
        link.receive(callback)
        link.receive(callback)
        assertEquals(1, requests.size)
        assertEquals(0L, link.state.value.since)
        link.send(summary, FitWriter.Options())
        assertTrue(link.state.value.failed)
        assertEquals(Receipt.UNCERTAIN, link.state.value.uploads[start])
        val reopened = StravaLink(memory, this, transport, Dispatchers.Unconfined)
        reopened.send(summary, FitWriter.Options())
        assertEquals(3, requests.size)
        reopened.unlock(start)
        assertTrue(reopened.state.value.uploads.isEmpty())
        reopened.forget(false)
        assertEquals(0L, reopened.state.value.athlete)
    }
}
