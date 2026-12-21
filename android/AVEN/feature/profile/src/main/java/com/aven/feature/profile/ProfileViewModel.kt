package com.aven.feature.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.domain.repository.ProfileRepository
import com.aven.core.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProfileUiState(
    val user: User? = null,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    val notice: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: ProfileRepository,
    private val followRepository: FollowRepository,
    @ApplicationContext private val context: Context,
    authRepository: AuthRepository
) : ViewModel() {

    var uiState by mutableStateOf(ProfileUiState())
        private set

    init {
        viewModelScope.launch {
            authRepository.getCurrentUser().collect { user ->
                if (user == null) {
                    uiState = ProfileUiState(isLoading = false)
                } else {
                    loadProfile()
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            loadProfile()
        }
    }

    private suspend fun loadProfile() {
        when (val result = repository.getProfile()) {
            is Resource.Success -> {
                val counts = (followRepository.getCounts(result.data.id) as? Resource.Success)?.data
                uiState = uiState.copy(
                    user = result.data,
                    followersCount = counts?.followers ?: 0,
                    followingCount = counts?.following ?: 0,
                    isLoading = false,
                    error = null
                )
            }
            is Resource.Error -> uiState = uiState.copy(
                isLoading = false,
                error = result.error.message
            )
            Resource.Loading -> uiState = uiState.copy(isLoading = true)
        }
    }

    fun saveUsername(value: String) {
        val username = value.trim()
        if (!USERNAME_REGEX.matches(username)) {
            uiState = uiState.copy(
                error = "Use 3-24 lowercase letters, numbers or underscores.",
                notice = null
            )
            return
        }
        save { repository.updateUsername(username) }
    }

    fun setPrivate(isPrivate: Boolean) {
        save { repository.updatePrivacy(isPrivate) }
    }

    fun setShowSeen(showSeen: Boolean) {
        save { repository.updateShowSeen(showSeen) }
    }

    fun onAvatarPicked(uri: Uri) {
        viewModelScope.launch {
            uiState = uiState.copy(isSaving = true, error = null, notice = null)
            val bytes = try {
                withContext(Dispatchers.IO) { decodeAvatar(uri) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (bytes == null) {
                uiState = uiState.copy(isSaving = false, error = "Could not read that photo.")
                return@launch
            }
            save { repository.uploadAvatar(bytes) }
        }
    }

    private fun decodeAvatar(uri: Uri): ByteArray? {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val bitmap = applyExifOrientation(raw, orientation)
        if (bitmap !== raw) raw.recycle()
        val maxDim = maxOf(bitmap.width, bitmap.height)
        val scaled = if (maxDim > 1024) {
            val scale = 1024f / maxDim
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        } else bitmap
        return ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            out.toByteArray()
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun saveBio(value: String) {
        val bio = value.trim()
        if (bio.length > 160) {
            uiState = uiState.copy(error = "Keep your bio under 160 characters.", notice = null)
            return
        }
        save { repository.updateBio(bio) }
    }

    private fun save(update: suspend () -> Resource<Unit>) {
        viewModelScope.launch {
            uiState = uiState.copy(isSaving = true, error = null, notice = null)
            when (val result = update()) {
                is Resource.Success -> {
                    uiState = uiState.copy(isSaving = false, notice = "Saved.")
                    load()
                }
                is Resource.Error -> uiState = uiState.copy(
                    isSaving = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    private companion object {
        val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
    }
}
