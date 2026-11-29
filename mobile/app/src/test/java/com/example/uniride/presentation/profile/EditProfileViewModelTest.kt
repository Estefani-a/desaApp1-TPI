package com.example.uniride.presentation.profile

import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Rating
import com.example.uniride.domain.model.User
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.profile.UpdateProfileUseCase
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.FakeProfileRepository
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.fake.sampleUser
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ProfileForm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EditProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(profileRepo: FakeProfileRepository, online: Boolean = true) = EditProfileViewModel(
        observeCurrentUserUseCase = ObserveCurrentUserUseCase(profileRepo),
        updateProfileUseCase = UpdateProfileUseCase(profileRepo),
        observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(online)),
    )

    private fun passenger(): User = sampleUser().let {
        it.copy(profile = it.profile.copy(preferredMode = PreferredMode.PASAJERO, vehicle = null))
    }

    private fun driver(): User = sampleUser().let {
        it.copy(
            profile = it.profile.copy(
                preferredMode = PreferredMode.CONDUCTOR,
                vehicle = Vehicle(brand = "Fiat", model = "Cronos", color = "Blanco", plate = "AE456FG"),
            ),
        )
    }

    private suspend fun EditProfileViewModel.data(): EditProfileData =
        (uiState.first().content as ContentState.Success).data

    private fun TestScope.keepActive(vm: EditProfileViewModel) = backgroundScope.launch { vm.uiState.collect {} }

    @Test
    fun `el formulario arranca con el perfil de Room y el email sin editar`() = runTest {
        val vm = createViewModel(FakeProfileRepository(initialUser = driver()))
        keepActive(vm)

        val data = vm.data()
        assertEquals("lfernandez@uade.edu.ar", data.email)
        assertEquals("Lucía Fernández", data.form.fullName)
        assertEquals(PreferredMode.CONDUCTOR, data.form.preferredMode)
        assertTrue(data.form.hasVehicle)
        assertEquals("Cronos", data.form.vehicleModel)
        assertTrue(data.form.showsVehicle)
        assertTrue(data.form.isVehicleRequired)
    }

    @Test
    fun `sin usuario en Room queda cargando y sin conexion se informa`() = runTest {
        val vm = createViewModel(FakeProfileRepository(initialUser = null), online = false)
        keepActive(vm)

        val state = vm.uiState.first()
        assertEquals(ContentState.Loading, state.content)
        assertTrue(state.isOffline)
    }

    @Test
    fun `guardar cambios con vehiculo manda el perfil normalizado y avisa que se guardo`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = passenger())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.PreferredModeChanged(PreferredMode.CONDUCTOR))
        vm.onAction(EditProfileAction.VehicleBrandChanged("Toyota"))
        vm.onAction(EditProfileAction.VehicleModelChanged("Etios"))
        vm.onAction(EditProfileAction.VehicleColorChanged("Blanco"))
        vm.onAction(EditProfileAction.VehiclePlateChanged("af 123-cd"))
        vm.onAction(EditProfileAction.Save)

        assertEquals(EditProfileEffect.Saved, vm.effects.first())
        assertEquals(PreferredMode.CONDUCTOR, profileRepo.lastUpdatedProfile?.preferredMode)
        assertEquals("AF123CD", profileRepo.lastUpdatedProfile?.vehicle?.plate)
        assertFalse(vm.uiState.first().isSaving)
    }

    @Test
    fun `un pasajero que pasa a Ambos puede guardar sin vehiculo porque es opcional`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = passenger())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.PreferredModeChanged(PreferredMode.AMBOS))
        assertTrue(vm.data().form.showsVehicle)
        assertFalse(vm.data().form.isVehicleRequired)
        vm.onAction(EditProfileAction.Save)

        assertEquals(EditProfileEffect.Saved, vm.effects.first())
        assertEquals(PreferredMode.AMBOS, profileRepo.lastUpdatedProfile?.preferredMode)
        assertNull(profileRepo.lastUpdatedProfile?.vehicle)
    }

    @Test
    fun `con Ambos cargar un dato del vehiculo pide todos los demas`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = passenger())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.PreferredModeChanged(PreferredMode.AMBOS))
        vm.onAction(EditProfileAction.VehicleBrandChanged("Toyota"))
        vm.onAction(EditProfileAction.Save)

        val form = vm.data().form
        assertEquals(R.string.auth_error_vehicle_model_blank, form.vehicleModelErrorRes)
        assertEquals(R.string.auth_error_vehicle_color_blank, form.vehicleColorErrorRes)
        assertEquals(R.string.auth_error_vehicle_plate_blank, form.vehiclePlateErrorRes)
        assertNull(profileRepo.lastUpdatedProfile)
    }

    @Test
    fun `modo Conductor sin vehiculo marca los campos del vehiculo y no guarda`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = passenger())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.PreferredModeChanged(PreferredMode.CONDUCTOR))
        vm.onAction(EditProfileAction.Save)

        val form = vm.data().form
        assertEquals(R.string.auth_error_vehicle_brand_blank, form.vehicleBrandErrorRes)
        assertEquals(R.string.auth_error_vehicle_plate_blank, form.vehiclePlateErrorRes)
        assertNull(profileRepo.lastUpdatedProfile)
        assertFalse(vm.uiState.first().isSaving)
    }

    @Test
    fun `un pasajero con vehiculo no lo pierde al guardar`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = driver())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.PreferredModeChanged(PreferredMode.PASAJERO))
        vm.onAction(EditProfileAction.Save)

        assertEquals(EditProfileEffect.Saved, vm.effects.first())
        assertEquals(PreferredMode.PASAJERO, profileRepo.lastUpdatedProfile?.preferredMode)
        assertEquals("AE456FG", profileRepo.lastUpdatedProfile?.vehicle?.plate)
    }

    @Test
    fun `un pasajero con el vehiculo a medio cargar ve los errores y no guarda`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = driver())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.PreferredModeChanged(PreferredMode.PASAJERO))
        vm.onAction(EditProfileAction.VehicleBrandChanged(""))
        vm.onAction(EditProfileAction.Save)

        assertEquals(R.string.auth_error_vehicle_brand_blank, vm.data().form.vehicleBrandErrorRes)
        assertNull(profileRepo.lastUpdatedProfile)
        assertFalse(vm.uiState.first().isSaving)
    }

    @Test
    fun `un pasajero que vacia todo el vehiculo lo borra al guardar`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = driver())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.PreferredModeChanged(PreferredMode.PASAJERO))
        vm.onAction(EditProfileAction.VehicleBrandChanged(""))
        vm.onAction(EditProfileAction.VehicleModelChanged(""))
        vm.onAction(EditProfileAction.VehicleColorChanged(""))
        vm.onAction(EditProfileAction.VehiclePlateChanged(""))
        vm.onAction(EditProfileAction.Save)

        assertEquals(EditProfileEffect.Saved, vm.effects.first())
        assertNull(profileRepo.lastUpdatedProfile?.vehicle)
    }

    @Test
    fun `un pasajero sin vehiculo puede cargar uno completo sin cambiar de modo`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = passenger())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.VehicleBrandChanged("Fiat"))
        vm.onAction(EditProfileAction.VehicleModelChanged("Cronos"))
        vm.onAction(EditProfileAction.VehicleColorChanged("Rojo"))
        vm.onAction(EditProfileAction.VehiclePlateChanged("AE 456 FG"))
        vm.onAction(EditProfileAction.Save)

        assertEquals(EditProfileEffect.Saved, vm.effects.first())
        assertEquals(PreferredMode.PASAJERO, profileRepo.lastUpdatedProfile?.preferredMode)
        assertEquals("AE456FG", profileRepo.lastUpdatedProfile?.vehicle?.plate)
    }

    @Test
    fun `rechaza telefono invalido`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = sampleUser())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.PhoneChanged("abc"))
        vm.onAction(EditProfileAction.Save)

        assertEquals(R.string.auth_error_phone_invalid, vm.data().form.phoneErrorRes)
        assertNull(profileRepo.lastUpdatedProfile)
    }

    @Test
    fun `rechaza patente invalida`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = driver())
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.VehiclePlateChanged("x"))
        vm.onAction(EditProfileAction.Save)

        assertEquals(R.string.auth_error_vehicle_plate_invalid, vm.data().form.vehiclePlateErrorRes)
        assertNull(profileRepo.lastUpdatedProfile)
    }

    @Test
    fun `cambiar la carrera limpia el error del campo`() = runTest {
        val vm = createViewModel(FakeProfileRepository(initialUser = sampleUser()))
        keepActive(vm)

        vm.onAction(EditProfileAction.CareerChanged(""))
        vm.onAction(EditProfileAction.Save)
        assertEquals(R.string.auth_error_career_blank, vm.data().form.careerErrorRes)

        vm.onAction(EditProfileAction.CareerChanged("Abogacía"))
        assertNull(vm.data().form.careerErrorRes)
        assertEquals("Abogacía", vm.data().form.career)
    }

    @Test
    fun `sin conexion guardar falla, avisa y conserva lo escrito`() = runTest {
        val profileRepo = FakeProfileRepository(initialUser = sampleUser()).apply {
            updateResult = AppResult.Failure(DataError.NO_CONNECTION)
        }
        val vm = createViewModel(profileRepo, online = false)
        keepActive(vm)

        vm.onAction(EditProfileAction.FullNameChanged("Lucía Editada"))
        vm.onAction(EditProfileAction.Save)

        val state = vm.uiState.first()
        assertEquals(R.string.common_error_no_connection, state.errorMessageRes)
        assertTrue(state.isOffline)
        assertFalse(state.isSaving)
        assertEquals("Lucía Editada", vm.data().form.fullName)

        // Editing again clears the notice so it does not look current
        vm.onAction(EditProfileAction.PhoneChanged("11 5555-1234"))
        assertNull(vm.uiState.first().errorMessageRes)
    }

    @Test
    fun `conserva ediciones sin guardar cuando Room emite un usuario actualizado`() = runTest {
        val initialUser = sampleUser()
        val profileRepo = FakeProfileRepository(initialUser = initialUser)
        val vm = createViewModel(profileRepo)
        keepActive(vm)

        vm.onAction(EditProfileAction.FullNameChanged("Lucía Editada"))
        profileRepo.currentUser.value = initialUser.copy(
            rating = Rating(average = 5.0, count = 20),
            profile = initialUser.profile.copy(fullName = "Nombre Desde Servidor"),
        )

        assertEquals("Lucía Editada", vm.data().form.fullName)
    }

    @Test
    fun `volver pide cerrar la pantalla`() = runTest {
        val vm = createViewModel(FakeProfileRepository(initialUser = sampleUser()))
        keepActive(vm)

        vm.onAction(EditProfileAction.Back)

        assertEquals(EditProfileEffect.NavigateBack, vm.effects.first())
    }

    @Test
    fun `withEditVehicle conserva el vehiculo segun el modo y lo que hay escrito`() {
        val empty = ProfileForm(preferredMode = PreferredMode.AMBOS, hasVehicle = true)
        assertFalse(empty.withEditVehicle().hasVehicle)

        val typed = empty.copy(vehicleBrand = "Fiat")
        assertTrue(typed.withEditVehicle().hasVehicle)

        val driverWithoutVehicle = ProfileForm(preferredMode = PreferredMode.CONDUCTOR)
        assertTrue(driverWithoutVehicle.withEditVehicle().hasVehicle)

        val passengerWithVehicle = typed.copy(preferredMode = PreferredMode.PASAJERO)
        assertTrue(passengerWithVehicle.withEditVehicle().hasVehicle)

        val passengerWithout = ProfileForm(preferredMode = PreferredMode.PASAJERO)
        assertFalse(passengerWithout.withEditVehicle().hasVehicle)
    }
}
