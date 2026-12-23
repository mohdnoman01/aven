package com.aven.feature.community

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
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
import com.aven.core.model.User
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityViewModelTest {

    private val getRoomsUseCase = mockk<GetRoomsUseCase>()
    private val getJoinedRoomsUseCase = mockk<GetJoinedRoomsUseCase>()
    private val joinRoomUseCase = mockk<JoinRoomUseCase>()
    private val createRoomUseCase = mockk<CreateRoomUseCase>()
    private val interestRepository = mockk<InterestRepository>()
    private val profileSuggestionRepository = mockk<ProfileSuggestionRepository>()
    private val roomAdminRepository = mockk<RoomAdminRepository>()
    private val authRepository = mockk<AuthRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { getRoomsUseCase() } returns flowOf(Resource.Success(emptyList()))
        every { getJoinedRoomsUseCase() } returns flowOf(Resource.Success(emptyList()))
        every { interestRepository.getAllInterests() } returns flowOf(Resource.Success(emptyList()))
        every { interestRepository.getMyInterestIds() } returns flowOf(Resource.Success(emptyList()))
        coEvery { profileSuggestionRepository.getSuggestions() } returns Resource.Success(emptyList())
        coEvery { roomAdminRepository.discoverRooms(any(), any(), any(), any(), any()) } returns Resource.Success(emptyList())
        every { authRepository.getCurrentUser() } returns flowOf(User("u1", "me", "me@aven.com"))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `rooms interests and suggestions from repositories are exposed`() = runTest {
        val room = Room("room-1", "design", "Design after hours", RoomType.TEXT)
        val interest = Interest("design", "Design", "")
        val suggestion = ProfileSuggestion("u2", "tikhi_panipuri", null, 2)
        every { getRoomsUseCase() } returns flowOf(Resource.Success(listOf(room)))
        every { interestRepository.getAllInterests() } returns flowOf(Resource.Success(listOf(interest)))
        every { interestRepository.getMyInterestIds() } returns flowOf(Resource.Success(listOf("design")))
        coEvery { profileSuggestionRepository.getSuggestions() } returns Resource.Success(listOf(suggestion))

        val viewModel = createViewModel()

        assertEquals(listOf(room), viewModel.uiState.rooms)
        assertEquals(listOf(interest), viewModel.uiState.interests)
        assertEquals(setOf("design"), viewModel.uiState.myInterestIds)
        assertEquals(listOf(suggestion), viewModel.uiState.suggestions)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `toggling an interest saves it and refreshes suggestions`() = runTest {
        coEvery { interestRepository.saveUserInterests(listOf("design")) } returns Resource.Success(Unit)
        val viewModel = createViewModel()

        viewModel.toggleInterest("design")
        advanceUntilIdle()

        assertEquals(setOf("design"), viewModel.uiState.myInterestIds)
        assertFalse(viewModel.uiState.savingInterests)
        coVerify(exactly = 1) { interestRepository.saveUserInterests(listOf("design")) }
        coVerify(exactly = 2) { profileSuggestionRepository.getSuggestions() }
    }

    @Test
    fun `failed interest save restores previous selection`() = runTest {
        every { interestRepository.getMyInterestIds() } returns flowOf(Resource.Success(listOf("design")))
        coEvery { interestRepository.saveUserInterests(emptyList()) } returns Resource.Error(
            AppError.UnknownError("Could not save interests.")
        )
        val viewModel = createViewModel()

        viewModel.clearInterests()
        advanceUntilIdle()

        assertEquals(setOf("design"), viewModel.uiState.myInterestIds)
        assertEquals("Could not save interests.", viewModel.uiState.interestsError)
        assertFalse(viewModel.uiState.savingInterests)
    }

    @Test
    fun `account change resets and reloads community state`() = runTest {
        val currentUser = MutableStateFlow<User?>(User("u1", "me", "me@aven.com"))
        every { authRepository.getCurrentUser() } returns currentUser
        createViewModel()
        advanceUntilIdle()

        currentUser.value = User("u2", "other", "other@aven.com")
        advanceUntilIdle()

        coVerify(exactly = 2) { profileSuggestionRepository.getSuggestions() }
    }

    @Test
    fun `joining a room calls back on success`() = runTest {
        val room = Room("room-1", "design", "Design after hours", RoomType.TEXT)
        coEvery { joinRoomUseCase("room-1") } returns Resource.Success(Unit)
        val viewModel = createViewModel()
        var joined = false

        viewModel.joinRoom(room) { joined = true }
        advanceUntilIdle()

        assertTrue(joined)
        assertEquals(null, viewModel.uiState.joiningRoomId)
        assertTrue("room-1" in viewModel.uiState.joinedRoomIds)
    }

    @Test
    fun `already joined room opens without rejoining`() = runTest {
        val room = Room("room-1", "design", "Design after hours", RoomType.TEXT)
        every { getJoinedRoomsUseCase() } returns flowOf(Resource.Success(listOf(room)))
        val viewModel = createViewModel()
        var opened = false

        viewModel.joinRoom(room) { opened = true }
        advanceUntilIdle()

        assertTrue(opened)
        coVerify(exactly = 0) { joinRoomUseCase(any()) }
    }

    @Test
    fun `creating a room calls back with the new room`() = runTest {
        coEvery {
            roomAdminRepository.createRoomV2("After hours", "design", null, listOf("a", "b", "c"), null)
        } returns Resource.Success("room-2")
        val viewModel = createViewModel()
        viewModel.showCreateRoom()
        viewModel.onCreateRoomNameChange("After hours")
        viewModel.onCreateRoomCommunityChange("design")
        viewModel.onCreateRoomTypeChange(RoomType.CALL)
        listOf("a", "b", "c").forEach(viewModel::toggleCreateRoomInterest)
        var createdId: String? = null
        var createdName: String? = null

        viewModel.createRoom { id, name ->
            createdId = id
            createdName = name
        }
        advanceUntilIdle()

        assertEquals("room-2", createdId)
        assertEquals("After hours", createdName)
        assertFalse(viewModel.uiState.creatingRoom)
        assertFalse(viewModel.uiState.createRoomExpanded)
        coVerify(exactly = 1) {
            roomAdminRepository.createRoomV2("After hours", "design", null, listOf("a", "b", "c"), null)
        }
    }

    @Test
    fun `failed room creation keeps the form open with an error`() = runTest {
        coEvery {
            roomAdminRepository.createRoomV2("After hours", "design", null, listOf("a", "b", "c"), null)
        } returns Resource.Error(
            AppError.UnknownError("Could not create room.")
        )
        val viewModel = createViewModel()
        viewModel.showCreateRoom()
        viewModel.onCreateRoomNameChange("After hours")
        viewModel.onCreateRoomCommunityChange("design")
        listOf("a", "b", "c").forEach(viewModel::toggleCreateRoomInterest)

        viewModel.createRoom { _, _ -> }
        advanceUntilIdle()

        assertEquals("Could not create room.", viewModel.uiState.createRoomError)
        assertFalse(viewModel.uiState.creatingRoom)
        assertTrue(viewModel.uiState.createRoomExpanded)
    }

    private fun createViewModel() = CommunityViewModel(
        getRoomsUseCase,
        getJoinedRoomsUseCase,
        joinRoomUseCase,
        createRoomUseCase,
        interestRepository,
        profileSuggestionRepository,
        roomAdminRepository,
        authRepository
    )
}
