package com.cowbass.synth.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val latestVersion: String,
    val downloadUrl: String,
    val releaseNotes: String
)

object UpdateChecker {
    private const val RELEASES_API_URL =
        "https://api.github.com/repos/OmgItsThecow/CowSynthBass/releases/latest"

    /**
     * Checks GitHub Releases for a newer version than [currentVersion].
     * Returns [UpdateInfo] if a newer release is available, or null otherwise.
     */
    suspend fun checkForUpdate(currentVersion: String): UpdateInfo? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(RELEASES_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            if (tag.isEmpty() || !isNewerVersion(tag, currentVersion)) return@withContext null

            val assets = json.optJSONArray("assets")
            var downloadUrl = json.optString("html_url", "")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        val browserUrl = asset.optString("browser_download_url", "")
                        if (browserUrl.isNotEmpty()) {
                            downloadUrl = browserUrl
                            break
                        }
                    }
                }
            }

            if (downloadUrl.isEmpty()) return@withContext null
            UpdateInfo(
                latestVersion = tag,
                downloadUrl = downloadUrl,
                releaseNotes = json.optString("body", "").take(400)
            )
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun isNewerVersion(remoteTag: String, localVersion: String): Boolean {
        val remoteParts = parseParts(remoteTag)
        val localParts = parseParts(localVersion)
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun parseParts(version: String): List<Int> =
        version.removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .split(".")
            .map { it.toIntOrNull() ?: 0 }
}
