package com.jarvisdiscordbot.dopplerplane.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

data class GitHubRelease(
    val tagName: String,
    val pageUrl: String
)

class GitHubReleaseRepository(
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    fun getLatestRelease(): GitHubRelease {
        val request = Request.Builder()
            .url("https://api.github.com/repos/BenCos17/dopplerplane/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "DopplerPlane-Android")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("GitHub returned HTTP ${response.code}")
            }

            val body = response.body?.string()
                ?: throw IOException("GitHub returned an empty release response")
            val release = JSONObject(body)
            return GitHubRelease(
                tagName = release.getString("tag_name"),
                pageUrl = release.getString("html_url")
            )
        }
    }
}
