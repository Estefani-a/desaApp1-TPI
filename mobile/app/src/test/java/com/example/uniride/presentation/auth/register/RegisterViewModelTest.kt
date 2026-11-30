package com.example.uniride.presentation.auth.register

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.repository.RegisterOutcome
import com.example.uniride.domain.usecase.auth.RegisterUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.fake.FakeAccountRepository
import com.example.uniride.fake.FakeNetworkMonitor
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.auth.components.PasswordRequirement
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val accountRepo = FakeAccountRepository()

    private fun createViewModel() = RegisterViewModel(
        registerUseCase = RegisterUseCase(accountRepo),
        observeConnectivity = ObserveConnectivityUseCase(FakeNetworkMonitor(true)),
    )

    private fun TestScope.collectState(vm: RegisterViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
    }

    private fun fillAccountStep(vm: RegisterViewModel) {
        vm.onAction(RegisterAction.FullNameChanged("Juan Pérez"))
        vm.onAction(RegisterAction.EmailChanged("jperez@uade.edu.ar"))
        vm.onAction(RegisterAction.PasswordChanged("Secreta123"))
        vm.onAction(RegisterAction.ConfirmPasswordChanged("Secreta123"))
    }

    private fun fillProfileStep(vm: RegisterViewModel) {
        vm.onAction(RegisterAction.CareerChanged("Ingeniería en Informática"))
        vm.onAction(RegisterAction.PhoneChanged("+5491144445555"))
        vm.onAction(RegisterAction.TermsChanged(true))
    }

    /** Completes A3, goes to A4 and fills it as a passenger with the terms accepted. */
    private fun fillValidPassenger(vm: RegisterViewModel) {
        fillAccountStep(vm)
        vm.onAction(RegisterAction.Continue)
        fillProfileStep(vm)
    }

    // A3: datos de acceso

    @Test
    fun `continuar con los datos de acceso validos pasa al paso de perfil`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillAccountStep(vm)
        assertTrue(vm.uiState.value.canContinue)
        vm.onAction(RegisterAction.Continue)

        assertEquals(RegisterStep.PROFILE, vm.uiState.value.step)
    }

    @Test
    fun `continuar esta deshabilitado hasta que todo el paso es valido`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        assertFalse(vm.uiState.value.canContinue)
        fillAccountStep(vm)
        vm.onAction(RegisterAction.FullNameChanged(" "))
        assertFalse(vm.uiState.value.canContinue)
        vm.onAction(RegisterAction.FullNameChanged("Juan Pérez"))
        vm.onAction(RegisterAction.ConfirmPasswordChanged("Secreta12"))
        assertFalse(vm.uiState.value.canContinue)
    }

    @Test
    fun `registro rechaza correo fuera de dominio UADE`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillAccountStep(vm)
        vm.onAction(RegisterAction.EmailChanged("alumno@hotmail.com"))
        assertFalse(vm.uiState.value.canContinue)
        vm.onAction(RegisterAction.Continue)

        assertEquals(R.string.auth_error_email_domain, vm.uiState.first().emailErrorRes)
        assertEquals(RegisterStep.ACCOUNT, vm.uiState.value.step)
        assertNull(accountRepo.lastRegisteredEmail)
    }

    @Test
    fun `al salir del correo se avisa el dominio invalido`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        vm.onAction(RegisterAction.EmailChanged("alumno@gmail.com"))
        vm.onAction(RegisterAction.EmailFocusLost)

        assertEquals(R.string.auth_error_email_domain, vm.uiState.value.emailErrorRes)
    }

    @Test
    fun `registro rechaza confirmacion de contrasena que no coincide`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillAccountStep(vm)
        vm.onAction(RegisterAction.ConfirmPasswordChanged("OtraClave456"))
        vm.onAction(RegisterAction.ConfirmPasswordFocusLost)
        assertEquals(R.string.auth_error_password_mismatch, vm.uiState.value.confirmPasswordErrorRes)

        vm.onAction(RegisterAction.Continue)
        assertEquals(R.string.auth_error_password_mismatch, vm.uiState.first().confirmPasswordErrorRes)
        assertEquals(RegisterStep.ACCOUNT, vm.uiState.value.step)
    }

    @Test
    fun `la checklist marca en vivo los requisitos de PasswordPolicy`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        assertEquals(emptySet<PasswordRequirement>(), vm.uiState.value.metPasswordRequirements)

        vm.onAction(RegisterAction.PasswordChanged("abc"))
        assertEquals(setOf(PasswordRequirement.LETTER), vm.uiState.value.metPasswordRequirements)

        vm.onAction(RegisterAction.PasswordChanged("abcdefgh"))
        assertEquals(
            setOf(PasswordRequirement.MIN_LENGTH, PasswordRequirement.LETTER),
            vm.uiState.value.metPasswordRequirements,
        )

        // No uppercase needed: the rule is a letter and a number (docs/API.md §4.1)
        vm.onAction(RegisterAction.PasswordChanged("secreta123"))
        assertEquals(PasswordRequirement.entries.toSet(), vm.uiState.value.metPasswordRequirements)
    }

    @Test
    fun `volver desde el perfil regresa a los datos de acceso conservandolos`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.effects.test {
            vm.onAction(RegisterAction.Back)
            expectNoEvents()
        }

        val state = vm.uiState.value
        assertEquals(RegisterStep.ACCOUNT, state.step)
        assertEquals("jperez@uade.edu.ar", state.email)
        assertEquals("Secreta123", state.password)
        assertEquals("Juan Pérez", state.profile.fullName)
        assertEquals("+5491144445555", state.profile.phone)
    }

    @Test
    fun `volver desde los datos de acceso sale del registro`() = runTest {
        val vm = createViewModel()

        vm.effects.test {
            vm.onAction(RegisterAction.Back)
            assertEquals(RegisterEffect.NavigateBack, awaitItem())
        }
    }

    // A4: perfil

    @Test
    fun `crear cuenta requiere aceptar los terminos`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.onAction(RegisterAction.TermsChanged(false))
        assertFalse(vm.uiState.value.canSubmit)
        vm.onAction(RegisterAction.Submit)

        assertEquals(R.string.auth_register_terms_required, vm.uiState.value.termsErrorRes)
        assertNull(accountRepo.lastRegisteredEmail)

        vm.onAction(RegisterAction.TermsChanged(true))
        assertNull(vm.uiState.value.termsErrorRes)
        assertTrue(vm.uiState.value.canSubmit)
    }

    @Test
    fun `registro exitoso emite NavigateToCheckEmail con el correo normalizado`() = runTest {
        val vm = createViewModel()

        vm.effects.test {
            fillAccountStep(vm)
            vm.onAction(RegisterAction.EmailChanged("  JPEREZ@UADE.EDU.AR "))
            vm.onAction(RegisterAction.Continue)
            fillProfileStep(vm)
            vm.onAction(RegisterAction.Submit)

            assertEquals(RegisterEffect.NavigateToCheckEmail("jperez@uade.edu.ar"), awaitItem())
            assertEquals("jperez@uade.edu.ar", accountRepo.lastRegisteredEmail)
        }
    }

    @Test
    fun `registro con correo duplicado vuelve a los datos de acceso con el aviso`() = runTest {
        accountRepo.registerOutcome = RegisterOutcome.EmailAlreadyRegistered
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.onAction(RegisterAction.Submit)

        val state = vm.uiState.first()
        assertEquals(R.string.auth_register_email_exists, state.generalErrorRes)
        assertTrue(state.isEmailAlreadyRegistered)
        assertEquals(RegisterStep.ACCOUNT, state.step)
    }

    @Test
    fun `un fallo de red se muestra en el paso de perfil`() = runTest {
        accountRepo.registerOutcome = RegisterOutcome.Failed(DataError.NO_CONNECTION)
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.onAction(RegisterAction.Submit)

        val state = vm.uiState.first()
        assertEquals(RegisterStep.PROFILE, state.step)
        assertEquals(false, state.isSubmitting)
        assertTrue(state.generalErrorRes != null)
    }

    @Test
    fun `modo conductor exige todos los datos del vehiculo`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.onAction(RegisterAction.PreferredModeChanged(PreferredMode.CONDUCTOR))
        assertTrue(vm.uiState.value.profile.isVehicleRequired)
        assertTrue(vm.uiState.value.profile.hasVehicle)
        vm.onAction(RegisterAction.Submit)

        val profile = vm.uiState.first().profile
        assertEquals(R.string.auth_error_vehicle_brand_blank, profile.vehicleBrandErrorRes)
        assertEquals(R.string.auth_error_vehicle_plate_blank, profile.vehiclePlateErrorRes)
        assertEquals(RegisterStep.PROFILE, vm.uiState.value.step)
        assertNull(accountRepo.lastRegisteredEmail)
    }

    @Test
    fun `modo ambos sin vehiculo se registra sin vehiculo`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        vm.effects.test {
            fillValidPassenger(vm)
            vm.onAction(RegisterAction.PreferredModeChanged(PreferredMode.AMBOS))
            assertFalse(vm.uiState.value.profile.isVehicleRequired)
            assertFalse(vm.uiState.value.profile.hasVehicle)
            vm.onAction(RegisterAction.Submit)

            assertEquals(RegisterEffect.NavigateToCheckEmail("jperez@uade.edu.ar"), awaitItem())
            assertNull(accountRepo.lastRegisteredProfile?.vehicle)
        }
    }

    @Test
    fun `modo ambos con un dato del vehiculo pide el resto`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.onAction(RegisterAction.PreferredModeChanged(PreferredMode.AMBOS))
        vm.onAction(RegisterAction.VehicleBrandChanged("Fiat"))
        assertTrue(vm.uiState.value.profile.hasVehicle)
        vm.onAction(RegisterAction.Submit)

        assertEquals(R.string.auth_error_vehicle_model_blank, vm.uiState.first().profile.vehicleModelErrorRes)
        assertNull(accountRepo.lastRegisteredEmail)
    }

    @Test
    fun `modo pasajero no envia el vehiculo aunque se haya cargado`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.onAction(RegisterAction.PreferredModeChanged(PreferredMode.CONDUCTOR))
        vm.onAction(RegisterAction.VehicleBrandChanged("Fiat"))
        vm.onAction(RegisterAction.PreferredModeChanged(PreferredMode.PASAJERO))

        assertFalse(vm.uiState.value.profile.showsVehicle)
        assertFalse(vm.uiState.value.profile.hasVehicle)
        // The typed data is kept in case the user chooses a driving mode again
        assertEquals("Fiat", vm.uiState.value.profile.vehicleBrand)
    }

    @Test
    fun `registro rechaza telefono con formato invalido`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.onAction(RegisterAction.PhoneChanged("hola"))
        vm.onAction(RegisterAction.Submit)

        assertEquals(R.string.auth_error_phone_invalid, vm.uiState.first().profile.phoneErrorRes)
        assertNull(accountRepo.lastRegisteredEmail)
    }

    @Test
    fun `registro rechaza patente con formato invalido`() = runTest {
        val vm = createViewModel()
        collectState(vm)

        fillValidPassenger(vm)
        vm.onAction(RegisterAction.PreferredModeChanged(PreferredMode.CONDUCTOR))
        vm.onAction(RegisterAction.VehicleBrandChanged("Ford"))
        vm.onAction(RegisterAction.VehicleModelChanged("Ka"))
        vm.onAction(RegisterAction.VehicleColorChanged("Rojo"))
        vm.onAction(RegisterAction.VehiclePlateChanged("AB123!"))
        vm.onAction(RegisterAction.Submit)

        assertEquals(R.string.auth_error_vehicle_plate_invalid, vm.uiState.first().profile.vehiclePlateErrorRes)
        assertNull(accountRepo.lastRegisteredEmail)
    }
}
