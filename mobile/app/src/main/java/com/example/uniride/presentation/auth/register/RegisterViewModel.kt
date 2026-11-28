package com.example.uniride.presentation.auth.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.R
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.usecase.auth.RegisterResult
import com.example.uniride.domain.usecase.auth.RegisterUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.validation.EmailValidationResult
import com.example.uniride.domain.validation.EmailValidator
import com.example.uniride.domain.validation.PasswordPolicy
import com.example.uniride.domain.validation.PasswordValidationResult
import com.example.uniride.domain.validation.ProfileValidationError
import com.example.uniride.presentation.auth.components.messageRes
import com.example.uniride.presentation.common.ProfileForm
import com.example.uniride.presentation.common.messageRes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Sign-up in two steps (RF01): A3 access data and A4 profile share this ViewModel, and
 * [RegisterUiState.step] says which one is shown. The final rules are still checked by
 * [RegisterUseCase]; A3 only checks its own fields to enable "Continuar".
 */
@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase,
    observeConnectivity: ObserveConnectivityUseCase,
) : ViewModel() {

    private val formState = MutableStateFlow(RegisterUiState())

    private val _effects = Channel<RegisterEffect>(Channel.BUFFERED)
    val effects: Flow<RegisterEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<RegisterUiState> = combine(
        formState,
        observeConnectivity(),
    ) { state, isOnline ->
        state.copy(isOffline = !isOnline)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RegisterUiState(),
    )

    fun onAction(action: RegisterAction) {
        when (action) {
            is RegisterAction.EmailChanged -> formState.update {
                it.copy(
                    email = action.value,
                    emailErrorRes = null,
                    generalErrorRes = null,
                    isEmailAlreadyRegistered = false,
                )
            }
            is RegisterAction.PasswordChanged -> formState.update {
                it.copy(
                    password = action.value,
                    passwordErrorRes = null,
                    // The confirmation is checked again when the user leaves it
                    confirmPasswordErrorRes = null,
                    generalErrorRes = null,
                )
            }
            is RegisterAction.ConfirmPasswordChanged -> formState.update {
                it.copy(confirmPassword = action.value, confirmPasswordErrorRes = null, generalErrorRes = null)
            }
            is RegisterAction.FullNameChanged -> updateProfile { copy(fullName = action.value, fullNameErrorRes = null) }
            RegisterAction.FullNameFocusLost -> formState.update {
                it.copy(profile = it.profile.copy(fullNameErrorRes = fullNameErrorRes(it.profile.fullName)))
            }
            RegisterAction.EmailFocusLost -> formState.update {
                if (it.email.isBlank()) it else it.copy(emailErrorRes = emailErrorRes(it.email))
            }
            RegisterAction.ConfirmPasswordFocusLost -> formState.update {
                if (it.confirmPassword.isEmpty()) it else it.copy(confirmPasswordErrorRes = confirmErrorRes(it))
            }
            RegisterAction.Continue -> continueToProfile()
            RegisterAction.Back -> goBack()
            is RegisterAction.CareerChanged -> updateProfile { copy(career = action.value, careerErrorRes = null) }
            is RegisterAction.PhoneChanged -> updateProfile { copy(phone = action.value, phoneErrorRes = null) }
            is RegisterAction.PreferredModeChanged -> updateProfile { withPreferredMode(action.mode) }
            is RegisterAction.VehicleBrandChanged ->
                updateProfile { copy(vehicleBrand = action.value, vehicleBrandErrorRes = null) }
            is RegisterAction.VehicleModelChanged ->
                updateProfile { copy(vehicleModel = action.value, vehicleModelErrorRes = null) }
            is RegisterAction.VehicleColorChanged ->
                updateProfile { copy(vehicleColor = action.value, vehicleColorErrorRes = null) }
            is RegisterAction.VehiclePlateChanged ->
                updateProfile { copy(vehiclePlate = action.value, vehiclePlateErrorRes = null) }
            is RegisterAction.TermsChanged -> formState.update {
                it.copy(acceptedTerms = action.accepted, termsErrorRes = null)
            }
            RegisterAction.Submit -> submit()
        }
    }

    /** Applies [change] to the profile and recomputes whether a vehicle is sent (see [withRegisterVehicle]). */
    private fun updateProfile(change: ProfileForm.() -> ProfileForm) {
        formState.update {
            it.copy(profile = it.profile.change().withRegisterVehicle(), generalErrorRes = null)
        }
    }

    private fun continueToProfile() {
        val current = formState.value
        if (current.isSubmitting) return
        val emailError = emailErrorRes(current.email)
        val passwordError = (PasswordPolicy.validate(current.password) as? PasswordValidationResult.Invalid)
            ?.primaryError?.messageRes()
        val confirmError = confirmErrorRes(current)
        val fullNameError = fullNameErrorRes(current.profile.fullName)

        formState.update {
            if (emailError == null && passwordError == null && confirmError == null && fullNameError == null) {
                it.copy(step = RegisterStep.PROFILE, generalErrorRes = null, isEmailAlreadyRegistered = false)
            } else {
                it.copy(
                    emailErrorRes = emailError,
                    passwordErrorRes = passwordError,
                    confirmPasswordErrorRes = confirmError,
                    profile = it.profile.copy(fullNameErrorRes = fullNameError),
                )
            }
        }
    }

    private fun goBack() {
        val current = formState.value
        if (current.isSubmitting) return
        when (current.step) {
            RegisterStep.PROFILE -> formState.update { it.copy(step = RegisterStep.ACCOUNT, generalErrorRes = null) }
            RegisterStep.ACCOUNT -> _effects.trySend(RegisterEffect.NavigateBack)
        }
    }

    private fun submit() {
        val current = formState.value
        if (current.isSubmitting) return
        if (!current.acceptedTerms) {
            // Local requirement of A4: the terms are not sent to the backend (docs/API.md §4.1)
            formState.update { it.copy(termsErrorRes = R.string.auth_register_terms_required) }
            return
        }

        val normalizedEmail = EmailValidator.normalize(current.email)
        formState.update {
            it.copy(
                isSubmitting = true,
                emailErrorRes = null,
                passwordErrorRes = null,
                confirmPasswordErrorRes = null,
                profile = it.profile.clearErrors(),
                generalErrorRes = null,
                isEmailAlreadyRegistered = false,
            )
        }
        viewModelScope.launch {
            when (
                val result = registerUseCase(
                    email = current.email,
                    password = current.password,
                    profile = current.profile.toProfile(),
                    confirmPassword = current.confirmPassword,
                )
            ) {
                RegisterResult.Registered -> {
                    formState.update { it.copy(isSubmitting = false) }
                    _effects.send(RegisterEffect.NavigateToCheckEmail(normalizedEmail))
                }
                is RegisterResult.Invalid -> formState.update { it.withInvalid(result) }
                RegisterResult.EmailAlreadyRegistered -> formState.update {
                    // A3 note: the notice goes next to the email, with "Ingresar"
                    it.copy(
                        isSubmitting = false,
                        step = RegisterStep.ACCOUNT,
                        generalErrorRes = R.string.auth_register_email_exists,
                        isEmailAlreadyRegistered = true,
                    )
                }
                is RegisterResult.Failed -> formState.update {
                    it.copy(isSubmitting = false, generalErrorRes = result.error.messageRes())
                }
            }
        }
    }

    private fun RegisterUiState.withInvalid(result: RegisterResult.Invalid): RegisterUiState {
        val confirmErrorRes = when {
            result.confirmPasswordBlank -> R.string.auth_error_password_blank
            result.passwordMismatch -> R.string.auth_error_password_mismatch
            else -> null
        }
        val accountStepInvalid = result.emailError != null ||
            result.passwordErrors.isNotEmpty() ||
            confirmErrorRes != null ||
            ProfileValidationError.FULL_NAME_BLANK in result.profileErrors
        return copy(
            isSubmitting = false,
            // A field of A3 is wrong: the user goes back to it
            step = if (accountStepInvalid) RegisterStep.ACCOUNT else step,
            emailErrorRes = result.emailError?.messageRes(),
            passwordErrorRes = result.passwordErrors.firstOrNull()?.messageRes(),
            confirmPasswordErrorRes = confirmErrorRes,
            profile = profile.withErrors(result.profileErrors).let { form ->
                // In A4 the career is a selector: "Elegí", not "Ingresá"
                if (ProfileValidationError.CAREER_BLANK in result.profileErrors) {
                    form.copy(careerErrorRes = R.string.auth_register_error_career_select)
                } else {
                    form
                }
            },
        )
    }

    private fun emailErrorRes(email: String): Int? =
        (EmailValidator.validate(email) as? EmailValidationResult.Invalid)?.error?.messageRes()

    private fun fullNameErrorRes(fullName: String): Int? =
        if (fullName.isBlank()) ProfileValidationError.FULL_NAME_BLANK.messageRes() else null

    private fun confirmErrorRes(state: RegisterUiState): Int? = when {
        state.confirmPassword.isEmpty() -> R.string.auth_error_password_blank
        state.confirmPassword != state.password -> R.string.auth_error_password_mismatch
        else -> null
    }
}

/**
 * A4 has no "Tengo vehículo" switch: the vehicle is sent when the mode includes driving and,
 * with [PreferredMode.AMBOS] (optional), only when the user typed something in it.
 * [PreferredMode.CONDUCTOR] always sends it, so ProfileValidator asks for every field.
 */
internal fun ProfileForm.withRegisterVehicle(): ProfileForm {
    val hasVehicle = when (preferredMode) {
        PreferredMode.PASAJERO -> false
        PreferredMode.CONDUCTOR -> true
        PreferredMode.AMBOS -> hasAnyVehicleField()
    }
    return if (hasVehicle == this.hasVehicle) this else withHasVehicle(hasVehicle)
}
