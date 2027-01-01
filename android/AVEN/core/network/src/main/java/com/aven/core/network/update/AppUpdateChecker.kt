package com.aven.core.network.update

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

/** Latest published GitHub release found by [AppUpdateChecker]. */
data class LatestRelease(
    /** Tag without the "v" prefix, e.g. "1.0.0-beta.8". */
    val tag: String,
    val releaseUrl: String?,
    val apkUrl: String?
)

sealed interface LatestFetch {
    data class Found(val release: LatestRelease) : LatestFetch

    /** GitHub rate-limited or busy (HTTP 403/429). */
    data object Busy : LatestFetch

    /** Any other failure: network, malformed body, or no releases. */
    data object Failed : LatestFetch
}

/**
 * Shared "is there a newer AVEN release?" check used by Settings and the
 * Home update popup. Blocking IO — call from Dispatchers.IO.
 */
object AppUpdateChecker {

    fun fetchLatest(): LatestFetch {
        val conn = try {
            (URL("https://api.github.com/repos/mohdnoman01/aven/releases?per_page=5")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "AVEN-Android")
            }
        } catch (e: Exception) {
            return LatestFetch.Failed
        }
        return try {
            when (conn.responseCode) {
                403, 429 -> return LatestFetch.Busy
                !in 200..299 -> return LatestFetch.Failed
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val releases = JSONArray(body)
            var latest: JSONObject? = null
            for (i in 0 until releases.length()) {
                val r = releases.getJSONObject(i)
                if (!r.optBoolean("draft", false)) {
                    latest = r
                    break
                }
            }
            if (latest == null) return LatestFetch.Failed
            val tag = latest.optString("tag_name").removePrefix("v")
            if (tag.isBlank()) return LatestFetch.Failed
            val url = latest.optString("html_url").takeIf { it.isNotBlank() }
            // Direct APK asset URL for in-app download (fallback: release page).
            val assets = latest.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }
            LatestFetch.Found(LatestRelease(tag = tag, releaseUrl = url, apkUrl = apkUrl))
        } catch (e: Exception) {
            LatestFetch.Failed
        }
    }

    fun isNewer(latestTag: String, currentVersion: String): Boolean =
        compareAppVersions(latestTag, currentVersion.substringBefore("-debug")) > 0
}

// Compares MAJOR.MINOR.PATCH[-prerelease] versions: a release outranks any
// prerelease of the same core version; prerelease identifiers compare
// numerically when numeric, lexically otherwise (semver rules).
fun compareAppVersions(a: String, b: String): Int {
    val av = a.removePrefix("v").trim()
    val bv = b.removePrefix("v").trim()
    val aCore = av.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
    val bCore = bv.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(aCore.size, bCore.size)) {
        val diff = (aCore.getOrElse(i) { 0 }).compareTo(bCore.getOrElse(i) { 0 })
        if (diff != 0) return diff
    }
    val aPre = av.substringAfter("-", "").takeIf { "-" in av }
    val bPre = bv.substringAfter("-", "").takeIf { "-" in bv }
    if (aPre == null && bPre == null) return 0
    if (aPre == null) return 1
    if (bPre == null) return -1
    val aParts = aPre.split(".")
    val bParts = bPre.split(".")
    for (i in 0 until maxOf(aParts.size, bParts.size)) {
        if (i >= aParts.size) return -1
        if (i >= bParts.size) return 1
        val ap = aParts[i]
        val bp = bParts[i]
        val an = ap.toIntOrNull()
        val bn = bp.toIntOrNull()
        val diff = when {
            an != null && bn != null -> an.compareTo(bn)
            an != null -> -1
            bn != null -> 1
            else -> ap.compareTo(bp)
        }
        if (diff != 0) return diff
    }
    return 0
}
