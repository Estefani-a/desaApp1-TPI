package com.example.uniride.presentation.feed

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.model.DomainFixtures.DRIVER_ID
import com.example.uniride.domain.model.DomainFixtures.PASSENGER_ID
import com.example.uniride.domain.model.DomainFixtures.reservation
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.Shift
import com.example.uniride.domain.model.TripFilters
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.User
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.campus.RefreshCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.reservation.ObserveMyActiveTripUseCase
import com.example.uniride.domain.usecase.trip.ObserveFeedFiltersUseCase
import com.example.uniride.domain.usecase.trip.ObserveFeedTripsUseCase
import com.example.uniride.domain.usecase.trip.ObserveLastTripsRefreshUseCase
import com.example.uniride.domain.usecase.trip.ObserveTripsUseCase
import com.example.uniride.domain.usecase.trip.RefreshTripsUseCase
import com.example.uniride.domain.usecase.trip.SaveFeedFiltersUseCase
import com.example.uniride.fake.FakeCampusRepository
import com.example.uniride.fake.FakeFeedFiltersRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.Greeting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** B1 Explorar (RF03) with the offline scenarios of 12.1. "Now" is 2026-11-20 18:00. */
class FeedViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))
    private val lastRefresh = Instant.parse("2026-11-20T20:40:00Z")

    private val monserrat = trip(campus = CampusCode("MONSERRAT")).copy(id = TripId("monserrat"))
    private val belgrano = trip(campus = CampusCode("BELGRANO"), time = LocalTime.of(20, 0)).copy(id = TripId("belgrano"))

    private val trips = FakeTripRepository()
    private val filters = FakeFeedFiltersRepository()
    private val campuses = FakeCampusRepository(listOf(Campus(CampusCode("MONSERRAT"), "Sede Monserrat", emptyList())))
    private val network = FakeNetworkMonitor(initialOnline = true)
    private val reservations = FakeReservationRepository(currentUserId = PASSENGER_ID.value)
    private val profiles = FakeProfileRepository(
        User(
            id = PASSENGER_ID,
            email = "nbenitez@uade.edu.ar",
            profile = Profile("Nicolás Benítez", "Administración", "+5491155550001", PreferredMode.PASAJERO, vehicle = null),
            rating = null,
        ),
    )

    private fun TestScope.viewModel(clock: Clock = this@FeedViewModelTest.clock): FeedViewModel {
        val viewModel = FeedViewModel(
            observeFeedTrips = ObserveFeedTripsUseCase(
                ObserveTripsUseCase(trips, clock),
                profiles,
                ObserveMyActiveTripUseCase(trips, reservations, clock),
            ),
            refreshTrips = RefreshTripsUseCase(trips),
            observeFeedFilters = ObserveFeedFiltersUseCase(filters, clock),
            saveFeedFilters = SaveFeedFiltersUseCase(filters),
            observeCampuses = ObserveCampusesUseCase(campuses),
            refreshCampuses = RefreshCampusesUseCase(campuses),
            observeLastTripsRefresh = ObserveLastTripsRefreshUseCase(trips),
            observeConnectivity = ObserveConnectivityUseCase(network),
            observeCurrentUser = ObserveCurrentUserUseCase(profiles),
            clock = clock,
        )
        // uiState is WhileSubscribed: someone has to collect it, like the screen does
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { viewModel.uiState.collect {} }
        return viewModel
    }

    private fun givenSavedTrips(vararg saved: com.example.uniride.domain.model.Trip) {
        trips.trips.value = saved.toList()
        trips.lastRefreshedAt.value = lastRefresh
    }

    @Test
    fun `al abrir refresca y muestra los viajes con sus sedes`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.tripsAfterRefresh = listOf(monserrat, belgrano)

        val state = viewModel().uiState.value

        assertEquals(1, trips.refreshCalls)
        assertEquals(ContentState.Success(listOf(belgrano, monserrat)), state.content)
        assertEquals("Sede Monserrat", state.campusNames[CampusCode("MONSERRAT")])
        assertEquals(LocalTime.of(18, 0), state.lastUpdatedAt)
        assertFalse(state.isOffline)
    }

    @Test
    fun `primer inicio sin datos ni conexion muestra el error con reintento`() = runTest(mainDispatcherRule.testDispatcher) {
        network.setOnline(false)
        trips.refreshResult = AppResult.Failure(DataError.NO_CONNECTION)

        val state = viewModel().uiState.value

        assertEquals(ContentState.Error(R.string.feed_first_start_offline), state.content)
        assertTrue(state.isOffline)
    }

    @Test
    fun `sin conexion con datos guardados muestra los viajes y el banner con la hora`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat)
        network.setOnline(false)
        trips.refreshResult = AppResult.Failure(DataError.NO_CONNECTION)

        val state = viewModel().uiState.value

        assertEquals(ContentState.Success(listOf(monserrat)), state.content)
        assertTrue(state.isOffline)
        assertEquals(LocalTime.of(17, 40), state.lastUpdatedAt)
    }

    @Test
    fun `cambiar un filtro lo guarda y la lista reacciona sin ir al servidor`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat, belgrano)
        val viewModel = viewModel()
        val refreshesBefore = trips.refreshCalls

        viewModel.onAction(FeedAction.ChangeFilters(TripFilters(campus = CampusCode("BELGRANO"))))

        assertEquals(TripFilters(campus = CampusCode("BELGRANO")), filters.saved.value)
        assertEquals(ContentState.Success(listOf(belgrano)), viewModel.uiState.value.content)
        assertEquals(refreshesBefore, trips.refreshCalls)
    }

    @Test
    fun `los ultimos filtros se restauran al abrir`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat, belgrano)
        filters.saved.value = TripFilters(campus = CampusCode("MONSERRAT"))

        val state = viewModel().uiState.value

        assertEquals(TripFilters(campus = CampusCode("MONSERRAT"), direction = Direction.VUELTA), state.filters)
        assertEquals(ContentState.Success(listOf(monserrat)), state.content)
    }

    @Test
    fun `sin viajes para los filtros la lista queda vacia y quitar filtros la recupera`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat)
        filters.saved.value = TripFilters(shift = Shift.MANANA)
        val viewModel = viewModel()

        assertEquals(ContentState.Empty, viewModel.uiState.value.content)

        viewModel.onAction(FeedAction.ClearFilters)

        assertEquals(ContentState.Success(listOf(monserrat)), viewModel.uiState.value.content)
    }

    @Test
    fun `al volver la conexion refresca solo`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat)
        network.setOnline(false)
        viewModel()
        val refreshesWhileOffline = trips.refreshCalls

        network.setOnline(true)

        assertEquals(refreshesWhileOffline + 1, trips.refreshCalls)
    }

    @Test
    fun `un refresco manual fallido con viajes en pantalla avisa con un mensaje`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat)
        val viewModel = viewModel()
        trips.refreshResult = AppResult.Failure(DataError.SERVER)

        viewModel.effects.test {
            viewModel.onAction(FeedAction.Refresh)

            assertEquals(FeedEffect.ShowMessage(R.string.common_error_server), awaitItem())
        }
        assertEquals(ContentState.Success(listOf(monserrat)), viewModel.uiState.value.content)
    }

    @Test
    fun `tocar un viaje navega a su detalle`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(FeedAction.OpenTrip("monserrat"))

            assertEquals(FeedEffect.NavigateToDetail("monserrat"), awaitItem())
        }
    }

    @Test
    fun `el filtro de fecha ofrece hoy y los seis dias siguientes`() = runTest(mainDispatcherRule.testDispatcher) {
        val options = viewModel().uiState.value.dateOptions

        assertEquals(7, options.size)
        assertEquals(java.time.LocalDate.of(2026, 11, 20), options.first())
    }

    @Test
    fun `el saludo sigue la hora y usa el nombre de pila`() = runTest(mainDispatcherRule.testDispatcher) {
        val state = viewModel().uiState.value

        assertEquals(Greeting.AFTERNOON, state.greeting)
        assertEquals("Nicolás", state.firstName)
    }

    @Test
    fun `sin sentido guardado de noche se elige vuelta a casa`() = runTest(mainDispatcherRule.testDispatcher) {
        assertEquals(Direction.VUELTA, viewModel().uiState.value.filters.direction)
    }

    @Test
    fun `sin sentido guardado de manana se elige ida a la sede`() = runTest(mainDispatcherRule.testDispatcher) {
        val morning = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))

        assertEquals(Direction.IDA, viewModel(morning).uiState.value.filters.direction)
    }

    @Test
    fun `el sentido guardado gana sobre el de la hora`() = runTest(mainDispatcherRule.testDispatcher) {
        filters.saved.value = TripFilters(direction = Direction.IDA)

        assertEquals(Direction.IDA, viewModel().uiState.value.filters.direction)
    }

    @Test
    fun `la lista solo muestra el sentido elegido`() = runTest(mainDispatcherRule.testDispatcher) {
        val ida = trip(direction = Direction.IDA).copy(id = TripId("ida"))
        givenSavedTrips(monserrat, ida)
        val viewModel = viewModel()

        assertEquals(ContentState.Success(listOf(monserrat)), viewModel.uiState.value.content)

        viewModel.onAction(FeedAction.ChangeFilters(viewModel.uiState.value.filters.copy(direction = Direction.IDA)))

        assertEquals(ContentState.Success(listOf(ida)), viewModel.uiState.value.content)
    }

    @Test
    fun `el viaje ya reservado no aparece en el feed`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat, belgrano.copy(id = TripId("otro")))
        reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE).copy(tripId = TripId("monserrat")))

        val content = viewModel().uiState.value.content

        assertEquals(listOf("otro"), (content as ContentState.Success).data.map { it.id.value })
    }

    @Test
    fun `el viaje con solicitud rechazada tampoco aparece`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat, belgrano)
        reservations.reservations.value = listOf(reservation(ReservationStatus.RECHAZADA).copy(tripId = TripId("monserrat")))

        val content = viewModel().uiState.value.content

        assertEquals(listOf("belgrano"), (content as ContentState.Success).data.map { it.id.value })
    }

    @Test
    fun `quien conduce no ve sus propios viajes en el feed`() = runTest(mainDispatcherRule.testDispatcher) {
        val other = belgrano.copy(driver = Participant(UserId("otra"), "Sofía P.", null, null))
        givenSavedTrips(monserrat, other)
        profiles.currentUser.value = profiles.currentUser.value?.copy(id = DRIVER_ID)

        val content = viewModel().uiState.value.content

        assertEquals(listOf("belgrano"), (content as ContentState.Success).data.map { it.id.value })
    }

    @Test
    fun `restablecer filtros conserva el sentido y quita el resto`() = runTest(mainDispatcherRule.testDispatcher) {
        givenSavedTrips(monserrat)
        filters.saved.value = TripFilters(
            campus = CampusCode("BELGRANO"),
            direction = Direction.IDA,
            shift = Shift.MANANA,
            date = LocalDate.of(2026, 11, 21),
        )
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.hasExtraFilters)

        viewModel.onAction(FeedAction.ClearFilters)

        assertEquals(TripFilters(direction = Direction.IDA), filters.saved.value)
        assertFalse(viewModel.uiState.value.hasExtraFilters)
    }

    @Test
    fun `los filtros de la hoja de B2 combinan sede turno y fecha`() = runTest(mainDispatcherRule.testDispatcher) {
        val tomorrow = monserrat.copy(
            id = TripId("manana"),
            schedule = monserrat.schedule.copy(departureDate = LocalDate.of(2026, 11, 21)),
        )
        givenSavedTrips(monserrat, belgrano, tomorrow)
        val viewModel = viewModel()

        viewModel.onAction(
            FeedAction.ChangeFilters(
                viewModel.uiState.value.filters.copy(
                    campus = CampusCode("MONSERRAT"),
                    shift = Shift.NOCHE,
                    date = LocalDate.of(2026, 11, 21),
                ),
            ),
        )

        assertEquals(ContentState.Success(listOf(tomorrow)), viewModel.uiState.value.content)
    }
}
