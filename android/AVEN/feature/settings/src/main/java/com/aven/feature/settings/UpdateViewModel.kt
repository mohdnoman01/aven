package com.aven.feature.settings

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.network.update.AppUpdateChecker
import com.aven.core.network.update.LatestFetch
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UpdateUiState(
    val isChecking: Boolean = false,
    val isNewer: Boolean = false,
    val latestVersion: String? = null,
    val releaseUrl: String? = null,
    val apkUrl: String? = null,
    val message: String? = null,
    /** -1 = idle, 0..100 = download progress, 101 = finished. */
    val downloadProgress: Int = -1,
    val downloadFailed: Boolean = false
)

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val app: Application
) : ViewModel() {

    var uiState by mutableStateOf(UpdateUiState())
        private set

    fun check(currentVersion: String) {
        viewModelScope.launch {
            uiState = uiState.copy(isChecking = true, message = null)
            uiState = withContext(Dispatchers.IO) { fetchUpdate(currentVersion) }
        }
    }

    /**
     * Downloads the release APK inside the app via DownloadManager and
     * polls progress into [uiState]. On success the system installer is
     * opened (user still confirms the install — side-loading rules).
     */
    fun downloadAndInstall() {
        val url = uiState.apkUrl ?: return
        val manager = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val dir = File(app.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, "aven-update.apk")
        if (file.exists()) file.delete()
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle("AVEN update")
            setDescription("Downloading the latest version…")
            setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, "aven-update.apk")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        }
        val downloadId = manager.enqueue(request)
        uiState = uiState.copy(downloadProgress = 0, downloadFailed = false, message = "Downloading update…")
        viewModelScope.launch {
            while (true) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                val cursor = withContext(Dispatchers.IO) { manager.query(query) }
                var progress = uiState.downloadProgress
                var finished = false
                var failed = false
                cursor?.use {
                    if (it.moveToFirst()) {
                        val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val done = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        progress = if (total > 0) ((done * 100) / total).toInt() else 0
                        finished = status == DownloadManager.STATUS_SUCCESSFUL
                        failed = status == DownloadManager.STATUS_FAILED
                    }
                }
                uiState = uiState.copy(
                    downloadProgress = if (finished) 101 else progress,
                    downloadFailed = failed,
                    message = when {
                        finished -> "Download ready — tap Install."
                        failed -> "Download failed. Check your connection and try again."
                        else -> "Downloading update… $progress%"
                    }
                )
                if (finished || failed) break
                delay(500)
            }
        }
    }

    /** Opens the system installer for the downloaded APK. */
    fun installDownloaded() {
        val file = File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "aven-update.apk")
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun fetchUpdate(currentVersion: String): UpdateUiState {
        return when (val result = AppUpdateChecker.fetchLatest()) {
            is LatestFetch.Found -> {
                val tag = result.release.tag
                val current = currentVersion.substringBefore("-debug")
                if (AppUpdateChecker.isNewer(tag, current)) {
                    UpdateUiState(
                        isNewer = true,
                        latestVersion = tag,
                        releaseUrl = result.release.releaseUrl,
                        apkUrl = result.release.apkUrl,
                        message = "Update available: v$tag"
                    )
                } else {
                    UpdateUiState(latestVersion = tag, message = "You're up to date (v$current).")
                }
            }
            LatestFetch.Busy ->
                UpdateUiState(message = "Update check is busy right now. Try again later.")
            LatestFetch.Failed ->
                UpdateUiState(message = "Could not check for updates. Try again later.")
        }
    }

}
