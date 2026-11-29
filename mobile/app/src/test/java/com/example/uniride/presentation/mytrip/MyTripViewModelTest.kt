package com.example.uniride.presentation.mytrip

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.DomainFixtures.PASSENGER_ID
import com.example.uniride.domain.model.DomainFixtures.TRIP_ID
import com.example.uniride.domain.model.DomainFixtures.reservation
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.PassengerTripStage
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationRejection
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.User
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.reservation.CancelReservationUseCase
import com.example.uniride.domain.usecase.reservation.DismissReservationRejectionUseCase
import com.example.uniride.domain.usecase.reservation.ObserveTripDetailUseCase
import com.example.uniride.domain.usecase.reservation.RefreshTripDetailUseCase
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.fake.FakeCampusRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.common.ContentState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

/** B6 Mi viaje, B6a and B8 (RF04). "Now" is 2026-11-20 18:00 and the trip leaves at 22:15. */
class MyTripViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))

    private val trips = FakeTripRepository(listOf(tripWithContact()))
    private val reservations = FakeReservationRepository(currentUserId = PASSENGER_ID.value)
    private val profiles = FakeProfileRepository(
        User(
            id = PASSENGER_ID,
            email = "passenger-1@uade.edu.ar",
            profile = Profile("Martín Gómez", "Administración", "+5491155550002", PreferredMode.PASAJERO, vehicle = null),
            rating = null,
        ),
    )
    private val network = FakeNetworkMonitor(initialOnline = true)
    private val campuses = FakeCampusRepository().apply {
        campuses.value = listOf(Campus(CampusCode("MONSERRAT"), "Sede Monserrat", emptyList()))
    }

    private fun tripWithContact(time: LocalTime = LocalTime.of(22, 15)) = trip(time = time).let {
        it.copy(
            driver = it.driver.copy(phone = "+5491155550001"),
            vehicle = it.vehicle.copy(plate = "AB123CD"),
        )
    }

    private fun TestScope.viewModel(): MyTripViewModel {
        val viewModel = MyTripViewModel(
            savedStateHandle = SavedStateHandle(mapOf(MyTripViewModel.TRIP_ID_KEY to TRIP_ID.value)),
            observeTripDetail = ObserveTripDetailUseCase(trips, reservations, profiles, clock),
            observeCampuses = ObserveCampusesUseCase(campuses),
            observeConnectivity = ObserveConnectivityUseCase(network),
            refreshTripDetail = RefreshTripDetailUseCase(trips),
            cancelReservation = CancelReservationUseCase(trips, reservations, clock),
            dismissRejection = DismissReservationRejectionUseCase(reservations),
            clock = clock,
        )
        // uiState is WhileSubscribed: someone has to collect it, like the screen does
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { viewModel.uiState.collect {} }
        return viewModel
    }

    private fun MyTripViewModel.content(): MyTripContent = (uiState.value.content as ContentState.Success).data

    private fun MyTripViewModel.detail(): TripDetail = content().detail

    private fun reserve(status: ReservationStatus) {
        reservations.reservations.value = listOf(reservation(status))
    }

    @Test
    fun `muestra el viaje guardado con la sede y la reserva`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.ACEPTADA)
        val viewModel = viewModel()

        assertEquals(PassengerTripStage.CONFIRMED, viewModel.content().stage)
        assertEquals(ReservationStatus.ACEPTADA, viewModel.detail().myReservation?.status)
    }

    @Test
    fun `la sede y el dia de hoy llegan resueltos al estado`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.ACEPTADA)
        val viewModel = viewModel()

        assertEquals("Sede Monserrat", viewModel.content().campusName)
        assertEquals(LocalDate.of(2026, 11, 20), viewModel.content().today)
    }

    @Test
    fun `con conexion el estado no marca sin conexion`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.ACEPTADA)

        assertFalse(viewModel().uiState.value.isOffline)
    }

    @Test
    fun `una reserva pendiente no entrega el telefono ni la patente`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.PENDIENTE)
        val viewModel = viewModel()

        assertEquals(PassengerTripStage.PENDING, viewModel.content().stage)
        assertFalse(viewModel.content().isAccepted)
        assertNull(viewModel.content().contactPhone)
        assertNull(viewModel.content().trip.vehicle.plate)
        viewModel.effects.test {
            viewModel.onAction(MyTripAction.CallDriver)
            viewModel.onAction(MyTripAction.MessageDriver)
            expectNoEvents()
        }
    }

    @Test
    fun `con la reserva aceptada llamar y escribir por whatsapp piden abrir las apps`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reserve(ReservationStatus.ACEPTADA)
            val viewModel = viewModel()

            viewModel.effects.test {
                viewModel.onAction(MyTripAction.CallDriver)
                assertEquals(MyTripEffect.Dial("+5491155550001"), awaitItem())
                viewModel.onAction(MyTripAction.MessageDriver)
                assertEquals(MyTripEffect.OpenWhatsApp("+5491155550001"), awaitItem())
            }
        }

    @Test
    fun `una reserva rechazada no entrega el telefono`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.RECHAZADA)
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(MyTripAction.CallDriver)
            expectNoEvents()
        }
        assertEquals(PassengerTripStage.REJECTED, viewModel.content().stage)
    }

    @Test
    fun `cancelar abre el dialogo y no guarda nada`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.ACEPTADA)
        val viewModel = viewModel()

        viewModel.onAction(MyTripAction.AskCancel)

        assertTrue(viewModel.uiState.value.isConfirmingCancel)
        assertTrue(reservations.calls.none { it.startsWith("cancel") })
    }

    @Test
    fun `volver cierra el dialogo sin cancelar`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.ACEPTADA)
        val viewModel = viewModel()
        viewModel.onAction(MyTripAction.AskCancel)

        viewModel.onAction(MyTripAction.DismissCancel)

        assertFalse(viewModel.uiState.value.isConfirmingCancel)
        assertTrue(reservations.calls.none { it.startsWith("cancel") })
    }

    @Test
    fun `confirmar guarda la cancelacion y vuelve al inicio con el aviso`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.ACEPTADA)
        val viewModel = viewModel()
        viewModel.onAction(MyTripAction.AskCancel)

        viewModel.effects.test {
            viewModel.onAction(MyTripAction.ConfirmCancel)
            assertEquals(MyTripEffect.NavigateToHome(R.string.detail_cancel_done), awaitItem())
        }
        assertEquals(listOf("cancel:res-1"), reservations.calls)
        assertFalse(viewModel.uiState.value.isConfirmingCancel)
        assertFalse(viewModel.uiState.value.isCancelling)
    }

    @Test
    fun `cancelar una solicitud pendiente avisa que cancelaste la solicitud`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.PENDIENTE)
        val viewModel = viewModel()
        viewModel.onAction(MyTripAction.AskCancel)

        viewModel.effects.test {
            viewModel.onAction(MyTripAction.ConfirmCancel)
            assertEquals(MyTripEffect.NavigateToHome(R.string.passenger_home_cancel_done), awaitItem())
        }
    }

    @Test
    fun `sin conexion la cancelacion se guarda igual en el telefono`() = runTest(mainDispatcherRule.testDispatcher) {
        network.setOnline(false)
        reserve(ReservationStatus.ACEPTADA)
        val viewModel = viewModel()
        viewModel.onAction(MyTripAction.AskCancel)

        viewModel.effects.test {
            viewModel.onAction(MyTripAction.ConfirmCancel)
            assertEquals(MyTripEffect.NavigateToHome(R.string.detail_cancel_done), awaitItem())
        }
        assertTrue(viewModel.uiState.value.isOffline)
        assertEquals(listOf("cancel:res-1"), reservations.calls)
    }

    @Test
    fun `un viaje que ya empezo no se puede cancelar ni abre el dialogo`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(tripWithContact(time = LocalTime.of(17, 30)))
        reserve(ReservationStatus.ACEPTADA)
        val viewModel = viewModel()

        viewModel.onAction(MyTripAction.AskCancel)
        assertFalse(viewModel.uiState.value.isConfirmingCancel)

        viewModel.effects.test {
            viewModel.onAction(MyTripAction.ConfirmCancel)
            assertEquals(MyTripEffect.ShowMessage(R.string.change_block_cancel_departed), awaitItem())
        }
        assertTrue(reservations.calls.none { it.startsWith("cancel") })
    }

    @Test
    fun `buscar otros viajes lleva al inicio sin aviso`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.RECHAZADA)
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(MyTripAction.FindOtherTrips)
            assertEquals(MyTripEffect.NavigateToHome(), awaitItem())
        }
    }

    @Test
    fun `muestra el motivo de un rechazo del servidor hasta que se descarta`() = runTest(mainDispatcherRule.testDispatcher) {
        reserve(ReservationStatus.ACEPTADA)
        reservations.rejections.value = mapOf(ReservationId("res-1") to ReservationRejection.TRIP_ALREADY_DEPARTED)
        val viewModel = viewModel()
        assertEquals(ReservationRejection.TRIP_ALREADY_DEPARTED, viewModel.detail().rejection)

        viewModel.onAction(MyTripAction.DismissRejection)

        assertNull(viewModel.detail().rejection)
    }

    @Test
    fun `sin conexion el viaje guardado se sigue viendo con el contacto`() = runTest(mainDispatcherRule.testDispatcher) {
        network.setOnline(false)
        trips.refreshTripResult = AppResult.Failure(DataError.NO_CONNECTION)
        reserve(ReservationStatus.ACEPTADA)

        val viewModel = viewModel()

        assertTrue(viewModel.uiState.value.isOffline)
        assertEquals(TRIP_ID, viewModel.content().trip.id)
        assertEquals("+5491155550001", viewModel.content().contactPhone)
    }

    @Test
    fun `un viaje que no esta ni en el telefono ni en el servidor no se encuentra`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = emptyList()
        trips.refreshTripResult = AppResult.Failure(DataError.NOT_FOUND)

        assertEquals(
            ContentState.Error(R.string.detail_not_found, canRetry = false),
            viewModel().uiState.value.content,
        )
    }

    @Test
    fun `sin conexion y sin el viaje guardado muestra el error para reintentar`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = emptyList()
        trips.refreshTripResult = AppResult.Failure(DataError.NO_CONNECTION)

        val content = viewModel().uiState.value.content

        assertTrue(content is ContentState.Error && content.canRetry)
    }
}
