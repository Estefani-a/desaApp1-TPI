package com.example.uniride.presentation.auth.login

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.repository.LoginOutcome
import com.example.uniride.domain.usecase.auth.LoginUseCase
import com.example.uniride.domain.usecase.auth.ResendActivationUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.fake.FakeAccountRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeSessionRepository
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.common.messageRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val accountRepo = FakeAccountRepository()

    @Test
    fun `login rechaza correo no institucional y clave vacia sin llamar al repositorio`() = runTest {
        val sessionRepo = FakeSessionRepository()
        val vm = LoginViewModel(
            loginUseCase = LoginUseCase(sessionRepo),
            resendActivationUseCase = ResendActivationUseCase(accountRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
        )

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailChanged("alumno@gmail.com"))
        vm.onAction(LoginAction.Submit)

        val state = vm.uiState.first()
        assertEquals(R.string.auth_error_email_domain, state.emailErrorRes)
        assertEquals(R.string.auth_error_password_blank, state.passwordErrorRes)
        assertNull(sessionRepo.lastLoginEmail)
        collector.cancel()
    }

    @Test
    fun `login exitoso emite NavigateToMain y normaliza el correo`() = runTest {
        val sessionRepo = FakeSessionRepository()
        val vm = LoginViewModel(
            loginUseCase = LoginUseCase(sessionRepo),
            resendActivationUseCase = ResendActivationUseCase(accountRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
        )

        vm.effects.test {
            vm.onAction(LoginAction.EmailChanged("  LFERNANDEZ@UADE.EDU.AR "))
            vm.onAction(LoginAction.PasswordChanged("Secreta123"))
            vm.onAction(LoginAction.Submit)

            assertEquals(LoginEffect.NavigateToMain, awaitItem())
            assertEquals("lfernandez@uade.edu.ar", sessionRepo.lastLoginEmail)
        }
    }

    @Test
    fun `login con credenciales invalidas muestra el aviso, mantiene el correo y limpia la clave`() = runTest {
        val sessionRepo = FakeSessionRepository().apply {
            loginOutcome = LoginOutcome.InvalidCredentials
        }
        val vm = LoginViewModel(
            loginUseCase = LoginUseCase(sessionRepo),
            resendActivationUseCase = ResendActivationUseCase(accountRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(false)),
        )

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailChanged("lfernandez@uade.edu.ar"))
        vm.onAction(LoginAction.PasswordChanged("ClaveIncorrecta9"))
        vm.onAction(LoginAction.Submit)

        val state = vm.uiState.first()
        assertEquals(LoginNotice.InvalidCredentials, state.notice)
        assertEquals("lfernandez@uade.edu.ar", state.email)
        assertEquals("", state.password)
        assertFalse(state.isSubmitting)
        assertTrue(state.isOffline)
        collector.cancel()
    }

    @Test
    fun `login con cuenta pendiente muestra aviso y habilita reenvio de activacion`() = runTest {
        val sessionRepo = FakeSessionRepository().apply {
            loginOutcome = LoginOutcome.AccountNotActivated
        }
        val vm = LoginViewModel(
            loginUseCase = LoginUseCase(sessionRepo),
            resendActivationUseCase = ResendActivationUseCase(accountRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
        )

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailChanged("pendiente@uade.edu.ar"))
        vm.onAction(LoginAction.PasswordChanged("Secreta123"))
        vm.onAction(LoginAction.Submit)

        val state = vm.uiState.first()
        assertEquals(LoginNotice.NotActivated(), state.notice)
        assertEquals("Secreta123", state.password)
        collector.cancel()
    }

    @Test
    fun `login sin conexion muestra el aviso con reintentar`() = runTest {
        val sessionRepo = FakeSessionRepository().apply {
            loginOutcome = LoginOutcome.Failed(DataError.NO_CONNECTION)
        }
        val vm = LoginViewModel(
            loginUseCase = LoginUseCase(sessionRepo),
            resendActivationUseCase = ResendActivationUseCase(accountRepo),
            observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(false)),
        )

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailChanged("lfernandez@uade.edu.ar"))
        vm.onAction(LoginAction.PasswordChanged("Secreta123"))
        vm.onAction(LoginAction.Submit)

        assertEquals(LoginNotice.NoConnection, vm.uiState.first().notice)
        collector.cancel()
    }

    @Test
    fun `login con error del servidor muestra su mensaje`() = runTest {
        val sessionRepo = FakeSessionRepository().apply {
            loginOutcome = LoginOutcome.Failed(DataError.SERVER)
        }
        val vm = newViewModel(sessionRepo)

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailChanged("lfernandez@uade.edu.ar"))
        vm.onAction(LoginAction.PasswordChanged("Secreta123"))
        vm.onAction(LoginAction.Submit)

        assertEquals(LoginNotice.Failed(DataError.SERVER.messageRes()), vm.uiState.first().notice)
        collector.cancel()
    }

    @Test
    fun `con un campo en error el boton queda deshabilitado hasta editarlo`() = runTest {
        val vm = newViewModel(FakeSessionRepository())

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailChanged("alumno@gmail.com"))
        vm.onAction(LoginAction.Submit)
        assertFalse(vm.uiState.first().canSubmit)

        vm.onAction(LoginAction.EmailChanged("alumno@uade.edu.ar"))
        vm.onAction(LoginAction.PasswordChanged("Secreta123"))
        assertTrue(vm.uiState.first().canSubmit)
        collector.cancel()
    }

    @Test
    fun `al salir del campo un correo uade queda verificado`() = runTest {
        val vm = newViewModel(FakeSessionRepository())

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailChanged("nbenitez@uade.edu.ar"))
        vm.onAction(LoginAction.EmailFocusLost)

        val state = vm.uiState.first()
        assertTrue(state.isEmailVerified)
        assertNull(state.emailErrorRes)

        vm.onAction(LoginAction.EmailChanged("nbenitez@uade.edu"))
        assertFalse(vm.uiState.first().isEmailVerified)
        collector.cancel()
    }

    @Test
    fun `al salir del campo un correo de otro dominio muestra el error`() = runTest {
        val vm = newViewModel(FakeSessionRepository())

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailChanged("nbenitez@gmail.com"))
        vm.onAction(LoginAction.EmailFocusLost)

        val state = vm.uiState.first()
        assertEquals(R.string.auth_error_email_domain, state.emailErrorRes)
        assertFalse(state.isEmailVerified)
        collector.cancel()
    }

    @Test
    fun `al salir del campo vacio no se muestra error`() = runTest {
        val vm = newViewModel(FakeSessionRepository())

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.EmailFocusLost)

        assertNull(vm.uiState.first().emailErrorRes)
        collector.cancel()
    }

    @Test
    fun `al salir de la clave vacia se marca el error y se limpia al escribir`() = runTest {
        val vm = newViewModel(FakeSessionRepository())

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(LoginAction.PasswordFocusLost)
        assertEquals(R.string.auth_error_password_blank, vm.uiState.first().passwordErrorRes)

        vm.onAction(LoginAction.PasswordChanged("Secreta123"))
        vm.onAction(LoginAction.PasswordFocusLost)
        assertNull(vm.uiState.first().passwordErrorRes)
        collector.cancel()
    }

    private fun newViewModel(sessionRepo: FakeSessionRepository) = LoginViewModel(
        loginUseCase = LoginUseCase(sessionRepo),
        resendActivationUseCase = ResendActivationUseCase(accountRepo),
        observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
    )

    @Test
    fun `reenviar el enlace manda el correo desde el login y despues abre A5`() = runTest {
        val vm = newViewModel(FakeSessionRepository())

        vm.effects.test {
            vm.onAction(LoginAction.EmailChanged("  PENDIENTE@UADE.EDU.AR "))
            vm.onAction(LoginAction.ResendActivation)

            assertEquals(LoginEffect.NavigateToCheckEmail("pendiente@uade.edu.ar"), awaitItem())
        }
        assertEquals("pendiente@uade.edu.ar", accountRepo.lastResendEmail)
        assertEquals(1, accountRepo.resendCalls)
    }

    @Test
    fun `si el reenvio falla no abre A5 y deja reintentar con el motivo`() = runTest {
        accountRepo.resendResult = AppResult.Failure(DataError.NO_CONNECTION)
        val vm = newViewModel(FakeSessionRepository())
        val collector = backgroundScope.launch { vm.uiState.collect {} }

        vm.effects.test {
            vm.onAction(LoginAction.EmailChanged("pendiente@uade.edu.ar"))
            vm.onAction(LoginAction.ResendActivation)

            expectNoEvents()
        }
        val state = vm.uiState.first()
        assertEquals(LoginNotice.NotActivated(DataError.NO_CONNECTION.messageRes()), state.notice)
        assertFalse(state.isResendingActivation)
        collector.cancel()
    }

    @Test
    fun `reenviar con un correo fuera del dominio marca el campo y no manda nada`() = runTest {
        val vm = newViewModel(FakeSessionRepository())
        val collector = backgroundScope.launch { vm.uiState.collect {} }

        vm.onAction(LoginAction.EmailChanged("alumno@gmail.com"))
        vm.onAction(LoginAction.ResendActivation)

        assertEquals(R.string.auth_error_email_domain, vm.uiState.first().emailErrorRes)
        assertEquals(0, accountRepo.resendCalls)
        collector.cancel()
    }
}
