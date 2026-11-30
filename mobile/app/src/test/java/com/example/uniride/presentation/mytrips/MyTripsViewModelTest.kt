package com.example.uniride.presentation.mytrips

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.data.datastore.AppModeDataStore
import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.DomainFixtures.PASSENGER_ID
import com.example.uniride.domain.model.DomainFixtures.TRIP_ID
import com.example.uniride.domain.model.DomainFixtures.reservation
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.model.User
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.mode.ObserveCurrentAppModeUseCase
import com.example.uniride.domain.usecase.trip.ObserveDriverTripsUseCase
import com.example.uniride.domain.usecase.trip.ObservePassengerTripsUseCase
import com.example.uniride.domain.usecase.trip.RefreshMyTripsUseCase
import com.example.uniride.fake.FakeCampusRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import com.example.uniride.fake.InMemoryPreferencesDataStore
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.common.ContentState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Mis viajes (B10, C9) with its tabs, its modes and the offline scenarios of 12.1. */
class MyTripsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val trips = FakeTripRepository(listOf(trip()))
    private val reservations = FakeReservationRepository(currentUserId = PASSENGER_ID.value)
    private val campuses = FakeCampusRepository().apply {
        campuses.value = listOf(Campus(CampusCode("MONSERRAT"), "Sede Monserrat", emptyList()))
    }
    private val network = FakeNetworkMonitor(initialOnline = true)
    private val appModes = AppModeDataStore(InMemoryPreferencesDataStore())
    private val profiles = FakeProfileRepository(user(withVehicle = false))
    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))

    private fun user(withVehicle: Boolean) = User(
        id = PASSENGER_ID,
        email = "passenger-1@uade.edu.ar",
        profile = Profile(
            fullName = "Martín Gómez",
            career = "Administración",
            phone = "+5491155550001",
            preferredMode = PreferredMode.AMBOS,
            vehicle = if (withVehicle) Vehicle("Volkswagen", "Gol Trend", "Gris", "AB123CD") else null,
        ),
        rating = null,
    )

    /** The user drives and chose the driver mode, as the selector of the shell does. */
    private suspend fun chooseDriverMode() {
        profiles.currentUser.value = user(withVehicle = true)
        appModes.setAppMode(AppMode.CONDUCTOR)
    }

    private fun TestScope.viewModel(): MyTripsViewModel {
        val viewModel = MyTripsViewModel(
            observeCurrentAppMode = ObserveCurrentAppModeUseCase(appModes, profiles),
            observePassengerTrips = ObservePassengerTripsUseCase(trips, reservations, clock),
            observeDriverTrips = ObserveDriverTripsUseCase(trips, reservations, clock),
            observeCampuses = ObserveCampusesUseCase(campuses),
            observeConnectivity = ObserveConnectivityUseCase(network),
            refreshMyTrips = RefreshMyTripsUseCase(trips, reservations),
            clock = clock,
        )
        // uiState is WhileSubscribed: someone has to collect it, like the screen does
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { viewModel.uiState.collect {} }
        return viewModel
    }

    private fun MyTripsViewModel.tripIds(): List<String> =
        (uiState.value.content as ContentState.Success).data.map { it.trip.id.value }

    @Test
    fun `el pasajero ve sus reservas proximas con el nombre de la sede`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))

        val viewModel = viewModel()

        assertEquals(listOf(TRIP_ID.value), viewModel.tripIds())
        assertEquals("Sede Monserrat", viewModel.uiState.value.campusNames[CampusCode("MONSERRAT")])
        assertEquals(1, trips.refreshMyTripsCalls)
    }

    @Test
    fun `el historial muestra lo que ya no esta activo`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.RECHAZADA))
        val viewModel = viewModel()
        assertEquals(ContentState.Empty, viewModel.uiState.value.content)

        viewModel.onAction(MyTripsAction.SelectTab(MyTripsTab.HISTORY))

        assertEquals(listOf(TRIP_ID.value), viewModel.tripIds())
    }

    @Test
    fun `en modo conductor muestra los viajes publicados`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        trips.publishedTrips.value = listOf(trip(status = TripStatus.COMPLETO).copy(id = TripId("mio")))
        chooseDriverMode()

        assertEquals(listOf("mio"), viewModel().tripIds())
    }

    @Test
    fun `un conductor no queda suscrito a los viajes del pasajero ni en el primer cuadro`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        chooseDriverMode()

        val viewModel = viewModel()

        assertEquals(AppMode.CONDUCTOR, viewModel.uiState.value.mode)
    }

    @Test
    fun `el conductor no ve las reservas que hizo como pasajero`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        chooseDriverMode()

        assertFalse(viewModel().uiState.value.content is ContentState.Success)
    }

    @Test
    fun `sin modo elegido y sin perfil todavia no muestra viajes de ningun modo`() = runTest(mainDispatcherRule.testDispatcher) {
        profiles.currentUser.value = null
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))

        assertEquals(ContentState.Loading, viewModel().uiState.value.content)
    }

    @Test
    fun `cuando el conductor cambia de modo la lista cambia con el`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        trips.publishedTrips.value = listOf(trip(status = TripStatus.COMPLETO).copy(id = TripId("mio")))
        profiles.currentUser.value = user(withVehicle = true)
        val viewModel = viewModel()
        assertEquals(listOf(TRIP_ID.value), viewModel.tripIds())

        appModes.setAppMode(AppMode.CONDUCTOR)

        assertEquals(listOf("mio"), viewModel.tripIds())
    }

    @Test
    fun `como pasajero tocar un viaje abre mi viaje`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(MyTripsAction.OpenTrip("trip-1"))
            assertEquals(MyTripsEffect.NavigateToMyTrip("trip-1"), awaitItem())
        }
    }

    @Test
    fun `como conductor tocar un viaje abre el panel`() = runTest(mainDispatcherRule.testDispatcher) {
        chooseDriverMode()
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(MyTripsAction.OpenTrip("trip-1"))
            assertEquals(MyTripsEffect.NavigateToDriverPanel("trip-1"), awaitItem())
        }
    }

    @Test
    fun `publicar otro viaje abre la pantalla de publicar`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(MyTripsAction.PublishTrip)
            assertEquals(MyTripsEffect.NavigateToPublish, awaitItem())
        }
    }

    @Test
    fun `el boton de publicar otro viaje es solo del conductor en proximos`() = runTest(mainDispatcherRule.testDispatcher) {
        val upcomingDriver = MyTripsUiState(mode = AppMode.CONDUCTOR, selectedTab = MyTripsTab.UPCOMING)

        assertTrue(upcomingDriver.showsPublishAction)
        assertFalse(upcomingDriver.copy(selectedTab = MyTripsTab.HISTORY).showsPublishAction)
        assertFalse(upcomingDriver.copy(mode = AppMode.PASAJERO).showsPublishAction)
    }

    @Test
    fun `sin conexion y sin nada guardado muestra el error para reintentar`() = runTest(mainDispatcherRule.testDispatcher) {
        network.setOnline(false)
        trips.refreshMyTripsResult = AppResult.Failure(DataError.NO_CONNECTION)

        val state = viewModel().uiState.value

        assertTrue(state.isOffline)
        assertEquals(ContentState.Error(R.string.common_error_no_connection), state.content)
    }

    @Test
    fun `sin conexion los viajes guardados siguen en pantalla`() = runTest(mainDispatcherRule.testDispatcher) {
        network.setOnline(false)
        trips.refreshMyTripsResult = AppResult.Failure(DataError.NO_CONNECTION)
        reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE))

        val viewModel = viewModel()

        assertTrue(viewModel.uiState.value.isOffline)
        assertEquals(listOf(TRIP_ID.value), viewModel.tripIds())
    }

    @Test
    fun `cuando vuelve la conexion pide las novedades`() = runTest(mainDispatcherRule.testDispatcher) {
        network.setOnline(false)
        viewModel()

        network.setOnline(true)

        assertEquals(2, trips.refreshMyTripsCalls)
    }
}
