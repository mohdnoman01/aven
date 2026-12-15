package com.aven.feature.settings

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteAccountViewModelTest {

    private val authRepository = mockk<AuthRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `success marks deleted and clears deleting state`() = runTest {
        coEvery { authRepository.deleteAccount() } returns Resource.Success(Unit)
        val viewModel = DeleteAccountViewModel(authRepository)

        viewModel.delete()

        assertTrue(viewModel.uiState.deleted)
        assertFalse(viewModel.uiState.isDeleting)
        assertEquals(null, viewModel.uiState.error)
        coVerify(exactly = 1) { authRepository.deleteAccount() }
    }

    @Test
    fun `error shows message and resets deleting state`() = runTest {
        coEvery { authRepository.deleteAccount() } returns
            Resource.Error(AppError.AuthError("Something went wrong. Please try again."))
        val viewModel = DeleteAccountViewModel(authRepository)

        viewModel.delete()

        assertFalse(viewModel.uiState.deleted)
        assertFalse(viewModel.uiState.isDeleting)
        assertEquals("Something went wrong. Please try again.", viewModel.uiState.error)
    }

    @Test
    fun `second delete while first is running is ignored`() = runTest {
        coEvery { authRepository.deleteAccount() } returns Resource.Success(Unit)
        val viewModel = DeleteAccountViewModel(authRepository)

        viewModel.delete()
        viewModel.delete()

        coVerify(exactly = 1) { authRepository.deleteAccount() }
    }
}
