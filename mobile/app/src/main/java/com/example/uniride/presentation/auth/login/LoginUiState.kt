package com.example.uniride.presentation.auth.login

import androidx.annotation.StringRes

/**
 * State of A2 Login.
 *
 * @param isEmailVerified the email passed the @uade.edu.ar check when leaving the field: the field
 * shows the green check and "Dominio @uade.edu.ar verificado"
 * @param notice banner above the form after an attempt (A2c, A2d or no connection)
 */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    @param:StringRes val emailErrorRes: Int? = null,
    @param:StringRes val passwordErrorRes: Int? = null,
    val isEmailVerified: Boolean = false,
    val notice: LoginNotice? = null,
    val isSubmitting: Boolean = false,
    /** "Reenviar enlace" of A2d is sending the activation mail. */
    val isResendingActivation: Boolean = false,
    val isOffline: Boolean = false,
) {
    /** A2b: with a field in error the button stays disabled until the user edits it. */
    val canSubmit: Boolean
        get() = !isSubmitting && emailErrorRes == null && passwordErrorRes == null
}

/** Banner of A2 above the form. */
sealed interface LoginNotice {
    /** A2c: 401. The email stays and the password is cleared. */
    data object InvalidCredentials : LoginNotice

    /**
     * A2d: the account exists but its activation link was not opened yet. If sending the mail
     * again failed, [resendErrorRes] says why and "Reenviar enlace" is still there to try again.
     */
    data class NotActivated(@param:StringRes val resendErrorRes: Int? = null) : LoginNotice

    /** The attempt failed for lack of network: same banner with "Reintentar" (A2c note). */
    data object NoConnection : LoginNotice

    /** Any other failure (server, timeout…). */
    data class Failed(@param:StringRes val messageRes: Int) : LoginNotice
}

sealed interface LoginAction {
    data class EmailChanged(val value: String) : LoginAction
    data class PasswordChanged(val value: String) : LoginAction

    /** The email field lost the focus: live check of the domain (A2, RNF05). */
    data object EmailFocusLost : LoginAction

    /** The password field lost the focus: an empty password is marked (A2b). */
    data object PasswordFocusLost : LoginAction
    data object Submit : LoginAction

    /** A2d "Reenviar enlace": sends the activation mail again and, once sent, opens A5. */
    data object ResendActivation : LoginAction
}

sealed interface LoginEffect {
    data object NavigateToMain : LoginEffect

    /** The activation mail was sent again to [email]: A5 shows it and the countdown to send it again. */
    data class NavigateToCheckEmail(val email: String) : LoginEffect
}
