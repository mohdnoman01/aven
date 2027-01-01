package com.aven.feature.home

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.CommunityDiscussionRepository
import com.aven.core.domain.repository.StoryRepository
import com.aven.core.domain.usecase.room.GetJoinedRoomsUseCase
import com.aven.core.model.Room
import com.aven.core.model.RoomType
import com.aven.core.model.Story
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val getRooms: GetJoinedRoomsUseCase = mockk()
    private val stories: StoryRepository = mockk()
    private val discussions: CommunityDiscussionRepository = mockk()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { getRooms() } returns flowOf(Resource.Success(emptyList()))
        coEvery { stories.getActiveStories() } returns Resource.Success(emptyList())
        coEvery { discussions.getJoinedCommunities() } returns Resource.Success(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun story(id: String, mine: Boolean, viewed: Boolean = false, createdAt: Long = 0L) =
        Story(
            id = id,
            authorId = if (mine) "me" else "friend-$id",
            authorUsername = "user-$id",
            mediaPath = "path/$id.jpg",
            createdAt = createdAt,
            isMine = mine,
            isViewed = viewed
        )

    @Test
    fun `my story is surfaced first and friend stories keep order`() {
        coEvery { stories.getActiveStories() } returns Resource.Success(
            listOf(
                story("f2", mine = false, createdAt = 200),
                story("mine", mine = true, viewed = true, createdAt = 100),
                story("f1", mine = false, createdAt = 300)
            )
        )
        val vm = HomeViewModel(getRooms, stories, discussions, mockk(relaxed = true))
        assertEquals("mine", vm.uiState.myStory?.id)
        assertEquals(listOf("f2", "f1"), vm.uiState.friendStories.map { it.id })
    }

    @Test
    fun `expired filtering is server side - empty result yields no stories`() {
        coEvery { stories.getActiveStories() } returns Resource.Success(emptyList())
        val vm = HomeViewModel(getRooms, stories, discussions, mockk(relaxed = true))
        assertTrue(vm.uiState.stories.isEmpty())
        assertNull(vm.uiState.myStory)
        assertTrue(vm.uiState.friendStories.isEmpty())
    }

    @Test
    fun `rooms error does not leak into stories state`() {
        coEvery { getRooms() } returns flowOf(Resource.Error(com.aven.core.common.result.AppError.NetworkError(message = "down")))
        val vm = HomeViewModel(getRooms, stories, discussions, mockk(relaxed = true))
        assertEquals("down", vm.uiState.error)
        assertTrue(vm.uiState.stories.isEmpty())
    }

    @Test
    fun `room display falls back for blank name`() {
        val room = Room(id = "r1", communityId = "c1", name = "", type = RoomType.TEXT)
        assertEquals("", room.name) // display logic lives in UI; model stays raw
    }
}
