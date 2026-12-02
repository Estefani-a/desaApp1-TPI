package com.example.uniride.presentation.navigation

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.data.datastore.AppModeDataStore
import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.User
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.usecase.auth.ObserveIsLoggedInUseCase
import com.example.uniride.domain.usecase.mode.ObserveCurrentAppModeUseCase
import com.example.uniride.domain.usecase.mode.SetAppModeUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.profile.RefreshProfileUseCase
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.FakeSessionRepository
import com.example.uniride.fake.InMemoryPreferencesDataStore
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.common.AppMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Shell of the app (G3): session, mode selector and the modes the profile allows. */
class AppViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val session = FakeSessionRepository()
    private val profiles = FakeProfileRepository()
    private val appModes = AppModeDataStore(InMemoryPreferencesDataStore())
    private val appMessages = AppMessages()

    private fun user(preferredMode: PreferredMode, withVehicle: Boolean) = User(
        id = UserId("user-1"),
        email = "user-1@uade.edu.ar",
        profile = Profile(
            fullName = "Lucía Fernández",
            career = "Ingeniería en Informática",
            phone = "+5491155550000",
            preferredMode = preferredMode,
            vehicle = if (withVehicle) Vehicle("Volkswagen", "Gol Trend", "Gris", "AB123CD") else null,
        ),
        rating = null,
    )

    private fun TestScope.viewModel(): AppViewModel {
        val viewModel = AppViewModel(
            observeIsLoggedIn = ObserveIsLoggedInUseCase(session),
            observeCurrentUser = ObserveCurrentUserUseCase(profiles),
            observeCurrentAppMode = ObserveCurrentAppModeUseCase(appModes, profiles),
            refreshProfile = RefreshProfileUseCase(profiles),
            setAppMode = SetAppModeUseCase(appModes),
            appMessages = appMessages,
        )
        // uiState is WhileSubscribed: someone has to collect it, like the screen does
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { viewModel.uiState.collect {} }
        return viewModel
    }

    @Test
    fun `sin sesion arranca afuera`() = runTest(mainDispatcherRule.testDispatcher) {
        assertEquals(SessionStatus.LOGGED_OUT, viewModel().uiState.value.session)
    }

    @Test
    fun `con sesion arranca adentro`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        profiles.currentUser.value = user(PreferredMode.PASAJERO, withVehicle = false)

        assertEquals(SessionStatus.LOGGED_IN, viewModel().uiState.value.session)
    }

    @Test
    fun `con sesion pero sin perfil ni modo elegido espera en lugar de arrancar como pasajero`() =
        runTest(mainDispatcherRule.testDispatcher) {
            session.login(EMAIL, PASSWORD)

            assertEquals(SessionStatus.LOADING, viewModel().uiState.value.session)
        }

    @Test
    fun `con sesion sin perfil el shell pide el perfil una vez`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)

        viewModel()

        assertEquals(1, profiles.refreshCalls)
    }

    @Test
    fun `si el perfil no se puede traer el shell sigue como pasajero y no queda en el splash`() =
        runTest(mainDispatcherRule.testDispatcher) {
            session.login(EMAIL, PASSWORD)
            profiles.refreshResult = AppResult.Failure(DataError.NO_CONNECTION)

            val state = viewModel().uiState.value

            assertEquals(SessionStatus.LOGGED_IN, state.session)
            assertEquals(AppMode.PASAJERO, state.appMode)
            assertEquals(setOf(AppMode.PASAJERO), state.availableModes)
        }

    @Test
    fun `un null pasajero del perfil no devuelve al splash ni cambia el modo`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        profiles.currentUser.value = user(PreferredMode.CONDUCTOR, withVehicle = true)
        val viewModel = viewModel()
        assertEquals(AppMode.CONDUCTOR, viewModel.uiState.value.appMode)

        profiles.currentUser.value = null

        assertEquals(SessionStatus.LOGGED_IN, viewModel.uiState.value.session)
        assertEquals(AppMode.CONDUCTOR, viewModel.uiState.value.appMode)
        assertEquals(0, profiles.refreshCalls)
    }

    @Test
    fun `con sesion y un modo elegido no espera al perfil`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        appModes.setAppMode(AppMode.CONDUCTOR)

        val state = viewModel().uiState.value

        assertEquals(SessionStatus.LOGGED_IN, state.session)
        assertEquals(AppMode.CONDUCTOR, state.appMode)
    }

    @Test
    fun `elegir un modo lo guarda y lo usa`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        profiles.currentUser.value = user(PreferredMode.AMBOS, withVehicle = true)
        val viewModel = viewModel()

        viewModel.onAction(AppAction.ChangeMode(AppMode.CONDUCTOR))

        assertEquals(AppMode.CONDUCTOR, viewModel.uiState.value.appMode)
        assertEquals(AppMode.CONDUCTOR, appModes.observeAppMode().first())
    }

    @Test
    fun `al abrir la app vuelve al ultimo modo elegido`() = runTest(mainDispatcherRule.testDispatcher) {
        profiles.currentUser.value = user(PreferredMode.AMBOS, withVehicle = true)
        appModes.setAppMode(AppMode.CONDUCTOR)

        assertEquals(AppMode.CONDUCTOR, viewModel().uiState.value.appMode)
    }

    @Test
    fun `sin vehiculo es pasajero aunque haya elegido conductor`() = runTest(mainDispatcherRule.testDispatcher) {
        profiles.currentUser.value = user(PreferredMode.AMBOS, withVehicle = false)
        appModes.setAppMode(AppMode.CONDUCTOR)

        val state = viewModel().uiState.value

        assertEquals(AppMode.PASAJERO, state.appMode)
        assertEquals(setOf(AppMode.PASAJERO), state.availableModes)
    }

    @Test
    fun `un conductor con vehiculo que nunca eligio arranca como conductor`() = runTest(mainDispatcherRule.testDispatcher) {
        profiles.currentUser.value = user(PreferredMode.CONDUCTOR, withVehicle = true)

        assertEquals(AppMode.CONDUCTOR, viewModel().uiState.value.appMode)
    }

    @Test
    fun `un conductor que eligio pasajero se queda como pasajero`() = runTest(mainDispatcherRule.testDispatcher) {
        profiles.currentUser.value = user(PreferredMode.CONDUCTOR, withVehicle = true)
        appModes.setAppMode(AppMode.PASAJERO)

        assertEquals(AppMode.PASAJERO, viewModel().uiState.value.appMode)
    }

    @Test
    fun `un conductor con vehiculo ve el selector y puede volver a pasajero`() = runTest(mainDispatcherRule.testDispatcher) {
        profiles.currentUser.value = user(PreferredMode.CONDUCTOR, withVehicle = true)
        val viewModel = viewModel()
        assertEquals(AppMode.entries.toSet(), viewModel.uiState.value.availableModes)

        viewModel.onAction(AppAction.ChangeMode(AppMode.PASAJERO))

        assertEquals(AppMode.PASAJERO, viewModel.uiState.value.appMode)
    }

    @Test
    fun `conoce el nombre del usuario para las iniciales de perfil`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        profiles.currentUser.value = user(PreferredMode.PASAJERO, withVehicle = false)

        assertEquals("Lucía Fernández", viewModel().uiState.value.userName)
    }

    @Test
    fun `los mensajes que publican los ViewModels llegan al shell`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        appMessages.post(R.string.driver_panel_finished)

        assertEquals(R.string.driver_panel_finished, viewModel.messages.first())
    }

    @Test
    fun `cuando la sesion termina lo avisa`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        val viewModel = viewModel()

        viewModel.effects.test {
            session.logout()
            assertEquals(AppEffect.SessionEnded, awaitItem())
        }
    }

    @Test
    fun `abrir la app sin sesion no es una sesion que termina`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.effects.test {
            expectNoEvents()
        }
    }

    @Test
    fun `tocar una push de solicitud nueva pasa a conductor y deja el panel para abrir`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        profiles.currentUser.value = user(PreferredMode.AMBOS, withVehicle = true)
        val viewModel = viewModel()

        viewModel.onAction(AppAction.OpenFromPush(DRIVER_PANEL))

        assertEquals(DRIVER_PANEL, viewModel.uiState.value.pendingPush)
        assertEquals(AppMode.CONDUCTOR, viewModel.uiState.value.appMode)
    }

    @Test
    fun `tocar una push de respuesta en modo conductor pasa a pasajero`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        profiles.currentUser.value = user(PreferredMode.AMBOS, withVehicle = true)
        appModes.setAppMode(AppMode.CONDUCTOR)
        val viewModel = viewModel()

        viewModel.onAction(AppAction.OpenFromPush(MY_TRIP))

        assertEquals(MY_TRIP, viewModel.uiState.value.pendingPush)
        assertEquals(AppMode.PASAJERO, viewModel.uiState.value.appMode)
    }

    @Test
    fun `sin vehiculo la push del panel se abre sin cambiar de modo`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        profiles.currentUser.value = user(PreferredMode.AMBOS, withVehicle = false)
        val viewModel = viewModel()

        viewModel.onAction(AppAction.OpenFromPush(DRIVER_PANEL))

        assertEquals(DRIVER_PANEL, viewModel.uiState.value.pendingPush)
        // The mode was not changed: nothing was saved
        assertNull(appModes.observeAppMode().first())
    }

    @Test
    fun `una push sin sesion no abre nada`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.onAction(AppAction.OpenFromPush(DRIVER_PANEL))

        assertEquals(null, viewModel.uiState.value.pendingPush)
    }

    @Test
    fun `cuando el shell abre la push deja de estar pendiente`() = runTest(mainDispatcherRule.testDispatcher) {
        session.login(EMAIL, PASSWORD)
        profiles.currentUser.value = user(PreferredMode.PASAJERO, withVehicle = false)
        val viewModel = viewModel()
        viewModel.onAction(AppAction.OpenFromPush(MY_TRIP))

        viewModel.onAction(AppAction.PushOpened)

        assertEquals(null, viewModel.uiState.value.pendingPush)
    }

    private companion object {
        const val EMAIL = "user-1@uade.edu.ar"
        const val PASSWORD = "clave1234"
        val DRIVER_PANEL = PushDestination.DriverPanel(TripId("0b7c4f0e-5d1a-4f5a-8a52-7c9e5e0d2b31"))
        val MY_TRIP = PushDestination.MyTrip(TripId("0b7c4f0e-5d1a-4f5a-8a52-7c9e5e0d2b31"))
    }
}
