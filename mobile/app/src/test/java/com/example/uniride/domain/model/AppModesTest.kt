package com.example.uniride.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppModesTest {

    private val vehicle = Vehicle("Volkswagen", "Gol Trend", "Gris", "AB123CD")

    private fun profile(mode: PreferredMode, vehicle: Vehicle?) =
        Profile("Lucía Fernández", "Ingeniería", "+5491155550000", mode, vehicle)

    @Test
    fun `quien elige ambos y tiene vehiculo puede cambiar de modo`() {
        assertEquals(AppMode.entries.toSet(), availableModes(profile(PreferredMode.AMBOS, vehicle)))
    }

    @Test
    fun `un pasajero con vehiculo tambien tiene los dos modos porque el modo habitual solo define el inicio`() {
        assertEquals(AppMode.entries.toSet(), availableModes(profile(PreferredMode.PASAJERO, vehicle)))
    }

    @Test
    fun `un pasajero sin vehiculo solo es pasajero`() {
        assertEquals(setOf(AppMode.PASAJERO), availableModes(profile(PreferredMode.PASAJERO, null)))
    }

    @Test
    fun `el conductor con vehiculo tambien puede ir como pasajero`() {
        // Bug de sperez: con preferredMode CONDUCTOR el selector no aparecia y no podia volver a Pasajero
        assertEquals(AppMode.entries.toSet(), availableModes(profile(PreferredMode.CONDUCTOR, vehicle)))
    }

    @Test
    fun `sin vehiculo no se puede ser conductor`() {
        assertEquals(setOf(AppMode.PASAJERO), availableModes(profile(PreferredMode.CONDUCTOR, null)))
        assertEquals(setOf(AppMode.PASAJERO), availableModes(profile(PreferredMode.AMBOS, null)))
    }

    @Test
    fun `un modo que ya no esta permitido pasa al primero permitido`() {
        assertEquals(AppMode.PASAJERO, effectiveMode(AppMode.CONDUCTOR, setOf(AppMode.PASAJERO)))
        assertEquals(AppMode.CONDUCTOR, effectiveMode(AppMode.CONDUCTOR, AppMode.entries.toSet()))
    }

    @Test
    fun `sin elegir nada arranca en el modo que prefiere el perfil`() {
        assertEquals(AppMode.CONDUCTOR, startMode(profile(PreferredMode.CONDUCTOR, vehicle)))
        assertEquals(AppMode.PASAJERO, startMode(profile(PreferredMode.PASAJERO, vehicle)))
        assertEquals(AppMode.PASAJERO, startMode(profile(PreferredMode.AMBOS, vehicle)))
    }

    @Test
    fun `sin perfil todos los modos estan disponibles`() {
        assertEquals(AppMode.entries.toSet(), availableModes(null))
        assertEquals(AppMode.PASAJERO, startMode(null))
    }
}
