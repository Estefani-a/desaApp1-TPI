package com.example.uniride.presentation.detail

import com.example.uniride.domain.model.TripSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TripDetailFormatTest {

    private val date = LocalDate.of(2026, 11, 20)

    private fun schedule(departure: LocalTime, arrival: LocalTime?) = TripSchedule(date, departure, arrival)

    @Test
    fun `la duracion es la diferencia entre la salida y la llegada estimada`() {
        assertEquals(35, schedule(LocalTime.of(22, 15), LocalTime.of(22, 50)).estimatedMinutes())
    }

    @Test
    fun `una llegada pasada la medianoche suma el dia`() {
        assertEquals(45, schedule(LocalTime.of(23, 30), LocalTime.of(0, 15)).estimatedMinutes())
    }

    @Test
    fun `sin llegada estimada no hay duracion`() {
        assertNull(schedule(LocalTime.of(22, 15), null).estimatedMinutes())
    }

    @Test
    fun `la misma hora de salida y llegada no da una duracion`() {
        assertNull(schedule(LocalTime.of(22, 15), LocalTime.of(22, 15)).estimatedMinutes())
    }

    @Test
    fun `la patente se agrupa como en la placa`() {
        assertEquals("AB 123 CD", formatPlate("AB123CD"))
        assertEquals("ABC 123", formatPlate("abc123"))
        assertEquals("X1", formatPlate("X1"))
    }

    @Test
    fun `el dialogo habla de la conductora por su nombre de pila`() {
        assertEquals("Martina", firstNameOf("Martina G."))
        assertEquals("Lucía", firstNameOf("Lucía"))
    }

    @Test
    fun `hoy y manana tienen su propia palabra`() {
        assertEquals(DayRelation.TODAY, dayRelation(date, date))
        assertEquals(DayRelation.TOMORROW, dayRelation(date.plusDays(1), date))
        assertEquals(DayRelation.OTHER, dayRelation(date.plusDays(2), date))
    }
}
