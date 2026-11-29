package com.example.uniride.presentation.common

import com.example.uniride.domain.model.PassengerTripStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How each stage of the trip looks, shared by the Inicio and Mi viaje. */
class PassengerTripStageUiTest {

    @Test
    fun `el stepper sigue las etapas del viaje`() {
        assertEquals(TripProgressStep.REQUESTED, PassengerTripStage.PENDING.step)
        assertEquals(TripProgressStep.CONFIRMED, PassengerTripStage.CONFIRMED.step)
        assertEquals(TripProgressStep.IN_TRIP, PassengerTripStage.IN_TRIP.step)
        assertEquals(TripProgressStep.FINISHED, PassengerTripStage.FINISHED.step)
    }

    @Test
    fun `cuando el viaje termino para el pasajero no hay stepper`() {
        PassengerTripStage.entries.filter { it.isEnded }.forEach { assertNull("$it", it.step) }
    }

    @Test
    fun `todas las etapas con reserva tienen chip y tono`() {
        PassengerTripStage.entries.filter { it != PassengerTripStage.NONE }.forEach {
            assertNotNull("chip de $it", it.chipRes)
            assertNotNull("tono de $it", it.chipTone)
        }
    }

    @Test
    fun `sin reserva no hay chip`() {
        assertNull(PassengerTripStage.NONE.chipRes)
        assertNull(PassengerTripStage.NONE.chipTone)
        assertNull(PassengerTripStage.NONE.step)
    }

    @Test
    fun `cada etapa tiene un texto distinto en el chip`() {
        // A finished trip says "Finalizado" whether or not there was a seat
        val texts = (PassengerTripStage.entries - PassengerTripStage.FINISHED_UNANSWERED).mapNotNull { it.chipRes }
        assertEquals(texts.size, texts.toSet().size)
        assertTrue(texts.isNotEmpty())
    }
}
