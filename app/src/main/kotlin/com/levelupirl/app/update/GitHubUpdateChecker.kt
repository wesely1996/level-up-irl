package com.levelupirl.app.update

import com.levelupirl.domain.update.AppVersion
import com.levelupirl.domain.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks GitHub Releases for a newer version. Used by sideloaded (GitHub) builds;
 * the Play Store build will use Play's in-app update API instead.
 */
class GitHubUpdateChecker(private val repo: String) {

    suspend fun check(currentVersionName: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val current = AppVersion.parse(currentVersionName.removeSuffix("-debug"))
            ?: return@withContext UpdateCheckResult.Failed("unknown current version")
        try {
            val json = fetch("https://api.github.com/repos/$repo/releases/latest")
            parse(json, current)
        } catch (e: Exception) {
            UpdateCheckResult.Failed(e.message ?: "network error")
        }
    }

    private fun fetch(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                error("no releases published yet")
            }
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    internal companion object {
        fun parse(json: String, current: AppVersion): UpdateCheckResult {
            val release = JSONObject(json)
            val latest = AppVersion.parse(release.getString("tag_name"))
                ?: return UpdateCheckResult.Failed("unrecognized release tag")
            if (latest <= current) return UpdateCheckResult.UpToDate

            val assets = release.optJSONArray("assets")
            val apkUrl = (0 until (assets?.length() ?: 0))
                .map { assets!!.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") }
                ?.getString("browser_download_url")
            return UpdateCheckResult.Available(latest, apkUrl ?: release.getString("html_url"))
        }
    }
}
