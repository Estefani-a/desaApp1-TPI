package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.DomainFixtures
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.PassengerTripStage
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Mis viajes (B10, C9): what goes to Próximos and what to Historial. "Now" is 2026-11-20 18:00. */
class MyTripsUseCasesTest {

    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))
    private val trips = FakeTripRepository()
    private val reservations = FakeReservationRepository(currentUserId = DomainFixtures.PASSENGER_ID.value)

    private fun saved(
        id: String,
        status: TripStatus = TripStatus.ABIERTO,
        date: LocalDate = LocalDate.of(2026, 11, 20),
        time: LocalTime = LocalTime.of(22, 15),
    ) = trip(status = status, date = date, time = time).copy(id = TripId(id))

    private fun reservationOn(
        tripId: String,
        status: ReservationStatus,
        id: String = "res-$tripId",
        reservedAt: Instant = Instant.parse("2026-11-20T20:00:00Z"),
    ) = DomainFixtures.reservation(status).copy(id = ReservationId(id), tripId = TripId(tripId), reservedAt = reservedAt)

    private fun givenDriverTrips() {
        trips.publishedTrips.value = listOf(
            saved("manana", date = LocalDate.of(2026, 11, 21)),
            saved("completo", TripStatus.COMPLETO, time = LocalTime.of(20, 0)),
            saved("finalizado", TripStatus.FINALIZADO, date = LocalDate.of(2026, 11, 18)),
            saved("cancelado", TripStatus.CANCELADO, date = LocalDate.of(2026, 11, 19)),
            saved("pasado", time = LocalTime.of(9, 0)),
        )
        trips.pendingTripIds.value = setOf(TripId("manana"))
    }

    @Test
    fun `el conductor ve proximos los abiertos o completos que no salieron, el mas cercano primero`() = runTest {
        givenDriverTrips()

        val overview = ObserveDriverTripsUseCase(trips, reservations, clock)().first()

        assertEquals(listOf("completo", "manana"), overview.upcoming.map { it.trip.id.value })
    }

    @Test
    fun `el conductor ve en el historial lo que ya paso, lo ultimo primero`() = runTest {
        givenDriverTrips()

        val overview = ObserveDriverTripsUseCase(trips, reservations, clock)().first()

        assertEquals(listOf("pasado", "cancelado", "finalizado"), overview.history.map { it.trip.id.value })
    }

    @Test
    fun `el viaje del conductor sin sincronizar lo dice`() = runTest {
        givenDriverTrips()

        val overview = ObserveDriverTripsUseCase(trips, reservations, clock)().first()

        assertEquals(listOf(false, true), overview.upcoming.map { it.isPendingSync })
    }

    @Test
    fun `los viajes del conductor no tienen estado de reserva`() = runTest {
        givenDriverTrips()

        val overview = ObserveDriverTripsUseCase(trips, reservations, clock)().first()

        assertTrue(overview.upcoming.all { it.reservationStatus == null })
    }

    private fun givenPassengerTrips() {
        trips.trips.value = listOf(
            saved("aceptado"),
            saved("pendiente", date = LocalDate.of(2026, 11, 22)),
            saved("rechazado"),
            saved("cancelado-por-conductor", TripStatus.CANCELADO),
            saved("finalizado", TripStatus.FINALIZADO, date = LocalDate.of(2026, 11, 10)),
        )
        reservations.reservations.value = listOf(
            reservationOn("aceptado", ReservationStatus.ACEPTADA),
            reservationOn("pendiente", ReservationStatus.PENDIENTE),
            reservationOn("rechazado", ReservationStatus.RECHAZADA),
            reservationOn("cancelado-por-conductor", ReservationStatus.CANCELADA),
            reservationOn("finalizado", ReservationStatus.ACEPTADA),
        )
        reservations.pendingIds.value = setOf(ReservationId("res-pendiente"))
    }

    @Test
    fun `el pasajero ve proximas las reservas activas de viajes que no salieron`() = runTest {
        givenPassengerTrips()

        val overview = ObservePassengerTripsUseCase(trips, reservations, clock)().first()

        assertEquals(listOf("aceptado", "pendiente"), overview.upcoming.map { it.trip.id.value })
    }

    @Test
    fun `cada viaje proximo del pasajero trae el estado de su reserva`() = runTest {
        givenPassengerTrips()

        val overview = ObservePassengerTripsUseCase(trips, reservations, clock)().first()

        assertEquals(listOf(ReservationStatus.ACEPTADA, ReservationStatus.PENDIENTE), overview.upcoming.map { it.reservationStatus })
    }

    @Test
    fun `la reserva del pasajero sin sincronizar lo dice`() = runTest {
        givenPassengerTrips()

        val overview = ObservePassengerTripsUseCase(trips, reservations, clock)().first()

        assertEquals(listOf(false, true), overview.upcoming.map { it.isPendingSync })
    }

    @Test
    fun `el historial del pasajero tiene lo rechazado, lo cancelado y lo finalizado`() = runTest {
        givenPassengerTrips()

        val overview = ObservePassengerTripsUseCase(trips, reservations, clock)().first()

        assertEquals(
            setOf("rechazado", "cancelado-por-conductor", "finalizado"),
            overview.history.map { it.trip.id.value }.toSet(),
        )
    }

    @Test
    fun `el historial del pasajero termina con lo mas viejo`() = runTest {
        givenPassengerTrips()

        val overview = ObservePassengerTripsUseCase(trips, reservations, clock)().first()

        assertEquals("finalizado", overview.history.last().trip.id.value)
    }

    @Test
    fun `con varias reservas en el mismo viaje cuenta la mas nueva`() = runTest {
        trips.trips.value = listOf(saved("viaje"))
        reservations.reservations.value = listOf(
            reservationOn("viaje", ReservationStatus.CANCELADA, id = "vieja", reservedAt = Instant.parse("2026-11-20T19:00:00Z")),
            reservationOn("viaje", ReservationStatus.PENDIENTE, id = "nueva", reservedAt = Instant.parse("2026-11-20T20:30:00Z")),
        )

        val overview = ObservePassengerTripsUseCase(trips, reservations, clock)().first()

        assertEquals(listOf(ReservationStatus.PENDIENTE), overview.upcoming.map { it.reservationStatus })
        assertTrue(overview.history.isEmpty())
    }

    @Test
    fun `sin reservas no hay viajes`() = runTest {
        val overview = ObservePassengerTripsUseCase(trips, reservations, clock)().first()

        assertTrue(overview.isEmpty)
    }

    @Test
    fun `la reserva que cuenta no depende del orden en que vienen`() = runTest {
        trips.trips.value = listOf(saved("viaje"))
        reservations.reservations.value = listOf(
            reservationOn("viaje", ReservationStatus.PENDIENTE, id = "nueva", reservedAt = Instant.parse("2026-11-20T20:30:00Z")),
            reservationOn("viaje", ReservationStatus.CANCELADA, id = "vieja", reservedAt = Instant.parse("2026-11-20T19:00:00Z")),
        )

        val overview = ObservePassengerTripsUseCase(trips, reservations, clock)().first()

        assertEquals(listOf(ReservationStatus.PENDIENTE), overview.upcoming.map { it.reservationStatus })
    }

    @Test
    fun `cada entrada del pasajero trae la misma etapa que Mi viaje`() = runTest {
        givenPassengerTrips()

        val entries = ObservePassengerTripsUseCase(trips, reservations, clock)().first().let { it.upcoming + it.history }

        val stages = entries.associate { it.trip.id.value to it.stage }
        assertEquals(PassengerTripStage.CONFIRMED, stages["aceptado"])
        assertEquals(PassengerTripStage.PENDING, stages["pendiente"])
        assertEquals(PassengerTripStage.REJECTED, stages["rechazado"])
        assertEquals(PassengerTripStage.TRIP_CANCELLED, stages["cancelado-por-conductor"])
        assertEquals(PassengerTripStage.FINISHED, stages["finalizado"])
    }

    @Test
    fun `las entradas del conductor no tienen etapa de pasajero`() = runTest {
        givenDriverTrips()

        val overview = ObserveDriverTripsUseCase(trips, reservations, clock)().first()

        assertTrue((overview.upcoming + overview.history).all { it.stage == null })
    }
}
