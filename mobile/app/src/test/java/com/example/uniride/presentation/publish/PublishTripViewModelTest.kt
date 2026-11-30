package com.example.uniride.presentation.publish

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.data.push.InMemoryNotificationPromptTrigger
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.repository.NotificationPromptReason
import com.example.uniride.domain.usecase.push.RequestNotificationPromptUseCase
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.campus.RefreshCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.trip.PublishTripUseCase
import com.example.uniride.fake.FakeCampusRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.FakeTripRepository
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.fake.sampleUser
import com.example.uniride.presentation.common.ContentState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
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

/** C2 Publicar un viaje (RF02). "Now" is 2026-11-20 18:00 in Buenos Aires. */
class PublishTripViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))

    private val monserrat = CampusCode("MONSERRAT")
    private val belgrano = CampusCode("BELGRANO")
    private val serverCampuses = listOf(
        Campus(monserrat, "Sede Monserrat", listOf("Salida Lima 717", "Av. Independencia 1000")),
        Campus(belgrano, "Sede Belgrano", listOf("Puerta Zapiola")),
    )

    private val trips = FakeTripRepository()
    private val campuses = FakeCampusRepository(serverCampuses)
    private val network = FakeNetworkMonitor(initialOnline = true)
    private val profiles = FakeProfileRepository(
        sampleUser(
            profile = Profile(
                fullName = "Nicolás Benítez",
                career = "Ingeniería en Informática",
                phone = "+5491155550000",
                preferredMode = PreferredMode.CONDUCTOR,
                vehicle = Vehicle("Fiat", "Cronos", "Blanco", "AE456FG"),
            ),
        ),
    )

    private val promptTrigger = InMemoryNotificationPromptTrigger()

    private fun viewModel() = PublishTripViewModel(
        observeCampuses = ObserveCampusesUseCase(campuses),
        refreshCampuses = RefreshCampusesUseCase(campuses),
        publishTrip = PublishTripUseCase(trips, campuses, clock),
        observeConnectivity = ObserveConnectivityUseCase(network),
        observeCurrentUser = ObserveCurrentUserUseCase(profiles),
        requestNotificationPrompt = RequestNotificationPromptUseCase(promptTrigger),
        clock = clock,
    )

    /** The view model with its state being collected, as a screen would. */
    private fun TestScope.collectedViewModel(): PublishTripViewModel {
        val viewModel = viewModel()
        // uiState is WhileSubscribed: someone has to collect it, like the screen does
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { viewModel.uiState.collect {} }
        return viewModel
    }

    private fun PublishTripViewModel.fillValidForm() {
        onAction(PublishTripAction.SelectCampus(monserrat))
        onAction(PublishTripAction.SelectMeetingPoint("Salida Lima 717"))
        onAction(PublishTripAction.ChangeNeighborhood("Ramos Mejía"))
        onAction(PublishTripAction.ChangeDepartureDate(LocalDate.of(2026, 11, 21)))
        onAction(PublishTripAction.ChangeDepartureTime(LocalTime.of(9, 0)))
        onAction(PublishTripAction.ChangeContribution("3500"))
    }

    /** C2 "Revisar publicación" and then C3 "Publicar viaje". */
    private fun PublishTripViewModel.reviewAndPublish() {
        onAction(PublishTripAction.Review)
        onAction(PublishTripAction.Publish)
    }

    @Test
    fun `publicar un viaje válido emite el efecto de publicado y guarda el borrador`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()

        viewModel.effects.test {
            viewModel.reviewAndPublish()
            assertEquals(PublishTripEffect.Published(R.string.publish_success), awaitItem())
        }

        val draft = trips.publishedDrafts.single()
        assertEquals(monserrat, draft.campus)
        assertEquals(Direction.VUELTA, draft.route.direction)
        assertEquals("Salida Lima 717", draft.route.meetingPoint)
        assertEquals("Ramos Mejía", draft.route.destinationNeighborhood)
        assertNull(draft.route.destinationReference)
        assertEquals(3500, draft.contributionPerSeat)
        assertEquals(PublishTripForm.DEFAULT_SEATS, draft.totalSeats)
    }

    @Test
    fun `publicar sin conexión avisa que se publicará cuando vuelva la conexión`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        network.setOnline(false)

        viewModel.effects.test {
            viewModel.reviewAndPublish()
            assertEquals(PublishTripEffect.Published(R.string.publish_success_offline), awaitItem())
        }
        assertEquals(1, trips.publishedDrafts.size)
        assertTrue(viewModel.uiState.value.isOffline)
    }

    @Test
    fun `los errores no se muestran antes de tocar publicar ni de dejar el campo`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()

        assertTrue(viewModel.uiState.value.errors.isEmpty())
    }

    @Test
    fun `al dejar un campo vacío se marca solo ese campo`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()

        viewModel.onAction(PublishTripAction.FieldLeft(PublishField.NEIGHBORHOOD))

        assertEquals(
            mapOf(PublishField.NEIGHBORHOOD to R.string.publish_error_neighborhood),
            viewModel.uiState.value.errors,
        )
    }

    @Test
    fun `revisar con el formulario vacío marca cada campo, no abre la revisión y no guarda nada`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()

        viewModel.onAction(PublishTripAction.Review)

        val state = viewModel.uiState.value
        assertEquals(
            mapOf(
                PublishField.CAMPUS to R.string.publish_error_campus,
                PublishField.MEETING_POINT to R.string.publish_error_meeting_point,
                PublishField.NEIGHBORHOOD to R.string.publish_error_neighborhood,
                PublishField.DEPARTURE to R.string.publish_error_departure_missing,
                PublishField.CONTRIBUTION to R.string.publish_error_contribution,
            ),
            state.errors,
        )
        assertFalse(state.isSubmitting)
        assertEquals(PublishStep.FORM, state.step)
        assertEquals(1, state.scrollToErrorRequest)
        assertTrue(trips.publishedDrafts.isEmpty())
    }

    @Test
    fun `una salida en el pasado se marca en el campo de la salida`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.onAction(PublishTripAction.ChangeDepartureDate(LocalDate.of(2026, 11, 20)))
        viewModel.onAction(PublishTripAction.ChangeDepartureTime(LocalTime.of(17, 0)))

        viewModel.onAction(PublishTripAction.Review)

        assertEquals(
            mapOf(PublishField.DEPARTURE to R.string.publish_error_departure_past),
            viewModel.uiState.value.errors,
        )
        assertTrue(trips.publishedDrafts.isEmpty())
    }

    @Test
    fun `el aporte admite como máximo 6 dígitos y solo números`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()

        viewModel.onAction(PublishTripAction.ChangeContribution("12a3456789"))

        assertEquals("123456", viewModel.uiState.value.form.contribution)
    }

    @Test
    fun `con un aporte de 6 dígitos se puede publicar porque entra en un Int`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.onAction(PublishTripAction.ChangeContribution("999999"))

        viewModel.effects.test {
            viewModel.reviewAndPublish()
            awaitItem()
        }

        assertEquals(999_999, trips.publishedDrafts.single().contributionPerSeat)
    }

    @Test
    fun `si falta el vehículo muestra el mensaje del perfil y deja volver a intentar`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        trips.publishResult = AppResult.Failure(DataError.VALIDATION)

        viewModel.effects.test {
            viewModel.reviewAndPublish()
            assertEquals(PublishTripEffect.ShowMessage(R.string.publish_error_vehicle), awaitItem())
        }

        assertFalse(viewModel.uiState.value.isSubmitting)
        trips.publishResult = AppResult.Success(TripId("published-trip"))
        viewModel.effects.test {
            viewModel.reviewAndPublish()
            assertEquals(PublishTripEffect.Published(R.string.publish_success), awaitItem())
        }
    }

    @Test
    fun `una sesión vencida muestra el mensaje de sesión`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        trips.publishResult = AppResult.Failure(DataError.UNAUTHORIZED)

        viewModel.effects.test {
            viewModel.reviewAndPublish()
            assertEquals(PublishTripEffect.ShowMessage(R.string.common_error_unauthorized), awaitItem())
        }
    }

    @Test
    fun `cambiar de sede limpia el punto de encuentro`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        assertEquals("Salida Lima 717", viewModel.uiState.value.form.meetingPoint)

        viewModel.onAction(PublishTripAction.SelectCampus(belgrano))

        val state = viewModel.uiState.value
        assertNull(state.form.meetingPoint)
        assertEquals(listOf("Puerta Zapiola"), state.meetingPoints)
        assertFalse(PublishField.MEETING_POINT in state.errors)
    }

    @Test
    fun `no se puede publicar dos veces seguidas`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()

        viewModel.effects.test {
            viewModel.onAction(PublishTripAction.Review)
            viewModel.onAction(PublishTripAction.Publish)
            viewModel.onAction(PublishTripAction.Publish)
            assertEquals(PublishTripEffect.Published(R.string.publish_success), awaitItem())
            expectNoEvents()
        }

        assertEquals(1, trips.publishedDrafts.size)
        assertTrue(viewModel.uiState.value.isSubmitting)
    }

    @Test
    fun `con las sedes cargadas muestra el contenido`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()

        assertEquals(ContentState.Success(serverCampuses), viewModel.uiState.value.campuses)
    }

    @Test
    fun `sin sedes y sin conexión muestra el error y al reintentar carga las sedes`() = runTest(mainDispatcherRule.testDispatcher) {
        campuses.refreshResult = AppResult.Failure(DataError.NO_CONNECTION)
        network.setOnline(false)
        val viewModel = collectedViewModel()

        assertEquals(ContentState.Error(R.string.publish_campuses_offline), viewModel.uiState.value.campuses)

        campuses.refreshResult = AppResult.Success(Unit)
        network.setOnline(true)
        viewModel.onAction(PublishTripAction.RetryCampuses)

        assertEquals(ContentState.Success(serverCampuses), viewModel.uiState.value.campuses)
    }

    @Test
    fun `revisar con el formulario válido abre la revisión con el viaje y el vehículo, sin guardar`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()

        viewModel.onAction(PublishTripAction.Review)

        val state = viewModel.uiState.value
        assertEquals(PublishStep.REVIEW, state.step)
        val preview = state.preview!!
        assertEquals("Nicolás B.", preview.trip.driver.displayName)
        assertEquals("Ramos Mejía", preview.trip.route.destinationNeighborhood)
        assertEquals(3500, preview.trip.contributionPerSeat)
        assertEquals("Sede Monserrat", preview.campusName)
        assertEquals("AE456FG", preview.vehicle?.plate)
        assertTrue(trips.publishedDrafts.isEmpty())
    }

    @Test
    fun `editar datos vuelve al formulario con todo lo cargado`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.onAction(PublishTripAction.Review)

        viewModel.onAction(PublishTripAction.EditData)

        val state = viewModel.uiState.value
        assertEquals(PublishStep.FORM, state.step)
        assertNull(state.preview)
        assertEquals("Ramos Mejía", state.form.neighborhood)
        assertEquals("3500", state.form.contribution)
        assertTrue(trips.publishedDrafts.isEmpty())
    }

    @Test
    fun `publicar desde la revisión guarda el viaje una sola vez`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.onAction(PublishTripAction.Review)

        viewModel.effects.test {
            viewModel.onAction(PublishTripAction.Publish)
            assertEquals(PublishTripEffect.Published(R.string.publish_success), awaitItem())
        }

        assertEquals(1, trips.publishedDrafts.size)
    }

    @Test
    fun `si falla publicar por el vehículo se queda en la revisión y se puede reintentar`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.onAction(PublishTripAction.Review)
        trips.publishResult = AppResult.Failure(DataError.VALIDATION)

        viewModel.effects.test {
            viewModel.onAction(PublishTripAction.Publish)
            assertEquals(PublishTripEffect.ShowMessage(R.string.publish_error_vehicle), awaitItem())
        }

        assertEquals(PublishStep.REVIEW, viewModel.uiState.value.step)
        assertFalse(viewModel.uiState.value.isSubmitting)
    }

    @Test
    fun `el stepper de lugares no baja de 1 ni pasa de 4`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()

        viewModel.onAction(PublishTripAction.ChangeSeats(0))
        assertEquals(1, viewModel.uiState.value.form.seats)

        viewModel.onAction(PublishTripAction.ChangeSeats(9))
        assertEquals(4, viewModel.uiState.value.form.seats)

        viewModel.onAction(PublishTripAction.ChangeSeats(2))
        assertEquals(2, viewModel.uiState.value.form.seats)
    }

    @Test
    fun `los lugares elegidos van en el viaje publicado`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.onAction(PublishTripAction.ChangeSeats(2))

        viewModel.effects.test {
            viewModel.reviewAndPublish()
            awaitItem()
        }

        assertEquals(2, trips.publishedDrafts.single().totalSeats)
    }

    @Test
    fun `el formulario sabe si tiene datos para confirmar antes de cerrar`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        assertFalse(viewModel.uiState.value.form.hasData)

        viewModel.onAction(PublishTripAction.ChangeNeighborhood("Ramos"))

        assertTrue(viewModel.uiState.value.form.hasData)
    }

    private fun PublishTripViewModel.setTimes(departure: LocalTime, arrival: LocalTime?) {
        onAction(PublishTripAction.ChangeDepartureTime(departure))
        onAction(PublishTripAction.ChangeArrivalTime(arrival))
    }

    @Test
    fun `una llegada que cruza la medianoche dentro de 4 horas es valida`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.setTimes(LocalTime.of(23, 0), LocalTime.of(1, 0))

        viewModel.onAction(PublishTripAction.Review)

        assertFalse(PublishField.ARRIVAL in viewModel.uiState.value.errors)
        assertEquals(PublishStep.REVIEW, viewModel.uiState.value.step)
    }

    @Test
    fun `una llegada igual a la salida se marca en la llegada`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.setTimes(LocalTime.of(23, 0), LocalTime.of(23, 0))

        viewModel.onAction(PublishTripAction.Review)

        assertEquals(
            mapOf(PublishField.ARRIVAL to R.string.publish_error_arrival),
            viewModel.uiState.value.errors,
        )
        assertEquals(PublishStep.FORM, viewModel.uiState.value.step)
        assertTrue(trips.publishedDrafts.isEmpty())
    }

    @Test
    fun `una llegada anterior a la salida se marca porque serian casi 24 horas`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.setTimes(LocalTime.of(23, 0), LocalTime.of(22, 0))

        viewModel.onAction(PublishTripAction.Review)

        assertTrue(PublishField.ARRIVAL in viewModel.uiState.value.errors)
    }

    @Test
    fun `una llegada a mas de 4 horas se marca y a las 4 horas justas es valida`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()

        viewModel.setTimes(LocalTime.of(9, 0), LocalTime.of(13, 1))
        viewModel.onAction(PublishTripAction.Review)
        assertTrue(PublishField.ARRIVAL in viewModel.uiState.value.errors)

        viewModel.setTimes(LocalTime.of(9, 0), LocalTime.of(13, 0))
        assertFalse(PublishField.ARRIVAL in viewModel.uiState.value.errors)
    }

    @Test
    fun `sin llegada no hay error de llegada y quitarla limpia el error`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()
        viewModel.setTimes(LocalTime.of(9, 0), LocalTime.of(9, 0))
        assertTrue(PublishField.ARRIVAL in viewModel.uiState.value.errors)

        viewModel.onAction(PublishTripAction.ChangeArrivalTime(null))

        assertFalse(PublishField.ARRIVAL in viewModel.uiState.value.errors)
    }

    @Test
    fun `el sentido por defecto es vuelta a casa`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()

        assertEquals(Direction.VUELTA, viewModel.uiState.value.form.direction)
    }

    @Test
    fun `publicar un viaje dispara el pedido contextual de notificaciones`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = collectedViewModel()
        viewModel.fillValidForm()

        viewModel.onAction(PublishTripAction.Publish)

        assertEquals(NotificationPromptReason.TRIP_PUBLISHED, promptTrigger.observePending().first())
    }
}
