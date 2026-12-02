package com.example.uniride.domain.usecase.trip

import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.DomainFixtures
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.RejectedTrip
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import com.example.uniride.fake.virtualClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest

/** Use cases of C1 Inicio del conductor (RF02). "Now" is 2026-11-20 18:00. */
class DriverTripsUseCasesTest {

    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))
    private val repository = FakeTripRepository()
    private val reservations = FakeReservationRepository(currentUserId = DomainFixtures.DRIVER_ID.value)

    private fun saved(id: String, status: TripStatus = TripStatus.ABIERTO, date: LocalDate = LocalDate.of(2026, 11, 20), time: LocalTime = LocalTime.of(22, 15)) =
        trip(status = status, date = date, time = time).copy(id = TripId(id))

    @Test
    fun `los proximos son abiertos o completos que no salieron, el mas cercano primero`() = runTest {
        repository.publishedTrips.value = listOf(
            saved("manana", date = LocalDate.of(2026, 11, 21)),
            saved("completo", TripStatus.COMPLETO, time = LocalTime.of(20, 0)),
            saved("finalizado", TripStatus.FINALIZADO),
            saved("cancelado", TripStatus.CANCELADO),
            saved("ayer", date = LocalDate.of(2026, 11, 19)),
        )

        val upcoming = ObserveUpcomingDriverTripsUseCase(repository, clock)().first()

        assertEquals(listOf("completo", "manana"), upcoming.map { it.id.value })
    }

    @Test
    fun `un viaje que salio hace poco y no se finalizo queda en la lista despues de los que no salieron`() = runTest {
        repository.publishedTrips.value = listOf(
            saved("manana", date = LocalDate.of(2026, 11, 21)),
            saved("salio", time = LocalTime.of(14, 0)),
            saved("salio-finalizado", TripStatus.FINALIZADO, time = LocalTime.of(14, 0)),
            saved("salio-cancelado", TripStatus.CANCELADO, time = LocalTime.of(14, 0)),
        )

        val upcoming = ObserveUpcomingDriverTripsUseCase(repository, clock)().first()

        assertEquals(listOf("manana", "salio"), upcoming.map { it.id.value })
    }

    @Test
    fun `un viaje de la manana sin finalizar no tapa al de la tarde`() = runTest {
        repository.publishedTrips.value = listOf(
            saved("manana-temprano", time = LocalTime.of(13, 0)),
            saved("noche", time = LocalTime.of(22, 15)),
        )

        val upcoming = ObserveUpcomingDriverTripsUseCase(repository, clock)().first()

        assertEquals("noche", upcoming.first().id.value)
    }

    @Test
    fun `si solo hay un viaje que ya salio ese es el actual`() = runTest {
        repository.publishedTrips.value = listOf(saved("salio", time = LocalTime.of(14, 0)))

        val upcoming = ObserveUpcomingDriverTripsUseCase(repository, clock)().first()

        assertEquals(listOf("salio"), upcoming.map { it.id.value })
    }

    @Test
    fun `un viaje que salio hace mas de seis horas deja de ser actual`() = runTest {
        repository.publishedTrips.value = listOf(
            saved("hace-5h", time = LocalTime.of(13, 0)),
            saved("hace-7h", time = LocalTime.of(11, 0)),
        )

        val upcoming = ObserveUpcomingDriverTripsUseCase(repository, clock)().first()

        assertEquals(listOf("hace-5h"), upcoming.map { it.id.value })
    }

    @Test
    fun `un viaje de las 23 30 sigue siendo actual despues de medianoche`() = runTest {
        val afterMidnight = Clock.fixed(Instant.parse("2026-11-21T03:10:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))
        repository.publishedTrips.value = listOf(saved("noche", time = LocalTime.of(23, 30)))

        val upcoming = ObserveUpcomingDriverTripsUseCase(repository, afterMidnight)().first()

        assertEquals(listOf("noche"), upcoming.map { it.id.value })
    }

    @Test
    fun `el viaje que salio sigue en proximos de Mis viajes y no pasa al historial`() = runTest {
        repository.publishedTrips.value = listOf(
            saved("manana", date = LocalDate.of(2026, 11, 21)),
            saved("salio", time = LocalTime.of(14, 0)),
        )

        val inicio = ObserveUpcomingDriverTripsUseCase(repository, clock)().first().map { it.id.value }
        val misViajes = ObserveDriverTripsUseCase(repository, reservations, clock)().first()

        assertEquals(inicio.toSet(), misViajes.upcoming.map { it.trip.id.value }.toSet())
        assertTrue(misViajes.history.isEmpty())
    }

    @Test
    fun `cuando el viaje que no salio sale pasa a la cola de la lista sin esperar a Room`() = runTest {
        val moving = virtualClock(Instant.parse("2026-11-20T21:00:00Z"))
        repository.publishedTrips.value = listOf(
            saved("sale-18-30", time = LocalTime.of(18, 30)),
            saved("sale-20", time = LocalTime.of(20, 0)),
        )
        val seen = mutableListOf<List<String>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            ObserveUpcomingDriverTripsUseCase(repository, moving)().collect { list -> seen += list.map { it.id.value } }
        }

        advanceTimeBy(32 * 60_000L)

        assertEquals(listOf("sale-18-30", "sale-20"), seen.first())
        assertEquals(listOf("sale-20", "sale-18-30"), seen.last())
    }

    @Test
    fun `un rechazo trae el viaje guardado y su motivo, o null si ya no esta`() = runTest {
        val rejectedTrip = saved("rechazado", TripStatus.CANCELADO)
        repository.publishedTrips.value = listOf(rejectedTrip)
        repository.rejectedTrips.value = mapOf(
            TripId("rechazado") to DataError.VALIDATION,
            TripId("borrado") to DataError.CONFLICT,
        )

        val rejected = ObserveRejectedTripsUseCase(repository)().first()

        assertEquals(
            listOf(
                RejectedTrip(TripId("rechazado"), rejectedTrip, DataError.VALIDATION),
                RejectedTrip(TripId("borrado"), null, DataError.CONFLICT),
            ),
            rejected,
        )
    }

    @Test
    fun `descartar un rechazo y refrescar delegan en el repositorio`() = runTest {
        repository.rejectedTrips.value = mapOf(TripId("rechazado") to DataError.VALIDATION)

        DismissTripRejectionUseCase(repository)(TripId("rechazado"))
        RefreshMyTripsUseCase(repository, reservations)()

        assertEquals(listOf(TripId("rechazado")), repository.dismissedRejections)
        assertEquals(1, repository.refreshMyTripsCalls)
    }

    private fun requestOn(tripId: String, status: ReservationStatus = ReservationStatus.PENDIENTE, id: String = "res-$tripId") =
        DomainFixtures.reservation(status).copy(id = ReservationId(id), tripId = TripId(tripId))

    @Test
    fun `cada viaje de Mis viajes dice cuantas solicitudes esperan respuesta`() = runTest {
        repository.publishedTrips.value = listOf(saved("con"), saved("sin", date = LocalDate.of(2026, 11, 21)))
        reservations.reservations.value = listOf(
            requestOn("con", id = "a"),
            requestOn("con", id = "b"),
            requestOn("con", ReservationStatus.ACEPTADA, id = "c"),
            requestOn("sin", ReservationStatus.RECHAZADA, id = "d"),
        )

        val upcoming = ObserveDriverTripsUseCase(repository, reservations, clock)().first().upcoming

        assertEquals(mapOf("con" to 2, "sin" to 0), upcoming.associate { it.trip.id.value to it.pendingRequests })
    }

    @Test
    fun `la solicitud que hizo el propio usuario como pasajero no cuenta`() = runTest {
        repository.publishedTrips.value = listOf(saved("mio"))
        reservations.reservations.value = listOf(
            DomainFixtures.reservation(ReservationStatus.PENDIENTE, passengerId = DomainFixtures.DRIVER_ID)
                .copy(tripId = TripId("mio")),
        )

        assertTrue(ObserveRequestCountsUseCase(reservations)().first().isEmpty())
    }

    @Test
    fun `actualizar mis viajes tambien trae las solicitudes de los viajes abiertos y completos`() = runTest {
        repository.publishedTrips.value = listOf(
            saved("abierto"),
            saved("completo", TripStatus.COMPLETO),
            saved("finalizado", TripStatus.FINALIZADO),
        )

        val result = RefreshMyTripsUseCase(repository, reservations)()

        assertTrue(result is AppResult.Success)
        assertEquals(listOf("refresh:abierto", "refresh:completo"), reservations.calls)
    }

    @Test
    fun `si fallan las solicitudes de un viaje se sigue con los otros y se informa el primer error`() = runTest {
        repository.publishedTrips.value = listOf(saved("uno"), saved("dos"))
        reservations.refreshResult = AppResult.Failure(DataError.TIMEOUT)

        val result = RefreshMyTripsUseCase(repository, reservations)()

        assertEquals(AppResult.Failure(DataError.TIMEOUT), result)
        assertEquals(2, reservations.calls.size)
    }

    @Test
    fun `si fallan los viajes no se piden las solicitudes`() = runTest {
        repository.publishedTrips.value = listOf(saved("uno"))
        repository.refreshMyTripsResult = AppResult.Failure(DataError.NO_CONNECTION)

        val result = RefreshMyTripsUseCase(repository, reservations)()

        assertEquals(AppResult.Failure(DataError.NO_CONNECTION), result)
        assertTrue(reservations.calls.isEmpty())
    }
}
