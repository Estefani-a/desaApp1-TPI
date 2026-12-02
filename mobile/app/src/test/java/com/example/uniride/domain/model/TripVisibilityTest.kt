package com.example.uniride.domain.model

import com.example.uniride.domain.model.DomainFixtures.trip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** RNF07: the plate and the phone of the driver are only for who shares an accepted reservation. */
class TripVisibilityTest {

    private val withContact = trip().let {
        it.copy(
            driver = it.driver.copy(phone = "+5491155550001"),
            vehicle = it.vehicle.copy(plate = "AB123CD"),
        )
    }

    @Test
    fun `con la reserva aceptada se ven la patente y el telefono`() {
        val visible = withContact.visibleTo(ReservationStatus.ACEPTADA)

        assertEquals("AB123CD", visible.vehicle.plate)
        assertEquals("+5491155550001", visible.driver.phone)
    }

    @Test
    fun `con cualquier otra reserva no se ven aunque esten guardados`() {
        listOf(ReservationStatus.PENDIENTE, ReservationStatus.RECHAZADA, ReservationStatus.CANCELADA).forEach { status ->
            val visible = withContact.visibleTo(status)

            assertNull("patente con $status", visible.vehicle.plate)
            assertNull("telefono con $status", visible.driver.phone)
        }
    }

    @Test
    fun `sin reserva no se ven`() {
        val visible = withContact.visibleTo(null)

        assertNull(visible.vehicle.plate)
        assertNull(visible.driver.phone)
    }

    @Test
    fun `ocultar el contacto no cambia el resto del viaje`() {
        val visible = withContact.visibleTo(null)

        assertEquals(withContact.vehicle.model, visible.vehicle.model)
        assertEquals(withContact.driver.displayName, visible.driver.displayName)
        assertEquals(withContact.id, visible.id)
    }
}
