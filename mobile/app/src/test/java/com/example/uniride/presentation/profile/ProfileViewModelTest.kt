package com.example.uniride.presentation.profile

import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Rating
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.usecase.auth.LogoutUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.profile.RefreshProfileUseCase
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.FakeSessionRepository
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.fake.sampleUser
import com.example.uniride.presentation.common.ContentState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        profileRepo: FakeProfileRepository,
        sessionRepo: FakeSessionRepository = FakeSessionRepository(initialLoggedIn = true),
        online: Boolean = true,
    ) = ProfileViewModel(
        observeCurrentUserUseCase = ObserveCurrentUserUseCase(profileRepo),
        refreshProfileUseCase = RefreshProfileUseCase(profileRepo),
        logoutUseCase = LogoutUseCase(sessionRepo),
        observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(online)),
    )

    @Test
    fun `perfil carga usuario cacheado sin conexion aunque falle el refresh`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = sampleUser()).apply {
            refreshResult = AppResult.Failure(DataError.NO_CONNECTION)
        }
        val vm = createViewModel(profileRepo = profileRepo, online = false)

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val state = vm.uiState.first()
        val data = (state.content as ContentState.Success).data
        assertEquals("lfernandez@uade.edu.ar", data.email)
        assertEquals("Lucía Fernández", data.fullName)
        assertTrue(state.isOffline)
        collector.cancel()
    }

    @Test
    fun `perfil muestra estado Error si no hay usuario cacheado y falla el refresh`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = null).apply {
            refreshResult = AppResult.Failure(DataError.NO_CONNECTION)
        }
        val vm = createViewModel(profileRepo = profileRepo, online = false)

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val state = vm.uiState.first()
        assertEquals(ContentState.Error(R.string.common_error_no_connection, canRetry = true), state.content)
        collector.cancel()
    }

    @Test
    fun `perfil muestra estado Empty si el refresh termina sin usuario en Room`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = null)
        val vm = createViewModel(profileRepo = profileRepo)

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        assertEquals(ContentState.Empty, vm.uiState.first().content)
        collector.cancel()
    }

    @Test
    fun `perfil muestra los datos del usuario con vehiculo y calificacion`() = runTest {
        val user = sampleUser().let {
            it.copy(
                profile = it.profile.copy(
                    career = "Abogacía",
                    vehicle = Vehicle(brand = "Fiat", model = "Cronos", color = "Blanco", plate = "AE456FG"),
                ),
            )
        }
        val vm = createViewModel(profileRepo = FakeProfileRepository(initialUser = user))

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val data = (vm.uiState.first().content as ContentState.Success).data
        assertEquals("Abogacía", data.career)
        assertEquals("+5491155550000", data.phone)
        assertEquals(PreferredMode.AMBOS, data.preferredMode)
        assertEquals("AE456FG", data.vehicle?.plate)
        assertEquals(Rating(average = 4.8, count = 12), data.rating)
        collector.cancel()
    }

    @Test
    fun `perfil se actualiza cuando Room emite un usuario con otro modo y vehiculo`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = sampleUser())
        val vm = createViewModel(profileRepo = profileRepo)

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val user = sampleUser()
        profileRepo.currentUser.value = user.copy(
            profile = user.profile.copy(
                preferredMode = PreferredMode.CONDUCTOR,
                vehicle = Vehicle(brand = "Toyota", model = "Etios", color = "Gris", plate = "AF123CD"),
            ),
        )

        val data = (vm.uiState.first().content as ContentState.Success).data
        assertEquals(PreferredMode.CONDUCTOR, data.preferredMode)
        assertEquals("Etios", data.vehicle?.model)
        collector.cancel()
    }

    @Test
    fun `editar perfil pide abrir D2`() = runTest {
        val vm = createViewModel(profileRepo = FakeProfileRepository(initialUser = sampleUser()))

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(ProfileAction.EditProfile)

        assertEquals(ProfileEffect.NavigateToEdit, vm.effects.first())
        collector.cancel()
    }

    @Test
    fun `pedir cerrar sesion abre el dialogo y cancelar lo cierra sin cerrar la sesion`() = runTest {
        val sessionRepo = FakeSessionRepository(initialLoggedIn = true)
        val vm = createViewModel(
            profileRepo = FakeProfileRepository(initialUser = sampleUser()),
            sessionRepo = sessionRepo,
        )

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(ProfileAction.RequestLogout)
        assertTrue(vm.uiState.first().showLogoutDialog)

        vm.onAction(ProfileAction.DismissLogoutDialog)
        assertFalse(vm.uiState.first().showLogoutDialog)
        assertEquals(0, sessionRepo.logoutCalls)
        collector.cancel()
    }

    @Test
    fun `confirmar logout llama a logoutUseCase y cierra el dialogo`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = sampleUser())
        val sessionRepo = FakeSessionRepository(initialLoggedIn = true)
        val vm = createViewModel(profileRepo = profileRepo, sessionRepo = sessionRepo)

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.onAction(ProfileAction.RequestLogout)
        assertTrue(vm.uiState.first().showLogoutDialog)

        vm.onAction(ProfileAction.ConfirmLogout)
        assertEquals(1, sessionRepo.logoutCalls)
        assertFalse(vm.uiState.first().showLogoutDialog)
        assertFalse(vm.uiState.first().isLoggingOut)
        collector.cancel()
    }
}
