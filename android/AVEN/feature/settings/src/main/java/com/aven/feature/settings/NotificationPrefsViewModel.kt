package com.aven.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.NotificationRepository
import com.aven.core.model.NotificationPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.TimeZone
import javax.inject.Inject
import kotlinx.coroutines.launch

data class NotificationPrefsUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val quietEnabled: Boolean = false,
    /** Minutes-of-day in the device timezone. */
    val quietStartMinLocal: Int = 22 * 60,
    val quietEndMinLocal: Int = 7 * 60,
    val digestEnabled: Boolean = true,
    val saving: Boolean = false
)

/**
 * Quiet hours are edited in device-local time and converted to UTC
 * minutes-of-day for storage (the server compares against UTC now()).
 */
@HiltViewModel
class NotificationPrefsViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    var uiState by mutableStateOf(NotificationPrefsUiState())
        private set

    /** Last successfully persisted snapshot — rollback target (TODO 9). */
    private var lastSaved: NotificationPrefsUiState? = null

    init { load() }

    fun load() {
        viewModelScope.launch {
            when (val result = notificationRepository.getPreferences()) {
                is Resource.Success -> {
                    val prefs = result.data
                    uiState = uiState.copy(
                        loading = false,
                        error = null,
                        quietEnabled = prefs.quietEnabled,
                        quietStartMinLocal = prefs.quietStartMinUtc?.let { utcToLocal(it) } ?: 22 * 60,
                        quietEndMinLocal = prefs.quietEndMinUtc?.let { utcToLocal(it) } ?: 7 * 60,
                        digestEnabled = prefs.digestEnabled
                    )
                    lastSaved = uiState
                }
                is Resource.Error -> uiState = uiState.copy(loading = false, error = result.error.message)
                Resource.Loading -> Unit
            }
        }
    }

    fun onQuietEnabledChange(enabled: Boolean) {
        uiState = uiState.copy(quietEnabled = enabled)
        save()
    }

    fun onDigestEnabledChange(enabled: Boolean) {
        uiState = uiState.copy(digestEnabled = enabled)
        save()
    }

    fun stepStart(deltaMinutes: Int) {
        uiState = uiState.copy(quietStartMinLocal = wrap(uiState.quietStartMinLocal + deltaMinutes))
        save()
    }

    fun stepEnd(deltaMinutes: Int) {
        uiState = uiState.copy(quietEndMinLocal = wrap(uiState.quietEndMinLocal + deltaMinutes))
        save()
    }

    private fun save() {
        val state = uiState
        val previous = lastSaved // snapshot for rollback (TODO 9)
        val prefs = NotificationPreferences(
            quietStartMinUtc = if (state.quietEnabled) localToUtc(state.quietStartMinLocal) else null,
            quietEndMinUtc = if (state.quietEnabled) localToUtc(state.quietEndMinLocal) else null,
            digestEnabled = state.digestEnabled
        )
        viewModelScope.launch {
            uiState = uiState.copy(saving = true)
            val result = notificationRepository.savePreferences(prefs)
            uiState = when (result) {
                is Resource.Success -> {
                    lastSaved = state
                    uiState.copy(saving = false, error = null)
                }
                is Resource.Error -> previous?.let { prev ->
                    // Rollback: optimistic toggle/step must not lie on failure.
                    uiState.copy(
                        saving = false,
                        error = result.error.message,
                        quietEnabled = prev.quietEnabled,
                        quietStartMinLocal = prev.quietStartMinLocal,
                        quietEndMinLocal = prev.quietEndMinLocal,
                        digestEnabled = prev.digestEnabled
                    )
                } ?: uiState.copy(saving = false, error = result.error.message)
                Resource.Loading -> uiState
            }
        }
    }

    private fun wrap(minutes: Int): Int = ((minutes % 1440) + 1440) % 1440

    private fun offsetMinutes(): Int =
        TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000

    private fun localToUtc(localMin: Int): Int = wrap(localMin - offsetMinutes())

    private fun utcToLocal(utcMin: Int): Int = wrap(utcMin + offsetMinutes())
}

fun formatMinutesOfDay(minutes: Int): String {
    val m = ((minutes % 1440) + 1440) % 1440
    val hour24 = m / 60
    val min = m % 60
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return "%d:%02d %s".format(hour12, min, suffix)
}
