package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.DomainFixtures.DRIVER_ID
import com.example.uniride.domain.model.DomainFixtures.PASSENGER_ID
import com.example.uniride.domain.model.DomainFixtures.reservation
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripFilters
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.User
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.usecase.reservation.ObserveMyActiveTripUseCase
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.FakeReservationRepository
import com.example.uniride.fake.FakeTripRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Which trips of the feed the passenger does not have to see again. "Now" is 2026-11-20 18:00. */
class ObserveFeedTripsUseCaseTest {

    private val clock = Clock.fixed(Instant.parse("2026-11-20T21:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"))

    private val first = trip(time = LocalTime.of(19, 0)).copy(id = TripId("first"))
    private val second = trip(time = LocalTime.of(20, 0)).copy(id = TripId("second"))

    private val trips = FakeTripRepository(listOf(first, second))
    private val reservations = FakeReservationRepository(currentUserId = PASSENGER_ID.value)
    private val profiles = FakeProfileRepository(user(PASSENGER_ID))

    private val feed
        get() = ObserveFeedTripsUseCase(
            ObserveTripsUseCase(trips, clock),
            profiles,
            ObserveMyActiveTripUseCase(trips, reservations, clock),
        )

    private fun user(id: UserId) = User(
        id = id,
        email = "${id.value}@uade.edu.ar",
        profile = Profile("Martín Gómez", "Administración", "+5491155550001", PreferredMode.PASAJERO, vehicle = null),
        rating = null,
    )

    private suspend fun listed() = feed(TripFilters()).first().map { it.id.value }

    @Test
    fun `sin reservas ni viajes propios se listan todos`() = runTest {
        assertEquals(listOf("first", "second"), listed())
    }

    @Test
    fun `el viaje con una solicitud pendiente no se lista`() = runTest {
        reservations.reservations.value = listOf(reservation(ReservationStatus.PENDIENTE).copy(tripId = TripId("first")))

        assertEquals(listOf("second"), listed())
    }

    @Test
    fun `el viaje con la reserva aceptada no se lista`() = runTest {
        reservations.reservations.value = listOf(reservation(ReservationStatus.ACEPTADA).copy(tripId = TripId("first")))

        assertEquals(listOf("second"), listed())
    }

    @Test
    fun `el viaje con una solicitud rechazada tampoco se lista`() = runTest {
        reservations.reservations.value = listOf(reservation(ReservationStatus.RECHAZADA).copy(tripId = TripId("first")))

        assertEquals(listOf("second"), listed())
    }

    @Test
    fun `una reserva cancelada por el usuario deja el viaje en el feed`() = runTest {
        reservations.reservations.value = listOf(reservation(ReservationStatus.CANCELADA).copy(tripId = TripId("first")))

        assertEquals(listOf("first", "second"), listed())
    }

    @Test
    fun `quien conduce no ve sus propios viajes`() = runTest {
        val other = second.copy(driver = Participant(UserId("otra"), "Sofía P.", null, null))
        trips.trips.value = listOf(first, other)
        profiles.currentUser.value = user(DRIVER_ID)

        assertEquals(listOf("second"), listed())
    }

    @Test
    fun `sin sesion se listan todos los viajes`() = runTest {
        profiles.currentUser.value = null

        assertEquals(listOf("first", "second"), listed())
    }
}
