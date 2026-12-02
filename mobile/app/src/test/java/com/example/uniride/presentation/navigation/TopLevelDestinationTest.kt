package com.example.uniride.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopLevelDestinationTest {

    @Test
    fun `la barra tiene inicio, mis viajes y perfil, igual en los dos modos`() {
        assertEquals(
            listOf(TopLevelDestination.HOME, TopLevelDestination.MY_TRIPS, TopLevelDestination.PROFILE),
            TopLevelDestination.entries,
        )
    }

    @Test
    fun `el selector de modo y la campana van en inicio y mis viajes, no en perfil`() {
        assertTrue(TopLevelDestination.HOME.showsModeBar)
        assertTrue(TopLevelDestination.MY_TRIPS.showsModeBar)
        assertFalse(TopLevelDestination.PROFILE.showsModeBar)
    }

    @Test
    fun `perfil muestra las iniciales en lugar de un icono`() {
        assertEquals(null, TopLevelDestination.PROFILE.iconRes)
    }
}
