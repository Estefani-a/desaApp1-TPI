package com.example.uniride.presentation.auth.resetpassword

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.usecase.auth.RequestPasswordResetUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakePasswordRecoveryRepository
import com.example.uniride.fake.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ForgotPasswordViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `solicita recuperacion y marca estado enviado`() = runTest {
        val recoveryRepo = FakePasswordRecoveryRepository()
        val vm = ForgotPasswordViewModel(
            requestPasswordResetUseCase = RequestPasswordResetUseCase(recoveryRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
        )

        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.onAction(ForgotPasswordAction.EmailChanged("lfernandez@uade.edu.ar"))
        vm.onAction(ForgotPasswordAction.Submit)

        assertTrue(vm.uiState.first().isSent)
        assertEquals("lfernandez@uade.edu.ar", recoveryRepo.lastResetEmail)
        collector.cancel()
    }

    @Test
    fun `rechaza correo no institucional sin llamar al repositorio`() = runTest {
        val recoveryRepo = FakePasswordRecoveryRepository()
        val vm = ForgotPasswordViewModel(
            requestPasswordResetUseCase = RequestPasswordResetUseCase(recoveryRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
        )

        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.onAction(ForgotPasswordAction.EmailChanged("alumno@gmail.com"))
        vm.onAction(ForgotPasswordAction.Submit)

        assertEquals(R.string.auth_error_email_domain, vm.uiState.first().emailErrorRes)
        assertNull(recoveryRepo.lastResetEmail)
        collector.cancel()
    }

    @Test
    fun `muestra error de red si falla el envio`() = runTest {
        val recoveryRepo = FakePasswordRecoveryRepository().apply {
            requestResult = AppResult.Failure(DataError.TIMEOUT)
        }
        val vm = ForgotPasswordViewModel(
            requestPasswordResetUseCase = RequestPasswordResetUseCase(recoveryRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
        )

        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.onAction(ForgotPasswordAction.EmailChanged("lfernandez@uade.edu.ar"))
        vm.onAction(ForgotPasswordAction.Submit)

        val state = vm.uiState.first()
        assertFalse(state.isSent)
        assertEquals(R.string.common_error_timeout, state.generalErrorRes)
        collector.cancel()
    }

    @Test
    fun `al enviar arranca la cuenta regresiva y reenviar se habilita a los 60 segundos`() = runTest {
        val recoveryRepo = FakePasswordRecoveryRepository()
        val vm = ForgotPasswordViewModel(
            requestPasswordResetUseCase = RequestPasswordResetUseCase(recoveryRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
        )
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.onAction(ForgotPasswordAction.EmailChanged("lfernandez@uade.edu.ar"))
        vm.onAction(ForgotPasswordAction.Submit)
        assertEquals(60, vm.uiState.value.resendSecondsLeft)

        // Too early: ignored
        vm.onAction(ForgotPasswordAction.Resend)
        assertEquals(1, recoveryRepo.requestCalls)

        mainDispatcherRule.testDispatcher.scheduler.advanceTimeBy(1_000)
        mainDispatcherRule.testDispatcher.scheduler.runCurrent()
        assertEquals(59, vm.uiState.value.resendSecondsLeft)

        mainDispatcherRule.testDispatcher.scheduler.advanceTimeBy(59_000)
        mainDispatcherRule.testDispatcher.scheduler.runCurrent()
        assertEquals(0, vm.uiState.value.resendSecondsLeft)

        vm.effects.test {
            vm.onAction(ForgotPasswordAction.Resend)
            assertEquals(ForgotPasswordEffect.LinkResent, awaitItem())
        }
        assertEquals(2, recoveryRepo.requestCalls)
        assertEquals(60, vm.uiState.value.resendSecondsLeft)
        collector.cancel()
    }

    @Test
    fun `si falla el reenvio muestra el error y no reinicia la cuenta`() = runTest {
        val recoveryRepo = FakePasswordRecoveryRepository()
        val vm = ForgotPasswordViewModel(
            requestPasswordResetUseCase = RequestPasswordResetUseCase(recoveryRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
        )
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.onAction(ForgotPasswordAction.EmailChanged("lfernandez@uade.edu.ar"))
        vm.onAction(ForgotPasswordAction.Submit)
        mainDispatcherRule.testDispatcher.scheduler.advanceTimeBy(60_000)
        mainDispatcherRule.testDispatcher.scheduler.runCurrent()

        recoveryRepo.requestResult = AppResult.Failure(DataError.NO_CONNECTION)
        vm.onAction(ForgotPasswordAction.Resend)

        val state = vm.uiState.value
        assertEquals(R.string.common_error_no_connection, state.generalErrorRes)
        assertEquals(0, state.resendSecondsLeft)
        collector.cancel()
    }
}
