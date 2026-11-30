package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Interest
import com.aven.core.network.supabase.SupabaseInterest
import com.aven.core.network.supabase.SupabaseInterestDataSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InterestRepositoryImplTest {

    private val dataSource = mockk<SupabaseInterestDataSource>()
    private val repository = InterestRepositoryImpl(dataSource)

    @Test
    fun `get interests maps remote rows to domain interests`() = runTest {
        coEvery { dataSource.getInterests() } returns listOf(
            SupabaseInterest("design", "Design")
        )

        val result = repository.getAllInterests().drop(1).first()

        assertEquals(
            Resource.Success(listOf(Interest("design", "Design", ""))),
            result
        )
    }

    @Test
    fun `save interests delegates to the data source`() = runTest {
        coEvery { dataSource.setMyInterests(listOf("design")) } returns Unit

        val result = repository.saveUserInterests(listOf("design"))

        assertEquals(Resource.Success(Unit), result)
        coVerify(exactly = 1) { dataSource.setMyInterests(listOf("design")) }
    }

    @Test
    fun `interest failures are mapped to app errors`() = runTest {
        coEvery { dataSource.getMyInterestIds() } throws RuntimeException("boom")

        val result = repository.getMyInterestIds().drop(1).first()

        assertTrue(result is Resource.Error)
    }
}
