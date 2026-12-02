package com.example.uniride.presentation.auth.resetpassword

import androidx.annotation.StringRes
import com.example.uniride.presentation.auth.components.PasswordRequirement
import com.example.uniride.presentation.auth.components.metPasswordRequirements

data class ResetPasswordUiState(
    val newPassword: String = "",
    val confirmPassword: String = "",
    @param:StringRes val passwordErrorRes: Int? = null,
    @param:StringRes val confirmPasswordErrorRes: Int? = null,
    @param:StringRes val generalErrorRes: Int? = null,
    /** The link expired or was already used (A9): the notice offers "Pedir un enlace nuevo". */
    val isLinkInvalid: Boolean = false,
    val isSubmitting: Boolean = false,
    val isOffline: Boolean = false,
) {
    /** Requirements of the new password that are met right now, for the checklist of A9. */
    val metPasswordRequirements: Set<PasswordRequirement>
        get() = metPasswordRequirements(newPassword)
}

sealed interface ResetPasswordAction {
    data class NewPasswordChanged(val value: String) : ResetPasswordAction
    data class ConfirmPasswordChanged(val value: String) : ResetPasswordAction
    data object Submit : ResetPasswordAction
}

sealed interface ResetPasswordEffect {
    /** The password was changed: back to A2 with the snackbar "Contraseña actualizada". */
    data object PasswordUpdated : ResetPasswordEffect
}
