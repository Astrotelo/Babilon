package app.babilon.sync

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/**
 * Minimal Google Drive v3 client for one file in the app's private appDataFolder.
 * The user never sees this folder in Drive; only this app can read it.
 */
class DriveClient(private val accessToken: String) {

    /** Returns the sync file's content, or null if it doesn't exist yet. */
    fun download(): Pair<String, String>? {
        val id = findFileId() ?: return null
        val content = request("https://www.googleapis.com/drive/v3/files/$id?alt=media", "GET")
        return id to content
    }

    fun upload(existingId: String?, content: String) {
        if (existingId != null) {
            // HttpURLConnection has no PATCH; Google APIs accept the override header.
            request(
                "https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media",
                "POST",
                body = content,
                contentType = "application/json; charset=UTF-8",
                extraHeaders = mapOf("X-HTTP-Method-Override" to "PATCH"),
            )
        } else {
            val boundary = "babilon-${System.currentTimeMillis()}"
            val metadata = JSONObject().put("name", FILE_NAME).put("parents", org.json.JSONArray().put("appDataFolder"))
            val body = buildString {
                append("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadata.toString()).append("\r\n")
                append("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n")
                append(content).append("\r\n")
                append("--$boundary--")
            }
            request(
                "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart",
                "POST",
                body = body,
                contentType = "multipart/related; boundary=$boundary",
            )
        }
    }

    private fun findFileId(): String? {
        val q = URLEncoder.encode("name = '$FILE_NAME' and trashed = false", "UTF-8")
        val response = request(
            "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=$q&fields=files(id,modifiedTime)&orderBy=modifiedTime%20desc",
            "GET",
        )
        val files = JSONObject(response).optJSONArray("files") ?: return null
        return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
    }

    private fun request(
        url: String,
        method: String,
        body: String? = null,
        contentType: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            extraHeaders.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            if (body != null) {
                connection.doOutput = true
                contentType?.let { connection.setRequestProperty("Content-Type", it) }
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code == 401) throw AuthExpired()
            if (code !in 200..299) throw IOException("Drive respondió HTTP $code: ${text.take(300)}")
            return text
        } finally {
            connection.disconnect()
        }
    }

    class AuthExpired : IOException("La sesión de Google expiró")

    companion object {
        const val FILE_NAME = "babilon-sync.json"
        const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    }
}
