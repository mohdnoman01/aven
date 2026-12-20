package com.aven.feature.profile

import androidx.lifecycle.SavedStateHandle
import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.domain.repository.FriendRepository
import com.aven.core.domain.repository.ProfileRepository
import com.aven.core.domain.repository.SafetyRepository
import com.aven.core.model.PublicProfile
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PublicProfileViewModelTest {

    private val profileRepository = mockk<ProfileRepository>()
    private val followRepository = mockk<FollowRepository>()
    private val friendRepository = mockk<FriendRepository>()
    private val safetyRepository = mockk<SafetyRepository>()

    private val base = PublicProfile(
        id = "u2",
        username = "other",
        displayName = "Other",
        friendshipState = "none",
        followState = "none"
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { followRepository.follow(any()) } returns Resource.Success(Unit)
        coEvery { followRepository.unfollow(any()) } returns Resource.Success(Unit)
        coEvery { friendRepository.sendFriendRequest(any()) } returns Resource.Success(Unit)
        coEvery { friendRepository.acceptFriendRequest(any()) } returns Resource.Success(Unit)
        coEvery { friendRepository.declineFriendRequest(any()) } returns Resource.Success(Unit)
        coEvery { friendRepository.createDirectRoom(any()) } returns Resource.Success("room-1")
        coEvery { safetyRepository.blockUser(any()) } returns Resource.Success(Unit)
        coEvery { safetyRepository.reportContent(any(), any(), any(), any()) } returns Resource.Success(Unit)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(profile: PublicProfile?): PublicProfileViewModel {
        coEvery { profileRepository.getPublicProfile("u2") } returns Resource.Success(profile)
        return PublicProfileViewModel(
            profileRepository = profileRepository,
            followRepository = followRepository,
            friendRepository = friendRepository,
            safetyRepository = safetyRepository,
            savedStateHandle = SavedStateHandle(mapOf("userId" to "u2"))
        )
    }

    @Test
    fun `loads profile by nav arg`() = runTest {
        val vm = viewModel(base)

        assertEquals(base, vm.uiState.profile)
        assertTrue(!vm.uiState.isLoading)
    }

    @Test
    fun `missing profile stays null without error`() = runTest {
        val vm = viewModel(null)

        assertNull(vm.uiState.profile)
        assertNull(vm.uiState.error)
    }

    @Test
    fun `follow click follows and reloads`() = runTest {
        val vm = viewModel(base)

        vm.onFollowClick()

        coVerify { followRepository.follow("u2") }
        coVerify(atLeast = 2) { profileRepository.getPublicProfile("u2") }
    }

    @Test
    fun `following click unfollows`() = runTest {
        val vm = viewModel(base.copy(followState = "following"))

        vm.onFollowClick()

        coVerify { followRepository.unfollow("u2") }
    }

    @Test
    fun `friend click sends request when none`() = runTest {
        val vm = viewModel(base)

        vm.onFriendClick()

        coVerify { friendRepository.sendFriendRequest("u2") }
    }

    @Test
    fun `incoming pending accept uses friendship id`() = runTest {
        val vm = viewModel(
            base.copy(friendshipState = "incoming_pending", friendshipId = "f9")
        )

        vm.onFriendClick()

        coVerify { friendRepository.acceptFriendRequest("f9") }
    }

    @Test
    fun `message click opens chat room`() = runTest {
        val vm = viewModel(base.copy(friendshipState = "accepted"))

        vm.onMessageClick()

        assertEquals("room-1", vm.uiState.openChatRoomId)
        vm.consumeChatEvent()
        assertNull(vm.uiState.openChatRoomId)
    }

    @Test
    fun `load error surfaces friendly message`() = runTest {
        coEvery { profileRepository.getPublicProfile("u2") } returns
            Resource.Error(AppError.AuthError("Something went wrong. Please try again."))
        val vm = PublicProfileViewModel(
            profileRepository = profileRepository,
            followRepository = followRepository,
            friendRepository = friendRepository,
            safetyRepository = safetyRepository,
            savedStateHandle = SavedStateHandle(mapOf("userId" to "u2"))
        )

        assertEquals("Something went wrong. Please try again.", vm.uiState.error)
    }
}
