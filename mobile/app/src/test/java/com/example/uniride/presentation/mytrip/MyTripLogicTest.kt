package com.example.uniride.presentation.mytrip

import com.example.uniride.domain.model.DomainFixtures.reservation
import com.example.uniride.domain.model.DomainFixtures.trip
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.domain.validation.SeatRequestDecision
import com.example.uniride.presentation.common.TripProgressStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which B6 is shown for each reservation and trip, and what of the driver may be shown (RNF07). */
class MyTripLogicTest {

    private fun detail(
        status: ReservationStatus?,
        tripStatus: TripStatus = TripStatus.ABIERTO,
        hasStarted: Boolean = false,
    ) = TripDetail(
        trip = trip(status = tripStatus).let {
            it.copy(
                driver = it.driver.copy(phone = "+5491155550001"),
                vehicle = it.vehicle.copy(plate = "AB123CD"),
            )
        },
        myReservation = status?.let(::reservation),
        isDriver = false,
        seatRequest = SeatRequestDecision.ALREADY_RESERVED,
        hasStarted = hasStarted,
        isPendingSync = false,
        rejection = null,
    )

    @Test
    fun `pendiente es solicitado`() {
        val kind = detail(ReservationStatus.PENDIENTE).myTripKind()

        assertEquals(MyTripKind.PENDING, kind)
        assertEquals(TripProgressStep.REQUESTED, kind.step)
    }

    @Test
    fun `aceptada es confirmado y cuando el viaje salio es en viaje`() {
        assertEquals(TripProgressStep.CONFIRMED, detail(ReservationStatus.ACEPTADA).myTripKind().step)
        assertEquals(TripProgressStep.IN_TRIP, detail(ReservationStatus.ACEPTADA, hasStarted = true).myTripKind().step)
        assertEquals(
            TripProgressStep.FINISHED,
            detail(ReservationStatus.ACEPTADA, tripStatus = TripStatus.FINALIZADO, hasStarted = true).myTripKind().step,
        )
    }

    @Test
    fun `rechazada y cancelada no tienen stepper y terminan el viaje`() {
        listOf(ReservationStatus.RECHAZADA to MyTripKind.REJECTED, ReservationStatus.CANCELADA to MyTripKind.CANCELLED)
            .forEach { (status, expected) ->
                val kind = detail(status).myTripKind()
                assertEquals(expected, kind)
                assertNull(kind.step)
                assertTrue(kind.isEnded)
            }
    }

    @Test
    fun `si el conductor cancelo el viaje la reserva activa lo muestra cancelado`() {
        listOf(ReservationStatus.PENDIENTE, ReservationStatus.ACEPTADA).forEach { status ->
            val kind = detail(status, tripStatus = TripStatus.CANCELADO).myTripKind()
            assertEquals(MyTripKind.TRIP_CANCELLED, kind)
            assertTrue(kind.isEnded)
        }
    }

    @Test
    fun `una reserva ya cancelada por el usuario gana sobre el viaje cancelado`() {
        assertEquals(MyTripKind.CANCELLED, detail(ReservationStatus.CANCELADA, tripStatus = TripStatus.CANCELADO).myTripKind())
    }

    @Test
    fun `sin reserva solo se muestra el viaje`() {
        val kind = detail(null).myTripKind()

        assertEquals(MyTripKind.NONE, kind)
        assertNull(kind.chipRes)
        assertFalse(kind.isEnded)
    }

    @Test
    fun `la patente y el telefono solo se ven con la reserva aceptada`() {
        val accepted = detail(ReservationStatus.ACEPTADA)
        assertEquals("AB123CD", accepted.visibleVehicle().plate)
        assertEquals("+5491155550001", accepted.contactPhone())

        listOf(ReservationStatus.PENDIENTE, ReservationStatus.RECHAZADA, ReservationStatus.CANCELADA, null).forEach { status ->
            val other = detail(status)
            assertNull("patente con $status", other.visibleVehicle().plate)
            assertNull("telefono con $status", other.contactPhone())
        }
    }

    @Test
    fun `aceptada sin telefono no ofrece llamar`() {
        val accepted = detail(ReservationStatus.ACEPTADA)
        val withoutPhone = accepted.copy(trip = accepted.trip.copy(driver = accepted.trip.driver.copy(phone = null)))

        assertNull(withoutPhone.contactPhone())
    }

    @Test
    fun `el telefono se muestra como en la guia`() {
        assertEquals("11 5555-0001", formatPhone("+5491155550001"))
        assertEquals("11 5555-0001", formatPhone("1155550001"))
        assertEquals("+34 600 000 000", formatPhone("+34 600 000 000"))
    }
}
