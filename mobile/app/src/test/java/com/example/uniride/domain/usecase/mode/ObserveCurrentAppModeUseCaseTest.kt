package com.example.uniride.domain.usecase.mode

import com.example.uniride.data.datastore.AppModeDataStore
import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.User
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.InMemoryPreferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The mode of the app: the one chosen, else the profile's, always limited by the vehicle. */
class ObserveCurrentAppModeUseCaseTest {

    private val appModes = AppModeDataStore(InMemoryPreferencesDataStore())
    private val profiles = FakeProfileRepository()
    private val useCase = ObserveCurrentAppModeUseCase(appModes, profiles)

    private fun user(preferredMode: PreferredMode, withVehicle: Boolean) = User(
        id = UserId("user-1"),
        email = "user-1@uade.edu.ar",
        profile = Profile(
            fullName = "Lucía Fernández",
            career = "Ingeniería",
            phone = "+5491155550000",
            preferredMode = preferredMode,
            vehicle = if (withVehicle) Vehicle("Volkswagen", "Gol Trend", "Gris", "AB123CD") else null,
        ),
        rating = null,
    )

    @Test
    fun `sin elegir nada un conductor arranca como conductor`() = runTest {
        profiles.currentUser.value = user(PreferredMode.CONDUCTOR, withVehicle = true)

        assertEquals(AppMode.CONDUCTOR, useCase().first()?.mode)
    }

    @Test
    fun `sin elegir nada un pasajero arranca como pasajero`() = runTest {
        profiles.currentUser.value = user(PreferredMode.PASAJERO, withVehicle = true)

        assertEquals(AppMode.PASAJERO, useCase().first()?.mode)
    }

    @Test
    fun `el modo elegido gana sobre el del perfil`() = runTest {
        profiles.currentUser.value = user(PreferredMode.CONDUCTOR, withVehicle = true)
        appModes.setAppMode(AppMode.PASAJERO)

        assertEquals(AppMode.PASAJERO, useCase().first()?.mode)
    }

    @Test
    fun `sin vehiculo el modo conductor elegido pasa a pasajero`() = runTest {
        profiles.currentUser.value = user(PreferredMode.AMBOS, withVehicle = false)
        appModes.setAppMode(AppMode.CONDUCTOR)

        assertEquals(AppMode.PASAJERO, useCase().first()?.mode)
    }

    @Test
    fun `sin vehiculo solo esta disponible el modo pasajero`() = runTest {
        profiles.currentUser.value = user(PreferredMode.AMBOS, withVehicle = false)

        assertEquals(setOf(AppMode.PASAJERO), useCase().first()?.availableModes)
    }

    @Test
    fun `con vehiculo los dos modos estan disponibles`() = runTest {
        profiles.currentUser.value = user(PreferredMode.PASAJERO, withVehicle = true)

        assertEquals(AppMode.entries.toSet(), useCase().first()?.availableModes)
    }

    @Test
    fun `sin modo elegido y sin perfil todavia no se sabe el modo`() = runTest {
        assertNull(useCase().first())
    }

    @Test
    fun `con un modo elegido y sin perfil se usa el elegido`() = runTest {
        appModes.setAppMode(AppMode.CONDUCTOR)

        assertEquals(AppMode.CONDUCTOR, useCase().first()?.mode)
    }

    @Test
    fun `cuando llega el perfil el modo deja de ser desconocido`() = runTest {
        assertNull(useCase().first())

        profiles.currentUser.value = user(PreferredMode.CONDUCTOR, withVehicle = true)

        assertEquals(AppMode.CONDUCTOR, useCase().first()?.mode)
    }
}
