package com.example.uniride.presentation.common

import com.example.uniride.domain.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class GreetingTest {

    @Test
    fun `el saludo cambia con la hora`() {
        assertEquals(Greeting.NIGHT, Greeting.of(LocalTime.of(3, 0)))
        assertEquals(Greeting.MORNING, Greeting.of(LocalTime.of(6, 0)))
        assertEquals(Greeting.MORNING, Greeting.of(LocalTime.of(12, 59)))
        assertEquals(Greeting.AFTERNOON, Greeting.of(LocalTime.of(13, 0)))
        assertEquals(Greeting.AFTERNOON, Greeting.of(LocalTime.of(19, 59)))
        assertEquals(Greeting.NIGHT, Greeting.of(LocalTime.of(21, 40)))
    }

    @Test
    fun `el nombre de pila es la primera palabra`() {
        assertEquals("Nicolás", firstNameOf("Nicolás Benítez"))
        assertEquals("Ana", firstNameOf("  Ana "))
        assertNull(firstNameOf(null))
        assertNull(firstNameOf(" "))
    }

    @Test
    fun `antes de las 14 se va a la sede y despues se vuelve a casa`() {
        assertEquals(Direction.IDA, defaultDirectionAt(LocalTime.of(7, 30)))
        assertEquals(Direction.IDA, defaultDirectionAt(LocalTime.of(13, 59)))
        assertEquals(Direction.VUELTA, defaultDirectionAt(LocalTime.of(14, 0)))
        assertEquals(Direction.VUELTA, defaultDirectionAt(LocalTime.of(22, 15)))
    }
}
