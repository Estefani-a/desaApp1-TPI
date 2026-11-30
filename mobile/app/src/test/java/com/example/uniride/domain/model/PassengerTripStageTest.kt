package com.example.uniride.domain.model

import com.example.uniride.domain.model.PassengerTripStage.CANCELLED
import com.example.uniride.domain.model.PassengerTripStage.CONFIRMED
import com.example.uniride.domain.model.PassengerTripStage.FINISHED
import com.example.uniride.domain.model.PassengerTripStage.FINISHED_UNANSWERED
import com.example.uniride.domain.model.PassengerTripStage.IN_TRIP
import com.example.uniride.domain.model.PassengerTripStage.NONE
import com.example.uniride.domain.model.PassengerTripStage.PENDING
import com.example.uniride.domain.model.PassengerTripStage.REJECTED
import com.example.uniride.domain.model.PassengerTripStage.TRIP_CANCELLED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one classification of a trip for the passenger, and the order of its priorities. */
class PassengerTripStageTest {

    private fun stage(
        reservation: ReservationStatus?,
        trip: TripStatus = TripStatus.ABIERTO,
        hasStarted: Boolean = false,
    ) = PassengerTripStage.of(trip, reservation, hasStarted)

    @Test
    fun `una solicitud sin responder es pendiente`() {
        assertEquals(PENDING, stage(ReservationStatus.PENDIENTE))
    }

    @Test
    fun `una reserva aceptada esta confirmada hasta que el viaje sale`() {
        assertEquals(CONFIRMED, stage(ReservationStatus.ACEPTADA))
    }

    @Test
    fun `una reserva aceptada de un viaje que ya salio esta en viaje`() {
        assertEquals(IN_TRIP, stage(ReservationStatus.ACEPTADA, hasStarted = true))
    }

    @Test
    fun `una reserva aceptada de un viaje finalizado esta finalizada`() {
        assertEquals(FINISHED, stage(ReservationStatus.ACEPTADA, TripStatus.FINALIZADO, hasStarted = true))
    }

    @Test
    fun `una solicitud nunca respondida de un viaje finalizado no es pendiente ni tiene asiento`() {
        assertEquals(FINISHED_UNANSWERED, stage(ReservationStatus.PENDIENTE, TripStatus.FINALIZADO, hasStarted = true))
    }

    @Test
    fun `una solicitud rechazada termina el viaje`() {
        assertEquals(REJECTED, stage(ReservationStatus.RECHAZADA))
    }

    @Test
    fun `una reserva que cancele yo termina el viaje`() {
        assertEquals(CANCELLED, stage(ReservationStatus.CANCELADA))
    }

    @Test
    fun `si el conductor cancelo el viaje se muestra cancelado con una reserva que no fue rechazada`() {
        ReservationStatus.entries.filter { it != ReservationStatus.RECHAZADA }.forEach { status ->
            assertEquals("con $status", TRIP_CANCELLED, stage(status, TripStatus.CANCELADO))
        }
    }

    @Test
    fun `un rechazo de un viaje que despues se cancelo sigue rechazado porque es la causa`() {
        assertEquals(REJECTED, stage(ReservationStatus.RECHAZADA, TripStatus.CANCELADO))
    }

    @Test
    fun `el viaje cancelado va antes que la cancelacion propia`() {
        assertEquals(TRIP_CANCELLED, stage(ReservationStatus.CANCELADA, TripStatus.CANCELADO))
    }

    @Test
    fun `un rechazo o una cancelacion gana sobre un viaje finalizado`() {
        assertEquals(REJECTED, stage(ReservationStatus.RECHAZADA, TripStatus.FINALIZADO, hasStarted = true))
        assertEquals(CANCELLED, stage(ReservationStatus.CANCELADA, TripStatus.FINALIZADO, hasStarted = true))
    }

    @Test
    fun `sin reserva solo se muestra el viaje`() {
        assertEquals(NONE, stage(null))
        assertEquals(NONE, stage(null, TripStatus.CANCELADO))
    }

    @Test
    fun `rechazada y cancelada terminan el viaje para el pasajero`() {
        listOf(REJECTED, CANCELLED, TRIP_CANCELLED, FINISHED_UNANSWERED).forEach { assertTrue("$it", it.isEnded) }
    }

    @Test
    fun `las demas etapas no terminan el viaje`() {
        listOf(PENDING, CONFIRMED, IN_TRIP, FINISHED, NONE).forEach { assertFalse("$it", it.isEnded) }
    }
}
