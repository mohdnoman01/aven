package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Friend
import com.aven.core.model.FriendshipStatus
import com.aven.core.model.User
import com.aven.core.network.supabase.SupabaseFriend
import com.aven.core.network.supabase.SupabaseFriendDataSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendRepositoryImplTest {

    private val dataSource = mockk<SupabaseFriendDataSource>()
    private val repository = FriendRepositoryImpl(dataSource)

    @Test
    fun `get friends maps remote rows to domain friends`() = runTest {
        coEvery { dataSource.getFriends() } returns listOf(
            SupabaseFriend(
                id = "u2",
                username = "tikhi_panipuri",
                bio = "founder of aven",
                friendshipId = "f1",
                status = "ACCEPTED"
            )
        )

        val result = repository.getFriends().drop(1).first()

        assertEquals(
            Resource.Success(
                listOf(
                    Friend(
                        user = User("u2", "tikhi_panipuri", "", "founder of aven"),
                        friendshipId = "f1",
                        status = FriendshipStatus.ACCEPTED
                    )
                )
            ),
            result
        )
    }

    @Test
    fun `send friend request delegates to the data source`() = runTest {
        coEvery { dataSource.sendFriendRequest("u2") } returns Unit

        val result = repository.sendFriendRequest("u2")

        assertEquals(Resource.Success(Unit), result)
        coVerify(exactly = 1) { dataSource.sendFriendRequest("u2") }
    }

    @Test
    fun `create direct room returns the remote room id`() = runTest {
        coEvery { dataSource.createOrGetDirectRoom("u2") } returns "dm-1"

        val result = repository.createDirectRoom("u2")

        assertEquals(Resource.Success("dm-1"), result)
    }
}
