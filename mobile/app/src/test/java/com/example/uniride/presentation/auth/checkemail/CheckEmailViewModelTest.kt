package com.example.uniride.presentation.auth.checkemail

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.usecase.auth.ResendActivationUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.fake.FakeAccountRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CheckEmailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        repo: FakeAccountRepository,
        email: String = "jperez@uade.edu.ar",
        resendOnOpen: Boolean = false,
        online: Boolean = true,
        savedState: SavedStateHandle = SavedStateHandle(
            mapOf(
                CheckEmailViewModel.EMAIL_KEY to email,
                CheckEmailViewModel.RESEND_ON_OPEN_KEY to resendOnOpen,
            ),
        ),
    ) = CheckEmailViewModel(
        savedStateHandle = savedState,
        resendActivationUseCase = ResendActivationUseCase(repo),
        observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(online)),
    )

    @Test
    fun `al abrir tras registrarse no reenvia y arranca la cuenta regresiva en 60`() = runTest {
        val repo = FakeAccountRepository()
        val vm = createViewModel(repo)

        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(0, repo.resendCalls)
        assertEquals(60, vm.uiState.value.resendSecondsLeft)
        assertEquals("jperez@uade.edu.ar", vm.uiState.value.email)
        collector.cancel()
    }

    @Test
    fun `la cuenta regresiva baja de a un segundo y a los 60 se habilita reenviar`() = runTest {
        val repo = FakeAccountRepository()
        val vm = createViewModel(repo)
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        // Before the wait is over the tap is ignored
        vm.onAction(CheckEmailAction.ResendActivation)
        assertEquals(0, repo.resendCalls)

        mainDispatcherRule.testDispatcher.scheduler.advanceTimeBy(1_000)
        mainDispatcherRule.testDispatcher.scheduler.runCurrent()
        assertEquals(59, vm.uiState.value.resendSecondsLeft)

        mainDispatcherRule.testDispatcher.scheduler.advanceTimeBy(59_000)
        mainDispatcherRule.testDispatcher.scheduler.runCurrent()
        assertEquals(0, vm.uiState.value.resendSecondsLeft)

        vm.effects.test {
            vm.onAction(CheckEmailAction.ResendActivation)
            assertEquals(CheckEmailEffect.LinkResent, awaitItem())
        }
        assertEquals("jperez@uade.edu.ar", repo.lastResendEmail)
        assertEquals(1, repo.resendCalls)
        assertEquals(60, vm.uiState.value.resendSecondsLeft)
        collector.cancel()
    }

    @Test
    fun `con resendOnOpen reenvia el correo al abrirse y arranca la cuenta regresiva`() = runTest {
        val repo = FakeAccountRepository()
        val vm = createViewModel(repo, resendOnOpen = true)

        vm.effects.test {
            assertEquals(CheckEmailEffect.LinkResent, awaitItem())
        }
        assertEquals("jperez@uade.edu.ar", repo.lastResendEmail)
        assertEquals(1, repo.resendCalls)
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(60, vm.uiState.value.resendSecondsLeft)
        collector.cancel()
    }

    @Test
    fun `no vuelve a reenviar al abrirse si se recrea el ViewModel`() = runTest {
        val repo = FakeAccountRepository()
        val savedState = SavedStateHandle(
            mapOf(
                CheckEmailViewModel.EMAIL_KEY to "jperez@uade.edu.ar",
                CheckEmailViewModel.RESEND_ON_OPEN_KEY to true,
            ),
        )

        createViewModel(repo, savedState = savedState)
        createViewModel(repo, savedState = savedState)

        assertEquals(1, repo.resendCalls)
    }

    @Test
    fun `sin resendOnOpen nunca reenvia por su cuenta`() = runTest {
        val repo = FakeAccountRepository()
        createViewModel(repo, resendOnOpen = false)

        assertNull(repo.lastResendEmail)
    }

    @Test
    fun `rechaza reenvio con correo fuera de dominio UADE`() = runTest {
        val repo = FakeAccountRepository()
        val vm = createViewModel(repo, email = "alumno@gmail.com", resendOnOpen = true)

        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(R.string.auth_error_email_domain, vm.uiState.value.errorMessageRes)
        assertNull(repo.lastResendEmail)
        collector.cancel()
    }

    @Test
    fun `muestra error de red si falla el reenvio y deja reintentar sin esperar`() = runTest {
        val repo = FakeAccountRepository().apply {
            resendResult = AppResult.Failure(DataError.NO_CONNECTION)
        }
        val vm = createViewModel(repo, resendOnOpen = true, online = false)

        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val state = vm.uiState.value
        assertEquals(R.string.common_error_no_connection, state.errorMessageRes)
        assertTrue(state.isOffline)
        assertEquals(0, state.resendSecondsLeft)
        collector.cancel()
    }
}
