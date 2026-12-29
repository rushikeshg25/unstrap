package org.openstrap.app.net

import org.json.JSONObject

/** Fixed origin, no redirects, bounded reads. Never include the URL, token or body in errors. */
internal object StravaHttp {
    private const val TIMEOUT_MS = 30_000
    private val ok = 200..299

    fun execute(url: String, token: String?, type: String?, body: ByteArray?): JSONObject {
        require(url.startsWith("https://www.strava.com/"))
        val connection = Http.open(url, TIMEOUT_MS)
        return try {
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", requireNotNull(type))
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val code = connection.responseCode
            check(code in ok)
            val result = Http.replyText(connection, code)
            if (result.isBlank()) JSONObject() else JSONObject(result)
        } finally {
            connection.disconnect()
        }
    }
}
