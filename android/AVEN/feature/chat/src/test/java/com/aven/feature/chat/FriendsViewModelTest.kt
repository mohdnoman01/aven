package com.aven.feature.chat

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.domain.repository.FriendRepository
import com.aven.core.model.Friend
import com.aven.core.model.FriendshipStatus
import com.aven.core.model.User
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModelTest {

    private val repository = mockk<FriendRepository>()
    private val followRepository = mockk<FollowRepository>()
    private val authRepository = mockk<AuthRepository>()
    private val friend = Friend(
        user = User("u2", "tikhi_panipuri", ""),
        friendshipId = "f1",
        status = FriendshipStatus.ACCEPTED
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { authRepository.getCurrentUser() } returns flowOf(User("u1", "me", ""))
        every { repository.getFriends() } returns flowOf(Resource.Success(listOf(friend)))
        every { repository.getIncomingRequests() } returns flowOf(Resource.Success(emptyList()))
        every { repository.getOutgoingRequests() } returns flowOf(Resource.Success(emptyList()))
        coEvery { followRepository.getFollowingIds() } returns Resource.Success(emptySet())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `start chat opens the direct room with the friend username`() = runTest {
        coEvery { repository.createDirectRoom("u2") } returns Resource.Success("dm-1")
        val viewModel = FriendsViewModel(repository, followRepository, authRepository)
        var opened: Pair<String, String>? = null

        viewModel.startChat(friend) { roomId, name -> opened = roomId to name }
        advanceUntilIdle()

        assertEquals("dm-1" to "tikhi_panipuri", opened)
    }

    @Test
    fun `failed friend request keeps the error on screen`() = runTest {
        coEvery { repository.sendFriendRequest("u2") } returns Resource.Error(AppError.NetworkError())
        val viewModel = FriendsViewModel(repository, followRepository, authRepository)

        viewModel.sendRequest(friend)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.actionError != null)
    }

    @Test
    fun `account change reloads friend state`() = runTest {
        val auth = MutableSharedFlow<User?>(replay = 1)
        val otherFriend = Friend(user = User("u3", "other_user", ""))
        every { authRepository.getCurrentUser() } returns auth
        every { repository.getFriends() } returnsMany listOf(
            flowOf(Resource.Success(listOf(friend))),
            flowOf(Resource.Success(listOf(otherFriend)))
        )
        val viewModel = FriendsViewModel(repository, followRepository, authRepository)

        auth.emit(User("u1", "me", ""))
        advanceUntilIdle()
        assertEquals(listOf(friend), viewModel.uiState.friends)

        auth.emit(User("u9", "other", ""))
        advanceUntilIdle()
        assertEquals(listOf(otherFriend), viewModel.uiState.friends)
    }
}
