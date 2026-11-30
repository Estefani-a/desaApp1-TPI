package com.example.uniride.presentation.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NamesTest {

    @Test
    fun `el nombre de pila es la primera palabra`() {
        assertEquals("Nicolás", firstNameOf("Nicolás Benítez"))
        assertEquals("Ana", firstNameOf("  Ana "))
    }

    @Test
    fun `de un nombre publico tambien sale el nombre de pila`() {
        assertEquals("Martina", firstNameOf("Martina G."))
        assertEquals("Lucía", firstNameOf("Lucía"))
    }

    @Test
    fun `sin nombre no hay nombre de pila`() {
        assertNull(firstNameOf(null))
        assertNull(firstNameOf(" "))
    }
}
