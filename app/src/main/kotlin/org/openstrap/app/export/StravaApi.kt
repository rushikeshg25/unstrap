package org.openstrap.app.export

import android.net.Uri
import androidx.core.net.toUri
import java.net.URLEncoder
import java.util.UUID
import org.json.JSONObject

internal const val CALLBACK = "io.github.rushikeshg25.unstrap://localhost/strava"
internal const val WRITE = "activity:write"

internal class Consent(val id: String, val secret: String, val at: Long) {
    private val nonce = UUID.randomUUID().toString()
    fun authorize(): Uri = "https://www.strava.com/oauth/mobile/authorize".toUri().buildUpon()
        .appendQueryParameter("client_id", id).appendQueryParameter("response_type", "code")
        .appendQueryParameter("redirect_uri", CALLBACK).appendQueryParameter("approval_prompt", "force")
        .appendQueryParameter("scope", WRITE).appendQueryParameter("state", nonce).build()

    fun matches(uri: Uri, now: Long): Boolean {
        val target = uri.toString().substringBefore('?') == CALLBACK && uri.fragment == null
        return target && now - at in 0..TTL && uri.getQueryParameters("state") == listOf(nonce)
    }

    fun code(uri: Uri): String {
        require(uri.getQueryParameter("error") == null)
        require(WRITE in uri.getQueryParameters("scope").single().split(',', ' '))
        return uri.getQueryParameters("code").single().also { require(it.isNotBlank()) }
    }

    private companion object { const val TTL = 600L }
}

/** HTTPS to a fixed origin. Never display the response body, URL or exception. */
internal class StravaApi(
    private val transport: (url: String, token: String?, type: String?, body: ByteArray?) -> JSONObject,
) {
    companion object {
        private const val DOMAIN = "https://www.strava.com"
        private const val UPLOAD = "/api/v3/uploads"

        fun multipart(boundary: String, start: Long, file: ByteArray): ByteArray {
            val head = buildString {
                fun field(name: String, value: String) {
                    append("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n")
                }
                field("data_type", "fit")
                field("visibility", "only_me")
                field("external_id", "unstrap_$start.fit")
                append("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"workout.fit\"\r\n")
                append("Content-Type: application/octet-stream\r\n\r\n")
            }
            return head.encodeToByteArray() + file + "\r\n--$boundary--\r\n".encodeToByteArray()
        }
    }

    fun exchange(id: String, secret: String, grant: String, value: String) = form(
        "/oauth/token", mapOf("client_id" to id, "client_secret" to secret, "grant_type" to grant,
            (if (grant == "authorization_code") "code" else "refresh_token") to value),
    )

    fun revoke(token: String) = form("/oauth/deauthorize", mapOf("access_token" to token))

    private fun form(path: String, fields: Map<String, String>): JSONObject {
        val body = fields.entries.joinToString("&") { it.key + "=" + URLEncoder.encode(it.value, "UTF-8") }
        return request(path, null, "application/x-www-form-urlencoded", body.encodeToByteArray())
    }

    fun status(token: String, id: Long) = request("$UPLOAD/$id", token)

    fun upload(token: String, start: Long, file: ByteArray): JSONObject {
        val boundary = UUID.randomUUID().toString()
        return request(UPLOAD, token, "multipart/form-data; boundary=$boundary", multipart(boundary, start, file))
    }

    private fun request(path: String, token: String?, type: String? = null, body: ByteArray? = null): JSONObject {
        return transport(DOMAIN + path, token, type, body)
    }
}
