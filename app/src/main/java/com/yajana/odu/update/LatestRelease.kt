package com.yajana.odu.update

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface ReleaseFetch {
    data class Release(
        val tagName: String,
        val notes: String,
        val apkName: String,
        val apkUrl: String,
    ) : ReleaseFetch

    data object NotFound : ReleaseFetch
    data object NoApk : ReleaseFetch
    data object RateLimited : ReleaseFetch
    data object Unreadable : ReleaseFetch
    data object Failed : ReleaseFetch
}

fun interface LatestReleaseSource {
    suspend fun latest(): ReleaseFetch
}

fun parseLatestRelease(json: String): ReleaseFetch {
    val root = try {
        JSONObject(json)
    } catch (_: Exception) {
        return ReleaseFetch.Unreadable
    }
    val tag = root.optString("tag_name")
    if (tag.isBlank()) return ReleaseFetch.Unreadable
    val notes = root.optString("body").trim()
    val assets = root.optJSONArray("assets") ?: return ReleaseFetch.NoApk
    var fallbackName: String? = null
    var fallbackUrl: String? = null
    for (index in 0 until assets.length()) {
        val asset = assets.optJSONObject(index) ?: continue
        val name = asset.optString("name")
        val url = asset.optString("browser_download_url")
        if (!name.endsWith(".apk", ignoreCase = true) || url.isBlank()) continue
        if (name.startsWith("odu-")) {
            return ReleaseFetch.Release(tagName = tag, notes = notes, apkName = name, apkUrl = url)
        }
        if (fallbackName == null) {
            fallbackName = name
            fallbackUrl = url
        }
    }
    val name = fallbackName ?: return ReleaseFetch.NoApk
    val url = fallbackUrl ?: return ReleaseFetch.NoApk
    return ReleaseFetch.Release(tagName = tag, notes = notes, apkName = name, apkUrl = url)
}

class GithubReleases(
    private val userAgent: String,
    private val endpoint: String = LATEST,
) : LatestReleaseSource {
    override suspend fun latest(): ReleaseFetch = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = open(endpoint)
            when (connection.responseCode) {
                200 -> {
                    val body = connection.inputStream.use { input -> readLimited(input, MAX_BODY) }
                        ?: return@withContext ReleaseFetch.Unreadable
                    parseLatestRelease(body)
                }
                404 -> ReleaseFetch.NotFound
                403, 429 -> ReleaseFetch.RateLimited
                else -> ReleaseFetch.Failed
            }
        } catch (_: IOException) {
            ReleaseFetch.Failed
        } finally {
            connection?.disconnect()
        }
    }

    private fun readLimited(input: InputStream, maxBytes: Int): String? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (output.size() + read > maxBytes) return null
            output.write(buffer, 0, read)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun open(url: String): HttpURLConnection {
        return (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
    }

    companion object {
        const val LATEST = "https://api.github.com/repos/YajanaRao/Odu/releases/latest"
        private const val MAX_BODY = 1_000_000
    }
}
