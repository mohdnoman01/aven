package com.aven.feature.community

import com.aven.core.common.result.Resource
import com.aven.core.domain.usecase.room.GetRoomsUseCase
import com.aven.core.domain.usecase.room.JoinRoomUseCase
import com.aven.core.model.Room
import com.aven.core.model.RoomType
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class CommunityViewModelTest {

    private val getRoomsUseCase = mockk<GetRoomsUseCase>()
    private val joinRoomUseCase = mockk<JoinRoomUseCase>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `rooms from the use case are exposed to the screen`() = runTest {
        val room = Room("room-1", "community-1", "General", RoomType.TEXT)
        every { getRoomsUseCase() } returns flowOf(Resource.Success(listOf(room)))

        val viewModel = CommunityViewModel(getRoomsUseCase, joinRoomUseCase)

        assertEquals(listOf(room), viewModel.uiState.rooms)
        assertEquals(false, viewModel.uiState.isLoading)
    }

    @Test
    fun `joining a room calls back on success`() = runTest {
        every { getRoomsUseCase() } returns flowOf(Resource.Loading)
        coEvery { joinRoomUseCase("room-1") } returns Resource.Success(Unit)
        val viewModel = CommunityViewModel(getRoomsUseCase, joinRoomUseCase)
        var joined = false

        viewModel.joinRoom("room-1") { joined = true }
        advanceUntilIdle()

        assertTrue(joined)
        assertEquals(null, viewModel.uiState.joiningRoomId)
    }
}
