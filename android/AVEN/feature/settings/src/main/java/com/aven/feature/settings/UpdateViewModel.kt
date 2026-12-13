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
            val current = currentVersion.substringBefore("-debug").substringBefore("-")
            if (isNewer(tag, current)) {
                UpdateUiState(isNewer = true, latestVersion = tag, releaseUrl = url, message = "Update available: v$tag")
            } else {
                UpdateUiState(latestVersion = tag, message = "You're up to date (v$current).")
            }
        } catch (e: Exception) {
            UpdateUiState(message = "Could not check for updates. Try again later.")
        }
    }

    private fun isNewer(latest: String, current: String): Boolean {
        val l = latest.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val c = current.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(l.size, c.size)) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv != cv) return lv > cv
        }
        return false
    }
}
