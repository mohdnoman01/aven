package com.aven.feature.community

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.DiscoverRoomItem
import com.aven.core.domain.repository.DiscoverRoomsParams
import com.aven.core.domain.repository.InterestRepository
import com.aven.core.domain.repository.ProfileSuggestionRepository
import com.aven.core.domain.repository.RoomAdminRepository
import com.aven.core.domain.usecase.room.CreateRoomUseCase
import com.aven.core.domain.usecase.room.GetJoinedRoomsUseCase
import com.aven.core.domain.usecase.room.GetRoomsUseCase
import com.aven.core.domain.usecase.room.JoinRoomUseCase
import com.aven.core.model.Interest
import com.aven.core.model.ProfileSuggestion
import com.aven.core.model.Room
import com.aven.core.model.RoomType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class CommunityUiState(
    val rooms: List<Room> = emptyList(),
    val discoveredRooms: List<com.aven.core.model.DiscoverRoom> = emptyList(),
    val isLoadingDiscover: Boolean = false,
    val discoverError: String? = null,
    val discoverPage: Int = 0,
    val selectedTag: String? = null,
    val roomSummary: com.aven.core.model.RoomSummary? = null,
    val isLoadingSummary: Boolean = false,
    val summaryError: String? = null,
    val joinedRoomIds: Set<String> = emptySet(),
    val interests: List<Interest> = emptyList(),
    val myInterestIds: Set<String> = emptySet(),
    val suggestions: List<ProfileSuggestion> = emptyList(),
    val isLoading: Boolean = true,
    val roomsError: String? = null,
    val interestsError: String? = null,
    val suggestionsError: String? = null,
    val savingInterests: Boolean = false,
    val joiningRoomId: String? = null,
    val createRoomExpanded: Boolean = false,
    val createRoomName: String = "",
    val createRoomDescription: String = "",
    val createRoomTagsText: String = "",
    val createRoomInterestIds: List<String> = emptyList(),
    val interestCatalog: List<com.aven.core.domain.repository.InterestCatalogEntry> = emptyList(),
    val createRoomRules: String = "",
    val createRoomCommunityId: String? = null,
    val createRoomType: RoomType = RoomType.TEXT,
    val creatingRoom: Boolean = false,
    val createRoomError: String? = null
)

@HiltViewModel
class CommunityViewModel @Inject constructor(
    private val getRoomsUseCase: GetRoomsUseCase,
    private val getJoinedRoomsUseCase: GetJoinedRoomsUseCase,
    private val joinRoomUseCase: JoinRoomUseCase,
    private val createRoomUseCase: CreateRoomUseCase,
    private val interestRepository: InterestRepository,
    private val profileSuggestionRepository: ProfileSuggestionRepository,
    private val roomAdminRepository: RoomAdminRepository,
    authRepository: AuthRepository
) : ViewModel() {

    var uiState by mutableStateOf(CommunityUiState())
        private set

    private var loadedUserId: String? = null
    private var hasLoaded = false
    private var joinedRoomsJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.getCurrentUser().collect { user ->
                if (!hasLoaded || loadedUserId != user?.id) {
                    hasLoaded = true
                    loadedUserId = user?.id
                    uiState = CommunityUiState()
                    load()
                }
            }
        }
    }

    fun load() {
        joinedRoomsJob?.cancel()
        joinedRoomsJob = viewModelScope.launch {
            getJoinedRoomsUseCase().collect { result ->
                if (result is Resource.Success) uiState = uiState.copy(joinedRoomIds = result.data.map { it.id }.toSet())
            }
        }
        viewModelScope.launch {
            getRoomsUseCase().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(
                        rooms = result.data,
                        isLoading = false,
                        roomsError = null
                    )
                    is Resource.Error -> uiState.copy(isLoading = false, roomsError = result.error.message)
                    Resource.Loading -> uiState.copy(isLoading = true, roomsError = null)
                }
            }
        }
        viewModelScope.launch {
            interestRepository.getAllInterests().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(
                        interests = result.data,
                        interestsError = null
                    )
                    is Resource.Error -> uiState.copy(interestsError = result.error.message)
                    Resource.Loading -> uiState
                }
            }
        }
        viewModelScope.launch {
            interestRepository.getMyInterestIds().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(
                        myInterestIds = result.data.toSet(),
                        interestsError = null
                    )
                    is Resource.Error -> uiState.copy(interestsError = result.error.message)
                    Resource.Loading -> uiState
                }
            }
        }
        loadSuggestions()
    }

    fun toggleInterest(interestId: String) {
        val next = if (interestId in uiState.myInterestIds) {
            uiState.myInterestIds - interestId
        } else {
            uiState.myInterestIds + interestId
        }
        saveInterests(next)
    }

    fun clearInterests() {
        if (uiState.myInterestIds.isEmpty()) return
        saveInterests(emptySet())
    }

    fun joinRoom(room: Room, onJoined: () -> Unit) {
        if (room.id in uiState.joinedRoomIds) { onJoined(); return }
        if (uiState.joiningRoomId != null) return
        uiState = uiState.copy(joiningRoomId = room.id, roomsError = null)
        viewModelScope.launch {
            when (val result = joinRoomUseCase(room.id)) {
                is Resource.Success -> {
                    uiState = uiState.copy(joiningRoomId = null, joinedRoomIds = uiState.joinedRoomIds + room.id)
                    onJoined()
                }
                is Resource.Error -> uiState = uiState.copy(
                    joiningRoomId = null,
                    roomsError = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    fun showCreateRoom() {
        uiState = uiState.copy(
            createRoomExpanded = true,
            createRoomError = null,
            createRoomCommunityId = uiState.createRoomCommunityId ?: uiState.myInterestIds.firstOrNull(),
            createRoomType = uiState.createRoomType
        )
    }

    fun dismissCreateRoom() {
        if (uiState.creatingRoom) return
        uiState = uiState.copy(createRoomExpanded = false)
    }

    fun onCreateRoomNameChange(name: String) {
        uiState = uiState.copy(createRoomName = name, createRoomError = null)
    }

    fun onCreateRoomDescriptionChange(value: String) {
        uiState = uiState.copy(createRoomDescription = value.take(280), createRoomError = null)
    }

    fun onCreateRoomTagsChange(value: String) {
        uiState = uiState.copy(createRoomTagsText = value, createRoomError = null)
    }

    fun toggleCreateRoomInterest(interestId: String) {
        val current = uiState.createRoomInterestIds
        val next = if (interestId in current) {
            current - interestId
        } else if (current.size >= 3) {
            current
        } else {
            current + interestId
        }
        uiState = uiState.copy(createRoomInterestIds = next, createRoomError = null)
    }

    fun loadInterestCatalog() {
        viewModelScope.launch {
            val result = roomAdminRepository.listInterestCatalog()
            if (result is Resource.Success) {
                uiState = uiState.copy(interestCatalog = result.data)
            }
        }
    }

    fun onCreateRoomRulesChange(value: String) {
        uiState = uiState.copy(createRoomRules = value.take(600), createRoomError = null)
    }

    fun loadRoomSummary(roomId: String) {
        viewModelScope.launch {
            uiState = uiState.copy(isLoadingSummary = true, summaryError = null)
            when (val result = roomAdminRepository.getRoomSummary(roomId)) {
                is Resource.Success -> uiState = uiState.copy(
                    roomSummary = result.data,
                    isLoadingSummary = false,
                    summaryError = null
                )
                is Resource.Error -> uiState = uiState.copy(
                    isLoadingSummary = false,
                    summaryError = result.error.message
                )
                Resource.Loading -> uiState = uiState.copy(isLoadingSummary = true)
            }
        }
    }

    fun dismissRoomSummary() {
        uiState = uiState.copy(roomSummary = null, summaryError = null, isLoadingSummary = false)
    }

    fun joinDiscoveredRoom(room: com.aven.core.model.DiscoverRoom, onJoined: () -> Unit) {
        if (uiState.joiningRoomId != null) return
        if (room.joined) {
            onJoined()
            return
        }
        uiState = uiState.copy(joiningRoomId = room.id, discoverError = null)
        viewModelScope.launch {
            when (val result = joinRoomUseCase(room.id)) {
                is Resource.Success -> {
                    uiState = uiState.copy(
                        joiningRoomId = null,
                        discoveredRooms = uiState.discoveredRooms.map {
                            if (it.id == room.id) it.copy(joined = true) else it
                        },
                        joinedRoomIds = uiState.joinedRoomIds + room.id
                    )
                    onJoined()
                }
                is Resource.Error -> uiState = uiState.copy(
                    joiningRoomId = null,
                    discoverError = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    fun loadDiscover(append: Boolean = false, tag: String? = uiState.selectedTag) {
        val page = if (append) uiState.discoverPage + 1 else 0
        val offset = page * 20
        if (offset > 100 || uiState.isLoadingDiscover) return
        viewModelScope.launch {
            uiState = uiState.copy(isLoadingDiscover = true, discoverError = null, selectedTag = tag)
            val interest = uiState.myInterestIds.firstOrNull()
            when (val result = roomAdminRepository.discoverRooms(
                tag = tag, interest = interest, limit = 20, offset = offset
            )) {
                is Resource.Success -> uiState = uiState.copy(
                    discoveredRooms = if (append) uiState.discoveredRooms + result.data else result.data,
                    discoverPage = page,
                    isLoadingDiscover = false,
                    discoverError = null
                )
                is Resource.Error -> uiState = uiState.copy(
                    isLoadingDiscover = false,
                    discoverError = result.error.message
                )
                Resource.Loading -> uiState = uiState.copy(isLoadingDiscover = true)
            }
        }
    }

    fun onTagSelected(tag: String?) {
        uiState = uiState.copy(selectedTag = tag, discoveredRooms = emptyList(), discoverPage = 0)
        loadDiscover(append = false, tag = tag)
    }

    fun onCreateRoomCommunityChange(communityId: String) {
        uiState = uiState.copy(createRoomCommunityId = communityId, createRoomError = null)
    }

    fun onCreateRoomTypeChange(roomType: RoomType) {
        uiState = uiState.copy(createRoomType = roomType, createRoomError = null)
    }

    fun createRoom(onCreated: (String, String) -> Unit) {
        if (uiState.creatingRoom) return
        val communityId = uiState.createRoomCommunityId
        if (communityId == null) {
            uiState = uiState.copy(createRoomError = "Choose an interest for this room.")
            return
        }
        val name = uiState.createRoomName.trim()
        if (name.length !in 3..40) {
            uiState = uiState.copy(createRoomError = "Use a room name between 3 and 40 characters.")
            return
        }
        if (uiState.createRoomInterestIds.size != 3) {
            uiState = uiState.copy(createRoomError = "Choose exactly 3 interests for this room.")
            return
        }
        uiState = uiState.copy(creatingRoom = true, createRoomError = null)
        viewModelScope.launch {
            when (val result = roomAdminRepository.createRoomV2(
                name = name,
                communityId = communityId,
                description = uiState.createRoomDescription.trim().takeIf { it.isNotBlank() },
                interestIds = uiState.createRoomInterestIds,
                rules = uiState.createRoomRules.trim().takeIf { it.isNotBlank() }
            )) {
                is Resource.Success -> {
                    uiState = uiState.copy(
                        creatingRoom = false,
                        createRoomExpanded = false,
                        createRoomName = "",
                        createRoomDescription = "",
                        createRoomTagsText = "",
                        createRoomRules = "",
                        createRoomCommunityId = null,
                        roomsError = null
                    )
                    refreshRooms()
                    loadDiscover()
                    onCreated(result.data, name.trim())
                }
                is Resource.Error -> uiState = uiState.copy(
                    creatingRoom = false,
                    createRoomError = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    private fun refreshRooms() {
        viewModelScope.launch {
            getRoomsUseCase().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(rooms = result.data, roomsError = null)
                    is Resource.Error -> uiState.copy(roomsError = result.error.message)
                    Resource.Loading -> uiState
                }
            }
        }
    }

    private fun saveInterests(interestIds: Set<String>) {
        if (uiState.savingInterests) return
        val previous = uiState.myInterestIds
        uiState = uiState.copy(
            myInterestIds = interestIds,
            savingInterests = true,
            interestsError = null
        )
        viewModelScope.launch {
            when (val result = interestRepository.saveUserInterests(interestIds.toList())) {
                is Resource.Success -> {
                    uiState = uiState.copy(savingInterests = false)
                    loadSuggestions()
                }
                is Resource.Error -> uiState = uiState.copy(
                    myInterestIds = previous,
                    savingInterests = false,
                    interestsError = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    private fun loadSuggestions() {
        viewModelScope.launch {
            when (val result = profileSuggestionRepository.getSuggestions()) {
                is Resource.Success -> uiState = uiState.copy(
                    suggestions = result.data,
                    suggestionsError = null
                )
                is Resource.Error -> uiState = uiState.copy(suggestionsError = result.error.message)
                Resource.Loading -> Unit
            }
        }
    }
}
