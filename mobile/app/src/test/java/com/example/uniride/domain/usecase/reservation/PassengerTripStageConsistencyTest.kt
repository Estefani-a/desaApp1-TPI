package com.example.uniride.domain.usecase.reservation

import com.example.uniride.domain.model.DomainFixtures.PASSENGER_ID
import com.example.uniride.domain.model.DomainFixtures.TRIP_ID
import com.example.uniride.domain.model.DomainFixtures.reservation
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.PassengerTripStage
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.model.User
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The Inicio (card of the active trip) and Mi viaje (B6) must say the same thing about the same
 * trip. Both read the same classification; this test fixes it for every combination the
 * Inicio can show, including the ones where the old two classifications disagreed.
 */
class PassengerTripStageConsistencyTest {

    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))
    private val tomorrow = LocalDate.of(2026, 11, 21)

    private val trips = FakeTripRepository()
    private val reservations = FakeReservationRepository(currentUserId = PASSENGER_ID.value)
    private val profiles = FakeProfileRepository(
        User(
            id = PASSENGER_ID,
            email = "passenger@uade.edu.ar",
            profile = Profile("Martín Gómez", "Administración", "+5491155550001", PreferredMode.PASAJERO, vehicle = null),
            rating = null,
        ),
    )

    private val inicio = ObserveMyActiveTripUseCase(trips, reservations, clock)
    private val miViaje = ObserveTripDetailUseCase(trips, reservations, profiles, clock)

    private suspend fun assertSameStage(reservation: ReservationStatus, trip: TripStatus) {
        trips.trips.value = listOf(trip(status = trip, date = tomorrow))
        reservations.reservations.value = listOf(reservation(reservation))

        val onInicio = inicio().first()
        val onMyTrip = miViaje(TRIP_ID).first()

        assertNotNull("el Inicio muestra $reservation en un viaje $trip", onInicio)
        assertEquals("$reservation en un viaje $trip", onMyTrip!!.stage, onInicio!!.stage)
    }

    @Test
    fun `con la reserva rechazada y el viaje cancelado los dos dicen cancelado`() = runTest {
        trips.trips.value = listOf(trip(status = TripStatus.CANCELADO, date = tomorrow))
        reservations.reservations.value = listOf(reservation(ReservationStatus.RECHAZADA))

        assertEquals(PassengerTripStage.TRIP_CANCELLED, inicio().first()!!.stage)
        assertEquals(PassengerTripStage.TRIP_CANCELLED, miViaje(TRIP_ID).first()!!.stage)
    }

    @Test
    fun `una solicitud pendiente se ve igual en el Inicio y en Mi viaje`() = runTest {
        assertSameStage(ReservationStatus.PENDIENTE, TripStatus.ABIERTO)
    }

    @Test
    fun `una reserva aceptada se ve igual en el Inicio y en Mi viaje`() = runTest {
        assertSameStage(ReservationStatus.ACEPTADA, TripStatus.ABIERTO)
        assertSameStage(ReservationStatus.ACEPTADA, TripStatus.COMPLETO)
    }

    @Test
    fun `una solicitud rechazada se ve igual en el Inicio y en Mi viaje`() = runTest {
        assertSameStage(ReservationStatus.RECHAZADA, TripStatus.ABIERTO)
    }

    @Test
    fun `un viaje cancelado se ve igual en el Inicio y en Mi viaje con cualquier reserva`() = runTest {
        ReservationStatus.entries.forEach { assertSameStage(it, TripStatus.CANCELADO) }
    }
}
