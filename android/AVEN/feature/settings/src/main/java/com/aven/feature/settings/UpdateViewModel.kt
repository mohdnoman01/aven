package com.aven.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class UpdateUiState(
    val isChecking: Boolean = false,
    val isNewer: Boolean = false,
    val latestVersion: String? = null,
    val releaseUrl: String? = null,
    val message: String? = null
)

@HiltViewModel
class UpdateViewModel @Inject constructor() : ViewModel() {

    var uiState by mutableStateOf(UpdateUiState())
        private set

    fun check(currentVersion: String) {
        viewModelScope.launch {
            uiState = uiState.copy(isChecking = true, message = null)
            uiState = withContext(Dispatchers.IO) { fetchUpdate(currentVersion) }
        }
    }

    private fun fetchUpdate(currentVersion: String): UpdateUiState {
        return try {
            val conn = (URL("https://api.github.com/repos/mohdnoman01/aven/releases?per_page=5").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "AVEN-Android")
            }
            when (conn.responseCode) {
                403, 429 -> return UpdateUiState(message = "Update check is busy right now. Try again later.")
                !in 200..299 -> return UpdateUiState(message = "Could not check for updates. Try again later.")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val releases = JSONArray(body)
            var latest: JSONObject? = null
            for (i in 0 until releases.length()) {
                val r = releases.getJSONObject(i)
                if (!r.optBoolean("draft", false)) { latest = r; break }
            }
            if (latest == null) return UpdateUiState(message = "No releases found.")
            val tag = latest.optString("tag_name").removePrefix("v")
            val url = latest.optString("html_url")
            val current = currentVersion.substringBefore("-debug")
            if (compareAppVersions(tag, current) > 0) {
                UpdateUiState(isNewer = true, latestVersion = tag, releaseUrl = url, message = "Update available: v$tag")
            } else {
                UpdateUiState(latestVersion = tag, message = "You're up to date (v$current).")
            }
        } catch (e: Exception) {
            UpdateUiState(message = "Could not check for updates. Try again later.")
        }
    }

}

// Compares MAJOR.MINOR.PATCH[-prerelease] versions: a release outranks any
// prerelease of the same core version; prerelease identifiers compare
// numerically when numeric, lexically otherwise (semver rules).
internal fun compareAppVersions(a: String, b: String): Int {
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
