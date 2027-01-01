package com.aven.feature.home

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.CommunityDiscussionRepository
import com.aven.core.domain.repository.StoryRepository
import com.aven.core.domain.usecase.room.GetJoinedRoomsUseCase
import com.aven.core.model.CommunityPost
import com.aven.core.model.Room
import com.aven.core.model.Story
import com.aven.core.network.update.AppUpdateChecker
import com.aven.core.network.update.LatestFetch
import com.aven.core.network.update.LatestRelease
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeUiState(
    val rooms: List<Room> = emptyList(),
    val stories: List<Story> = emptyList(),
    val recentPosts: List<CommunityPost> = emptyList(),
    val isLoading: Boolean = true,
    val storiesLoading: Boolean = true,
    val error: String? = null,
    /** Set when a newer release exists and this version was not dismissed. */
    val updateAvailable: LatestRelease? = null
) {
    val myStory: Story? get() = stories.firstOrNull { it.isMine }
    val friendStories: List<Story> get() = stories.filter { !it.isMine }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getJoinedRoomsUseCase: GetJoinedRoomsUseCase,
    private val storyRepository: StoryRepository,
    private val discussionRepository: CommunityDiscussionRepository,
    private val app: Application
) : ViewModel() {

    var uiState by mutableStateOf(HomeUiState())
        private set

    init {
        loadRooms()
        loadStories()
        loadRecentPosts()
        checkForUpdate()
    }

    /**
     * One silent check per Home session: if a newer release exists and the
     * user has not dismissed that exact version, surface the popup. Any
     * failure (offline, rate-limited) stays silent — Home must never be
     * blocked by an update check.
     */
    fun checkForUpdate() {
        viewModelScope.launch {
            val current = runCatching {
                app.packageManager.getPackageInfo(app.packageName, 0).versionName
            }.getOrNull().orEmpty()
            if (current.isBlank()) return@launch
            val result = withContext(Dispatchers.IO) { AppUpdateChecker.fetchLatest() }
            if (result is LatestFetch.Found && AppUpdateChecker.isNewer(result.release.tag, current)) {
                val dismissed = app.getSharedPreferences(PREFS_UPDATES, 0)
                    .getString(KEY_DISMISSED_VERSION, null)
                if (dismissed != result.release.tag) {
                    uiState = uiState.copy(updateAvailable = result.release)
                }
            }
        }
    }

    /** "Later": hide the popup until a NEWER version than this one exists. */
    fun dismissUpdate() {
        uiState.updateAvailable?.let { release ->
            app.getSharedPreferences(PREFS_UPDATES, 0).edit()
                .putString(KEY_DISMISSED_VERSION, release.tag)
                .apply()
        }
        uiState = uiState.copy(updateAvailable = null)
    }

    fun loadRooms() {
        viewModelScope.launch {
            getJoinedRoomsUseCase().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(
                        rooms = result.data,
                        isLoading = false,
                        error = null
                    )
                    is Resource.Error -> uiState.copy(isLoading = false, error = result.error.message)
                    Resource.Loading -> uiState.copy(isLoading = true, error = null)
                }
            }
        }
    }

    fun loadStories() {
        viewModelScope.launch {
            uiState = uiState.copy(storiesLoading = true)
            when (val result = storyRepository.getActiveStories()) {
                is Resource.Success -> uiState = uiState.copy(
                    stories = result.data,
                    storiesLoading = false
                )
                is Resource.Error -> uiState = uiState.copy(
                    stories = emptyList(),
                    storiesLoading = false
                )
                Resource.Loading -> uiState = uiState.copy(storiesLoading = true)
            }
        }
    }

    private fun loadRecentPosts() {
        viewModelScope.launch {
            val communities = when (val r = discussionRepository.getJoinedCommunities()) {
                is Resource.Success -> r.data
                else -> emptyList()
            }
            if (communities.isEmpty()) {
                uiState = uiState.copy(recentPosts = emptyList())
                return@launch
            }
            val first = communities.first()
            when (val result = discussionRepository.getPosts(first.id, limit = 3)) {
                is Resource.Success -> uiState = uiState.copy(recentPosts = result.data)
                else -> uiState = uiState.copy(recentPosts = emptyList())
            }
        }
    }

    fun markStoryViewed(storyId: String) {
        viewModelScope.launch { storyRepository.markViewed(storyId) }
    }

    fun deleteStory(storyId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            storyRepository.deleteStory(storyId)
            loadStories()
            onDone()
        }
    }

    /** Compress a picked photo (<=1080px JPEG) and publish it as a story. */
    fun publishStory(jpegBytes: ByteArray, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = storyRepository.createStory(jpegBytes) is Resource.Success
            if (ok) loadStories()
            onDone(ok)
        }
    }

    private companion object {
        const val PREFS_UPDATES = "aven_updates"
        const val KEY_DISMISSED_VERSION = "dismissed_version"
    }
}
