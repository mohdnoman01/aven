package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.ProfileSuggestion
import com.aven.core.network.supabase.SupabaseInterestDataSource
import com.aven.core.network.supabase.SupabaseProfileSuggestion
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSuggestionRepositoryImplTest {

    private val dataSource = mockk<SupabaseInterestDataSource>()
    private val repository = ProfileSuggestionRepositoryImpl(dataSource)

    @Test
    fun `suggestions map remote rows to domain models`() = runTest {
        coEvery { dataSource.getProfileSuggestions(8) } returns listOf(
            SupabaseProfileSuggestion("u2", "tikhi_panipuri", null, 2)
        )

        val result = repository.getSuggestions()

        assertEquals(
            Resource.Success(listOf(ProfileSuggestion("u2", "tikhi_panipuri", null, 2))),
            result
        )
    }

    @Test
    fun `suggestion failures are mapped to app errors`() = runTest {
        coEvery { dataSource.getProfileSuggestions(8) } throws RuntimeException("boom")

        val result = repository.getSuggestions()

        assertTrue(result is Resource.Error)
    }
}
