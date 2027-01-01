package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val isDirectApk: Boolean,
)

enum class UnavailableReason {
    NETWORK,
    NOT_FOUND,
    RATE_LIMITED,
    NO_RELEASE,
    INVALID_CONFIG,
}

sealed interface UpdateCheckResult {
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Unavailable(
        val reason: UnavailableReason = UnavailableReason.NETWORK,
        val httpCode: Int? = null,
    ) : UpdateCheckResult
}

object UpdatePreferences {
    private const val PREFS_NAME = "kazi_villa_updates"
    private const val KEY_DISMISSED_TAG = "dismissed_tag"

    fun getDismissedTag(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DISMISSED_TAG, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun setDismissedTag(context: Context, tagName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_TAG, tagName)
            .apply()
    }
}

object AppUpdateChecker {
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_NOTES_LENGTH = 800
    private const val HTTP_TOO_MANY_REQUESTS = 429
    private val REPO_PATTERN = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    internal fun isValidRepoFormat(repo: String): Boolean = REPO_PATTERN.matches(repo.trim())

    internal fun classifyHttpError(httpCode: Int): UnavailableReason = when (httpCode) {
        HttpURLConnection.HTTP_NOT_FOUND -> UnavailableReason.NOT_FOUND
        HttpURLConnection.HTTP_FORBIDDEN, HTTP_TOO_MANY_REQUESTS -> UnavailableReason.RATE_LIMITED
        else -> UnavailableReason.NETWORK
    }

    suspend fun checkForUpdateResult(
        currentVersion: String = BuildConfig.VERSION_NAME,
        repo: String = BuildConfig.UPDATE_REPO,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val trimmedRepo = repo.trim()
        if (!isValidRepoFormat(trimmedRepo)) {
            return@withContext UpdateCheckResult.Unavailable(UnavailableReason.INVALID_CONFIG)
        }
        var connection: HttpURLConnection? = null
        try {
            val endpoint = URL("https://api.github.com/repos/$trimmedRepo/releases/latest")
            connection = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "KaziVillaRentApp/$currentVersion")
            }

            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                return@withContext UpdateCheckResult.Unavailable(
                    reason = classifyHttpError(code),
                    httpCode = code,
                )
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isEmpty()) {
                return@withContext UpdateCheckResult.Unavailable(
                    reason = UnavailableReason.NO_RELEASE,
                    httpCode = HttpURLConnection.HTTP_OK,
                )
            }

            val cleanLatest = normalizeVersionLabel(tagName)
            if (!isVersionNewer(currentVersion, cleanLatest)) {
                return@withContext UpdateCheckResult.UpToDate
            }

            var downloadUrl = ""
            var isDirectApk = false
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "").trim()
                    if (name.endsWith(".apk", ignoreCase = true) && isSafeHttpsUrl(url)) {
                        downloadUrl = url
                        isDirectApk = true
                        break
                    }
                }
            }
            if (downloadUrl.isEmpty()) {
                val htmlUrl = json.optString("html_url", "").trim()
                if (isSafeHttpsUrl(htmlUrl)) {
                    downloadUrl = htmlUrl
                }
            }
            if (downloadUrl.isEmpty()) {
                return@withContext UpdateCheckResult.Unavailable(
                    reason = UnavailableReason.NO_RELEASE,
                    httpCode = HttpURLConnection.HTTP_OK,
                )
            }

            val title = json.optString("name", "").trim().ifBlank { "Kazi Villa v$cleanLatest" }
            val notes = json.optString("body", "").trim().take(MAX_NOTES_LENGTH)

            UpdateCheckResult.Available(
                AppUpdateInfo(
                    currentVersion = normalizeVersionLabel(currentVersion),
                    latestVersion = cleanLatest,
                    tagName = tagName,
                    title = title,
                    releaseNotes = notes,
                    downloadUrl = downloadUrl,
                    isDirectApk = isDirectApk,
                ),
            )
        } catch (_: Exception) {
            UpdateCheckResult.Unavailable(UnavailableReason.NETWORK)
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
        repo: String = BuildConfig.UPDATE_REPO,
    ): AppUpdateInfo? {
        return (checkForUpdateResult(currentVersion, repo) as? UpdateCheckResult.Available)?.info
    }

    fun openUpdateDownload(context: Context, url: String) {
        if (!isSafeHttpsUrl(url)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "No browser app found to open the update link.",
                Toast.LENGTH_SHORT,
            ).show()
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "Could not open the update link.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    internal fun normalizeVersionLabel(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V")
    }

    internal fun isSafeHttpsUrl(url: String): Boolean {
        if (!url.startsWith("https://", ignoreCase = true)) return false
        return try {
            val uri = Uri.parse(url)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    internal fun isVersionNewer(current: String, latest: String): Boolean {
        val currentParts = parseNumericSegments(current)
        val latestParts = parseNumericSegments(latest)
        if (latestParts.isEmpty()) return false
        val maxLen = maxOf(currentParts.size, latestParts.size)
        for (i in 0 until maxLen) {
            val c = currentParts.getOrElse(i) { 0 }
            val l = latestParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseNumericSegments(raw: String): List<Int> {
        val core = normalizeVersionLabel(raw)
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (core.isEmpty()) return emptyList()
        return core.split('.')
            .mapNotNull { seg -> seg.trim().toIntOrNull() }
    }
}
