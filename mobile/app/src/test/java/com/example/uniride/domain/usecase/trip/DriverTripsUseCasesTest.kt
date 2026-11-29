package com.example.uniride.domain.usecase.trip

import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.RejectedTrip
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripStatus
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
        val misViajes = ObserveDriverTripsUseCase(repository, clock)().first()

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
        RefreshMyTripsUseCase(repository)()

        assertEquals(listOf(TripId("rechazado")), repository.dismissedRejections)
        assertEquals(1, repository.refreshMyTripsCalls)
    }
}
