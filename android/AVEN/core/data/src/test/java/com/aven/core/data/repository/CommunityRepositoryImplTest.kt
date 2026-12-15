package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Community
import com.aven.core.network.supabase.SupabaseAuthException
import com.aven.core.network.supabase.SupabaseCommunity
import com.aven.core.network.supabase.SupabaseCommunityDataSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityRepositoryImplTest {

    private val dataSource = mockk<SupabaseCommunityDataSource>()

    @Test
    fun `getCommunities maps rows and visibility`() = runBlocking {
        coEvery { dataSource.getCommunities() } returns listOf(
            SupabaseCommunity("android_devs", "Android Devs", "All about Android", "PUBLIC"),
            SupabaseCommunity("secret_club", "Secret Club", null, "PRIVATE")
        )
        val repo = CommunityRepositoryImpl(dataSource)

        val result = repo.getCommunities().first { it is Resource.Success }

        val communities = (result as Resource.Success).data
        assertEquals(2, communities.size)
        assertEquals("android_devs", communities[0].id)
        assertEquals(false, communities[0].isPrivate)
        assertEquals(true, communities[1].isPrivate)
        assertEquals("", communities[1].description)
    }

    @Test
    fun `getCommunities failures become errors`() = runBlocking {
        coEvery { dataSource.getCommunities() } throws
            SupabaseAuthException(serverMessage = "boom", message = "boom")
        val repo = CommunityRepositoryImpl(dataSource)

        val result = repo.getCommunities().first { it is Resource.Error }

        assertTrue(result is Resource.Error)
    }

    @Test
    fun `join and leave delegate to datasource`() = runBlocking {
        coEvery { dataSource.joinCommunity("android_devs") } returns Unit
        coEvery { dataSource.leaveCommunity("android_devs") } returns Unit
        val repo = CommunityRepositoryImpl(dataSource)

        assertTrue(repo.joinCommunity("android_devs") is Resource.Success)
        assertTrue(repo.leaveCommunity("android_devs") is Resource.Success)
        coVerify { dataSource.joinCommunity("android_devs") }
        coVerify { dataSource.leaveCommunity("android_devs") }
    }

    @Test
    fun `create returns community with server slug`() = runBlocking {
        coEvery { dataSource.createCommunity("My Club", "android") } returns "my_club"
        val repo = CommunityRepositoryImpl(dataSource)

        val result = repo.createCommunity(
            Community(id = "", name = "My Club", description = "", interests = listOf("android"))
        )

        assertEquals("my_club", (result as Resource.Success).data.id)
    }
}
