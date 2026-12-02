package com.example.uniride.presentation.reservations

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.DomainFixtures.DRIVER_ID
import com.example.uniride.domain.model.DomainFixtures.PASSENGER_ID
import com.example.uniride.domain.model.DomainFixtures.TRIP_ID
import com.example.uniride.domain.model.DomainFixtures.reservation
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationRejection
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.reservation.DismissReservationRejectionUseCase
import com.example.uniride.domain.usecase.reservation.DriverPanel
import com.example.uniride.domain.usecase.reservation.ObserveDriverPanelUseCase
import com.example.uniride.domain.usecase.reservation.RefreshDriverPanelUseCase
import com.example.uniride.domain.usecase.reservation.RespondToRequestUseCase
import com.example.uniride.domain.usecase.trip.CancelTripUseCase
import com.example.uniride.domain.usecase.trip.FinishTripUseCase
import com.example.uniride.fake.FakeCampusRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.common.AppMessages
import com.example.uniride.presentation.common.ContentState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** C4 Panel del conductor (RF04). "Now" is 2026-11-20 18:00 and the trip leaves at 22:15. */
class DriverPanelViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))

    private val trips = FakeTripRepository(listOf(trip()))
    private val reservations = FakeReservationRepository(
        initial = listOf(reservation(ReservationStatus.PENDIENTE)),
        currentUserId = DRIVER_ID.value,
    )
    private val campuses = FakeCampusRepository().apply {
        campuses.value = listOf(Campus(CampusCode("MONSERRAT"), "Sede Monserrat", emptyList()))
    }
    private val network = FakeNetworkMonitor(initialOnline = true)
    private val appMessages = AppMessages()

    private fun TestScope.viewModel(): DriverPanelViewModel {
        val viewModel = DriverPanelViewModel(
            tripIdValue = TRIP_ID.value,
            observeDriverPanel = ObserveDriverPanelUseCase(trips, reservations, clock),
            observeCampuses = ObserveCampusesUseCase(campuses),
            observeConnectivity = ObserveConnectivityUseCase(network),
            refreshDriverPanel = RefreshDriverPanelUseCase(trips, reservations),
            respondToRequest = RespondToRequestUseCase(trips, reservations, clock),
            finishTrip = FinishTripUseCase(trips),
            cancelTrip = CancelTripUseCase(trips),
            dismissRejection = DismissReservationRejectionUseCase(reservations),
            appMessages = appMessages,
        )
        // uiState is WhileSubscribed: someone has to collect it, like the screen does
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { viewModel.uiState.collect {} }
        return viewModel
    }

    private fun DriverPanelViewModel.panel(): DriverPanel = (uiState.value.content as ContentState.Success).data

    @Test
    fun `muestra las solicitudes del viaje`() = runTest(mainDispatcherRule.testDispatcher) {
        val panel = viewModel().panel()

        assertEquals(listOf("res-1"), panel.requests.map { it.reservation.id.value })
        assertTrue(panel.requests.single().canBeAnswered)
    }

    @Test
    fun `aceptar una solicitud la guarda y lo avisa`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.Accept("res-1"))
            assertEquals(DriverPanelEffect.ShowMessage(R.string.driver_panel_accepted), awaitItem())
        }
        assertEquals(listOf("accept:res-1"), reservations.calls.filterNot { it.startsWith("refresh") })
        assertNull(viewModel.uiState.value.answeringId)
    }

    @Test
    fun `rechazar una solicitud la guarda y lo avisa`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.AskReject("res-1"))

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.ConfirmReject)
            assertEquals(DriverPanelEffect.ShowMessage(R.string.driver_panel_rejected), awaitItem())
        }
        assertEquals(listOf("reject:res-1"), reservations.calls.filterNot { it.startsWith("refresh") })
        assertNull(viewModel.uiState.value.rejectingId)
    }

    @Test
    fun `tocar Rechazar solo pide confirmacion y no responde`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.onAction(DriverPanelAction.AskReject("res-1"))

        assertEquals("res-1", viewModel.uiState.value.rejectingId)
        assertEquals("res-1", viewModel.uiState.value.rejectingRequest?.reservation?.id?.value)
        assertTrue(reservations.calls.none { it.startsWith("reject") })
    }

    @Test
    fun `cancelar la confirmacion deja la solicitud como estaba`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.AskReject("res-1"))

        viewModel.onAction(DriverPanelAction.DismissReject)

        assertNull(viewModel.uiState.value.rejectingId)
        assertTrue(reservations.calls.none { it.startsWith("reject") })
        assertTrue(viewModel.panel().requests.single().canBeAnswered)
    }

    @Test
    fun `confirmar sin haber pedido rechazar no hace nada`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.onAction(DriverPanelAction.ConfirmReject)

        assertTrue(reservations.calls.none { it.startsWith("reject") })
    }

    @Test
    fun `abrir el perfil lo muestra y cerrarlo lo oculta`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.onAction(DriverPanelAction.OpenProfile("res-1"))
        assertEquals("res-1", viewModel.uiState.value.profileRequest?.reservation?.id?.value)

        viewModel.onAction(DriverPanelAction.CloseProfile)
        assertNull(viewModel.uiState.value.profileRequest)
    }

    @Test
    fun `aceptar desde el perfil cierra la hoja y acepta`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.OpenProfile("res-1"))

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.Accept("res-1"))
            assertEquals(DriverPanelEffect.ShowMessage(R.string.driver_panel_accepted), awaitItem())
        }
        assertNull(viewModel.uiState.value.profileId)
    }

    @Test
    fun `rechazar desde el perfil cierra la hoja y pide confirmacion`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.OpenProfile("res-1"))

        viewModel.onAction(DriverPanelAction.AskReject("res-1"))

        assertNull(viewModel.uiState.value.profileId)
        assertEquals("res-1", viewModel.uiState.value.rejectingId)
    }

    @Test
    fun `usa el nombre de la sede y no el codigo`() = runTest(mainDispatcherRule.testDispatcher) {
        assertEquals("Sede Monserrat", viewModel().uiState.value.campusNames[CampusCode("MONSERRAT")])
    }

    @Test
    fun `el telefono solo se usa con la reserva aceptada (RNF07)`() = runTest(mainDispatcherRule.testDispatcher) {
        val withPhone = Participant(PASSENGER_ID, "Martin G.", null, phone = "+5491155550002")
        reservations.reservations.value = listOf(
            reservation(ReservationStatus.PENDIENTE).copy(passenger = withPhone),
            reservation(ReservationStatus.ACEPTADA).copy(id = ReservationId("res-2"), passenger = withPhone),
        )
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.Call("res-1"))
            viewModel.onAction(DriverPanelAction.Message("res-1"))
            expectNoEvents()

            viewModel.onAction(DriverPanelAction.Call("res-2"))
            assertEquals(DriverPanelEffect.Dial("+5491155550002"), awaitItem())
            viewModel.onAction(DriverPanelAction.Message("res-2"))
            assertEquals(DriverPanelEffect.OpenWhatsApp("+5491155550002"), awaitItem())
        }
    }

    @Test
    fun `un viaje completo se puede finalizar y uno con lugares antes de salir no`() =
        runTest(mainDispatcherRule.testDispatcher) {
            assertFalse(viewModel().panel().canBeFinished)

            trips.trips.value = listOf(trip(status = TripStatus.COMPLETO, availableSeats = 0))

            assertTrue(viewModel().panel().canBeFinished)
        }

    @Test
    fun `finalizar pide confirmacion y no llama al servidor hasta confirmar`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(status = TripStatus.COMPLETO, availableSeats = 0))
        val viewModel = viewModel()

        viewModel.onAction(DriverPanelAction.AskFinish)
        assertTrue(viewModel.uiState.value.isConfirmingFinish)
        assertTrue(trips.finishedTrips.isEmpty())

        viewModel.onAction(DriverPanelAction.DismissFinish)
        assertFalse(viewModel.uiState.value.isConfirmingFinish)
        assertTrue(trips.finishedTrips.isEmpty())
    }

    @Test
    fun `confirmar finalizar llama al servidor, lo avisa y termina`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(status = TripStatus.COMPLETO, availableSeats = 0))
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.AskFinish)

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.ConfirmFinish)
            assertEquals(DriverPanelEffect.TripFinished, awaitItem())
        }
        assertEquals(listOf(TRIP_ID), trips.finishedTrips)
        assertFalse(viewModel.uiState.value.isConfirmingFinish)
        assertFalse(viewModel.uiState.value.isFinishing)
    }

    @Test
    fun `finalizar manda Viaje finalizado al shell y no a la pantalla que puede irse`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(status = TripStatus.COMPLETO, availableSeats = 0))
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.AskFinish)

        viewModel.onAction(DriverPanelAction.ConfirmFinish)

        assertEquals(R.string.driver_panel_finished, appMessages.messages.first())
    }

    @Test
    fun `finalizar sin conexion avisa el error y el viaje sigue igual`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(status = TripStatus.COMPLETO, availableSeats = 0))
        trips.finishResult = AppResult.Failure(DataError.NO_CONNECTION)
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.ConfirmFinish)
            assertEquals(DriverPanelEffect.ShowMessage(R.string.common_error_no_connection), awaitItem())
            expectNoEvents()
        }
        assertFalse(viewModel.uiState.value.isFinishing)
    }

    @Test
    fun `un viaje abierto o completo que todavia no salio se puede cancelar`() = runTest(mainDispatcherRule.testDispatcher) {
        assertTrue(viewModel().panel().canBeCancelled)

        trips.trips.value = listOf(trip(status = TripStatus.COMPLETO, availableSeats = 0))

        assertTrue(viewModel().panel().canBeCancelled)
    }

    @Test
    fun `un viaje que ya salio, termino, se cancelo o no esta sincronizado no se puede cancelar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            trips.trips.value = listOf(trip(time = LocalTime.of(17, 30)))
            assertFalse(viewModel().panel().canBeCancelled)

            trips.trips.value = listOf(trip(status = TripStatus.FINALIZADO))
            assertFalse(viewModel().panel().canBeCancelled)

            trips.trips.value = listOf(trip(status = TripStatus.CANCELADO))
            assertFalse(viewModel().panel().canBeCancelled)

            trips.trips.value = listOf(trip())
            trips.pendingTripIds.value = setOf(TRIP_ID)
            assertFalse(viewModel().panel().canBeCancelled)
        }

    @Test
    fun `cancelar pide confirmacion y no llama al servidor hasta confirmar`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.onAction(DriverPanelAction.AskCancel)
        assertTrue(viewModel.uiState.value.isConfirmingCancel)
        assertTrue(trips.cancelledTrips.isEmpty())

        viewModel.onAction(DriverPanelAction.DismissCancel)
        assertFalse(viewModel.uiState.value.isConfirmingCancel)
        assertTrue(trips.cancelledTrips.isEmpty())
    }

    @Test
    fun `si el viaje ya salio no se abre el dialogo de cancelar`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(time = LocalTime.of(17, 30)))
        val viewModel = viewModel()

        viewModel.onAction(DriverPanelAction.AskCancel)

        assertFalse(viewModel.uiState.value.isConfirmingCancel)
    }

    @Test
    fun `confirmar cancelar llama al servidor, lo avisa y cierra el panel`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.AskCancel)

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.ConfirmCancel)
            assertEquals(DriverPanelEffect.TripCancelled, awaitItem())
        }
        assertEquals(listOf(TRIP_ID), trips.cancelledTrips)
        assertEquals(R.string.driver_panel_cancelled, appMessages.messages.first())
        assertFalse(viewModel.uiState.value.isConfirmingCancel)
        assertFalse(viewModel.uiState.value.isCancelling)
    }

    @Test
    fun `cancelar sin conexion avisa el error y el viaje sigue igual`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.cancelResult = AppResult.Failure(DataError.NO_CONNECTION)
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.AskCancel)

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.ConfirmCancel)
            assertEquals(DriverPanelEffect.ShowMessage(R.string.common_error_no_connection), awaitItem())
            expectNoEvents()
        }
        assertFalse(viewModel.uiState.value.isCancelling)
        assertFalse(viewModel.uiState.value.isConfirmingCancel)
        assertEquals(TripStatus.ABIERTO, viewModel.panel().trip.status)
    }

    @Test
    fun `si el viaje cambio con el dialogo abierto no se cancela y se dice por que`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()
        viewModel.onAction(DriverPanelAction.AskCancel)
        trips.trips.value = listOf(trip(status = TripStatus.FINALIZADO))

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.ConfirmCancel)
            assertEquals(DriverPanelEffect.ShowMessage(R.string.driver_panel_cancel_not_allowed), awaitItem())
        }
        assertTrue(trips.cancelledTrips.isEmpty())
        assertFalse(viewModel.uiState.value.isConfirmingCancel)
    }

    @Test
    fun `un 409 del servidor al cancelar dice que el viaje ya no se puede cancelar`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.cancelResult = AppResult.Failure(DataError.CONFLICT)
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.ConfirmCancel)
            assertEquals(DriverPanelEffect.ShowMessage(R.string.driver_panel_cancel_not_allowed), awaitItem())
        }
    }

    @Test
    fun `mientras se cancela un segundo toque no cancela dos veces`() = runTest(mainDispatcherRule.testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        trips.cancelGate = gate
        val viewModel = viewModel()

        viewModel.onAction(DriverPanelAction.ConfirmCancel)
        assertTrue(viewModel.uiState.value.isCancelling)
        viewModel.onAction(DriverPanelAction.ConfirmCancel)
        viewModel.onAction(DriverPanelAction.AskCancel)
        assertFalse(viewModel.uiState.value.isConfirmingCancel)

        gate.complete(Unit)
        assertEquals(listOf(TRIP_ID), trips.cancelledTrips)
        assertFalse(viewModel.uiState.value.isCancelling)
    }

    @Test
    fun `un viaje que el servidor no tiene todavia marca el panel como pendiente de sincronizar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            trips.pendingTripIds.value = setOf(TRIP_ID)

            val panel = viewModel().panel()

            assertTrue(panel.isTripPendingSync)
            assertFalse(panel.canBeFinished)
        }

    @Test
    fun `una respuesta guardada sin sincronizar se marca en la solicitud`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.onAction(DriverPanelAction.Accept("res-1"))

        assertTrue(viewModel.panel().confirmed.single().isPendingSync)
        assertTrue(viewModel.panel().pendingRequests.isEmpty())
    }

    @Test
    fun `sin vacantes no se acepta y se dice por que`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(availableSeats = 0))
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.Accept("res-1"))
            assertEquals(DriverPanelEffect.ShowMessage(R.string.change_block_no_seats), awaitItem())
        }
        assertTrue(reservations.calls.none { it.startsWith("accept") })
    }

    @Test
    fun `despues de la salida no se responde`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = listOf(trip(time = LocalTime.of(17, 30)))
        val viewModel = viewModel()

        assertTrue(viewModel.panel().hasStarted)
        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.Accept("res-1"))
            assertEquals(DriverPanelEffect.ShowMessage(R.string.change_block_respond_departed), awaitItem())
        }
    }

    @Test
    fun `el aviso de un rechazo del servidor se descarta`() = runTest(mainDispatcherRule.testDispatcher) {
        reservations.rejections.value = mapOf(ReservationId("res-1") to ReservationRejection.NO_SEATS)
        val viewModel = viewModel()
        assertEquals(ReservationRejection.NO_SEATS, viewModel.panel().requests.single().rejection)

        viewModel.onAction(DriverPanelAction.DismissRejection("res-1"))

        assertNull(viewModel.panel().requests.single().rejection)
    }

    @Test
    fun `tocar el viaje abre su detalle`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onAction(DriverPanelAction.OpenTrip)
            assertEquals(DriverPanelEffect.NavigateToTrip(TRIP_ID.value), awaitItem())
        }
    }

    @Test
    fun `sin el viaje guardado y sin conexion muestra el error para reintentar`() = runTest(mainDispatcherRule.testDispatcher) {
        trips.trips.value = emptyList()
        trips.refreshTripResult = AppResult.Failure(DataError.NO_CONNECTION)

        val content = viewModel().uiState.value.content

        assertTrue(content is ContentState.Error && content.canRetry)
    }
}
