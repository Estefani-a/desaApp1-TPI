package com.example.uniride.presentation.auth.register

import androidx.annotation.StringRes
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.validation.EmailValidationResult
import com.example.uniride.domain.validation.EmailValidator
import com.example.uniride.domain.validation.PasswordPolicy
import com.example.uniride.domain.validation.PasswordValidationError
import com.example.uniride.domain.validation.PasswordValidationResult
import com.example.uniride.presentation.common.ProfileForm

/**
 * The two steps of the sign-up, in one destination and one ViewModel: A3 (access data) and A4
 * (profile). Going back from [PROFILE] returns to [ACCOUNT] with everything that was typed.
 */
enum class RegisterStep { ACCOUNT, PROFILE }

/**
 * One line of the live checklist of A3. The rules are the ones of [PasswordPolicy] (the backend
 * asks for the same), not the "una mayúscula" of the mockup.
 */
enum class PasswordRequirement(val violatedBy: PasswordValidationError) {
    MIN_LENGTH(PasswordValidationError.TOO_SHORT),
    LETTER(PasswordValidationError.MISSING_LETTER),
    DIGIT(PasswordValidationError.MISSING_DIGIT),
}

data class RegisterUiState(
    val step: RegisterStep = RegisterStep.ACCOUNT,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val profile: ProfileForm = ProfileForm(),
    val acceptedTerms: Boolean = false,
    @param:StringRes val emailErrorRes: Int? = null,
    @param:StringRes val passwordErrorRes: Int? = null,
    @param:StringRes val confirmPasswordErrorRes: Int? = null,
    @param:StringRes val termsErrorRes: Int? = null,
    @param:StringRes val generalErrorRes: Int? = null,
    /** The email is already registered (A3): the notice offers "Ingresar". */
    val isEmailAlreadyRegistered: Boolean = false,
    val isSubmitting: Boolean = false,
    val isOffline: Boolean = false,
) {
    private val passwordErrors: Set<PasswordValidationError>
        get() = when (val result = PasswordPolicy.validate(password)) {
            PasswordValidationResult.Valid -> emptySet()
            is PasswordValidationResult.Invalid -> result.errors
        }

    /** Requirements of the password that are met right now, for the checklist of A3. */
    val metPasswordRequirements: Set<PasswordRequirement>
        get() {
            val errors = passwordErrors
            if (PasswordValidationError.BLANK in errors) return emptySet()
            return PasswordRequirement.entries.filterNot { it.violatedBy in errors }.toSet()
        }

    val isEmailValid: Boolean
        get() = EmailValidator.validate(email) == EmailValidationResult.Valid

    /** A3 note: "Continuar" is enabled only with every field of the step valid. */
    val canContinue: Boolean
        get() = profile.fullName.isNotBlank() &&
            isEmailValid &&
            passwordErrors.isEmpty() &&
            confirmPassword == password

    /** The vehicle block of A4 shows up when the mode includes driving. */
    val showsVehicle: Boolean
        get() = profile.preferredMode != PreferredMode.PASAJERO

    /** Only [PreferredMode.CONDUCTOR] requires the vehicle (ProfileValidator); with AMBOS it is optional. */
    val isVehicleRequired: Boolean
        get() = profile.preferredMode == PreferredMode.CONDUCTOR

    val canSubmit: Boolean
        get() = acceptedTerms && !isSubmitting
}

sealed interface RegisterAction {
    data class EmailChanged(val value: String) : RegisterAction
    data class PasswordChanged(val value: String) : RegisterAction
    data class ConfirmPasswordChanged(val value: String) : RegisterAction
    data class FullNameChanged(val value: String) : RegisterAction
    data object FullNameFocusLost : RegisterAction
    data object EmailFocusLost : RegisterAction
    data object ConfirmPasswordFocusLost : RegisterAction
    data object Continue : RegisterAction
    data object Back : RegisterAction
    data class CareerChanged(val value: String) : RegisterAction
    data class PhoneChanged(val value: String) : RegisterAction
    data class PreferredModeChanged(val mode: PreferredMode) : RegisterAction
    data class VehicleBrandChanged(val value: String) : RegisterAction
    data class VehicleModelChanged(val value: String) : RegisterAction
    data class VehicleColorChanged(val value: String) : RegisterAction
    data class VehiclePlateChanged(val value: String) : RegisterAction
    data class TermsChanged(val accepted: Boolean) : RegisterAction
    data object Submit : RegisterAction
}

sealed interface RegisterEffect {
    data class NavigateToCheckEmail(val email: String) : RegisterEffect

    /** Back from A3: leaves the sign-up and returns to the login. */
    data object NavigateBack : RegisterEffect
}
