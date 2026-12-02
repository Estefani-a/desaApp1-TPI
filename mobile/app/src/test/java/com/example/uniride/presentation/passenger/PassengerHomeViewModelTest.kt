package com.example.uniride.presentation.passenger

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
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationRejection
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.reservation.CancelReservationUseCase
import com.example.uniride.domain.usecase.reservation.DismissEndedReservationUseCase
import com.example.uniride.domain.usecase.reservation.DismissReservationRejectionUseCase
import com.example.uniride.domain.usecase.reservation.ObserveMyActiveTripUseCase
import com.example.uniride.domain.usecase.trip.RefreshMyTripsUseCase
import com.example.uniride.fake.FakeCampusRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.TripProgressStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Start of the passenger (RF04) with the offline scenarios of 12.1. */
class PassengerHomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val trips = FakeTripRepository(listOf(trip()))
    private val reservations = FakeReservationRepository(currentUserId = PASSENGER_ID.value)
    private val campuses = FakeCampusRepository().apply {
        campuses.value = listOf(Campus(CampusCode("MONSERRAT"), "Sede Monserrat", emptyList()))
    }
    private val network = FakeNetworkMonitor(initialOnline = true)
    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))

    private fun TestScope.viewModel(clock: Clock = this@PassengerHomeViewModelTest.clock): PassengerHomeViewModel {
        val viewModel = PassengerHomeViewModel(
            observeMyActiveTrip = ObserveMyActiveTripUseCase(trips, reservations, clock),
            observeCampuses = ObserveCampusesUseCase(campuses),
            observeConnectivity = ObserveConnectivityUseCase(network),
            refreshMyTrips = RefreshMyTripsUseCase(trips, reservations),
            dismissRejection = DismissReservationRejectionUseCase(reservations),
            dismissEnded = DismissEndedReservationUseCase(reservations),
            cancelReservation = CancelReservationUseCase(trips, reservations, clock),
            clock = clock,
        )
        // uiState is WhileSubscribed: someone has to collect it, like the screen does
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { viewModel.uiState.collect {} }
        return viewModel
    }

    private fun PassengerHomeViewModel.content(): PassengerHomeContent =
        (uiState.value.content as ContentState.Success).data

    @Test
    fun `sin reservas activas no hay viaje arriba del feed`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.CANCELADA))

        assertEquals(ContentState.Empty, viewModel().uiState.value.content)
    }

    @Test
    fun `muestra el proximo viaje con el estado de la solicitud y la sede`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE))
        reservations.pendingIds.value = setOf(ReservationId("res-1"))

        val content = viewModel().content()

        assertEquals(TRIP_ID, content.myTrip.trip.id)
        assertEquals(ReservationStatus.PENDIENTE, content.myTrip.reservation.status)
        assertTrue(content.myTrip.isPendingSync)
        assertEquals("Sede Monserrat", content.campusName)
    }

    @Test
    fun `tocar el viaje abre mi viaje`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(PassengerHomeAction.OpenMyTrip)
            assertEquals(PassengerHomeEffect.NavigateToMyTrip(TRIP_ID.value), awaitItem())
        }
    }

    @Test
    fun `el aviso de un rechazo se descarta`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        reservations.rejections.value = mapOf(ReservationId("res-1") to ReservationRejection.TRIP_ALREADY_DEPARTED)
        val viewModel = viewModel()

        viewModel.onAction(PassengerHomeAction.DismissRejection)

        assertNull(viewModel.content().myTrip.rejection)
    }

    @Test
    fun `sin viaje guardado un error del servidor se puede reintentar`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.refreshMyTripsResult = AppResult.Failure(DataError.SERVER)

        assertEquals(ContentState.Error(R.string.common_error_server), viewModel().uiState.value.content)
    }

    @Test
    fun `con un viaje en pantalla un error del servidor es un aviso`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        val viewModel = viewModel()
        trips.refreshMyTripsResult = AppResult.Failure(DataError.SERVER)

        viewModel.effects.test {
            viewModel.onAction(PassengerHomeAction.Refresh)
            assertEquals(PassengerHomeEffect.ShowMessage(R.string.common_error_server), awaitItem())
        }
        assertEquals(TRIP_ID, viewModel.content().myTrip.trip.id)
    }

    @Test
    fun `sin conexion el viaje guardado se sigue viendo sin aviso`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        network.setOnline(false)
        trips.refreshMyTripsResult = AppResult.Failure(DataError.NO_CONNECTION)
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(PassengerHomeAction.Refresh)
            expectNoEvents()
        }
        assertTrue(viewModel.uiState.value.isOffline)
        assertEquals(TRIP_ID, viewModel.content().myTrip.trip.id)
    }

    private val withPhone = trip().let { it.copy(driver = it.driver.copy(phone = "+5491155550000")) }

    @Test
    fun `una solicitud pendiente es la tarjeta B4 en la etapa solicitado`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE))

        val content = viewModel().content()

        assertEquals(PassengerTripStage.PENDING, content.stage)
        assertEquals(TripProgressStep.REQUESTED, content.step)
    }

    @Test
    fun `una reserva aceptada es la tarjeta B5 en la etapa confirmado`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))

        val content = viewModel().content()

        assertEquals(PassengerTripStage.CONFIRMED, content.stage)
        assertEquals(TripProgressStep.CONFIRMED, content.step)
    }

    @Test
    fun `una reserva aceptada de un viaje que ya salio esta en viaje`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(time = java.time.LocalTime.of(17, 0)))
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))

        assertEquals(TripProgressStep.IN_TRIP, viewModel().content().step)
    }

    @Test
    fun `una solicitud rechazada es la tarjeta B7 y Buscar otros viajes la oculta`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.RECHAZADA))
        val viewModel = viewModel()

        assertEquals(PassengerTripStage.REJECTED, viewModel.content().stage)

        viewModel.onAction(PassengerHomeAction.DismissEnded)

        assertEquals(ContentState.Empty, viewModel.uiState.value.content)
    }

    @Test
    fun `Buscar otros viajes guarda el descarte para que no vuelva al reabrir`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.RECHAZADA))

        viewModel().onAction(PassengerHomeAction.DismissEnded)

        assertEquals(setOf(ReservationId("res-1")), reservations.dismissedEnded.value)
        assertEquals(ContentState.Empty, viewModel().uiState.value.content)
    }

    @Test
    fun `descartar el rechazo de un viaje deja ver el rechazo de otro`() = runTest(mainDispatcherRule.testDispatcher) {
        val other = trip(date = LocalDate.of(2026, 11, 21)).copy(id = TripId("otro"))
        trips.trips.value = listOf(trip(), other)
        reservations.reservations.value = listOf(
            reservation(ReservationStatus.RECHAZADA),
            reservation(ReservationStatus.RECHAZADA).copy(id = ReservationId("res-otro"), tripId = TripId("otro")),
        )
        val viewModel = viewModel()
        assertEquals(TRIP_ID, viewModel.content().myTrip.trip.id)

        viewModel.onAction(PassengerHomeAction.DismissEnded)

        assertEquals(TripId("otro"), viewModel.content().myTrip.trip.id)
    }

    @Test
    fun `Buscar otros viajes solo descarta viajes que ya terminaron`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
        val viewModel = viewModel()

        viewModel.onAction(PassengerHomeAction.DismissEnded)

        assertTrue(reservations.dismissedEnded.value.isEmpty())
    }

    @Test
    fun `un viaje cancelado por el conductor es la variante de B7`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(status = TripStatus.CANCELADO))
        reservations.reservations.value = listOf(reservation(ReservationStatus.CANCELADA))

        assertEquals(PassengerTripStage.TRIP_CANCELLED, viewModel().content().stage)
    }

    @Test
    fun `cancelar pide confirmacion y Volver no cancela`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE))
        val viewModel = viewModel()

        viewModel.onAction(PassengerHomeAction.AskCancel)
        assertTrue(viewModel.uiState.value.isConfirmingCancel)

        viewModel.onAction(PassengerHomeAction.DismissCancel)

        assertFalse(viewModel.uiState.value.isConfirmingCancel)
        assertTrue(reservations.calls.none { it.startsWith("cancel") })
    }

    @Test
    fun `confirmar la cancelacion cancela la solicitud y avisa`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE))
        val viewModel = viewModel()
        viewModel.onAction(PassengerHomeAction.AskCancel)

        viewModel.effects.test {
            viewModel.onAction(PassengerHomeAction.ConfirmCancel)
            assertEquals(PassengerHomeEffect.ShowMessage(R.string.passenger_home_cancel_done), awaitItem())
        }
        assertTrue("cancel:res-1" in reservations.calls)
        assertFalse(viewModel.uiState.value.isConfirmingCancel)
    }

    @Test
    fun `si el conductor acepto mientras el dialogo estaba abierto no se cancela la reserva`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE))
            val viewModel = viewModel()
            viewModel.onAction(PassengerHomeAction.AskCancel)
            reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))

            viewModel.effects.test {
                viewModel.onAction(PassengerHomeAction.ConfirmCancel)
                assertEquals(PassengerHomeEffect.ShowMessage(R.string.passenger_home_cancel_answered), awaitItem())
            }
            assertTrue(reservations.calls.none { it.startsWith("cancel") })
        }

    @Test
    fun `llamar y escribir por WhatsApp usan el telefono del conductor si la reserva esta aceptada`() =
        runTest(mainDispatcherRule.testDispatcher) {
            trips.trips.value = listOf(withPhone)
            reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA))
            val viewModel = viewModel()

            viewModel.effects.test {
                viewModel.onAction(PassengerHomeAction.CallDriver)
                assertEquals(PassengerHomeEffect.Dial("+5491155550000"), awaitItem())
                viewModel.onAction(PassengerHomeAction.MessageDriver)
                assertEquals(PassengerHomeEffect.OpenWhatsApp("+5491155550000"), awaitItem())
            }
        }

    @Test
    fun `con la solicitud pendiente no se ofrece el telefono aunque el viaje lo tenga`() =
        runTest(mainDispatcherRule.testDispatcher) {
            trips.trips.value = listOf(withPhone)
            reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE))
            val viewModel = viewModel()

            viewModel.effects.test {
                viewModel.onAction(PassengerHomeAction.CallDriver)
                expectNoEvents()
            }
        }
}
