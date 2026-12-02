package com.example.uniride.presentation.auth.resetpassword

import androidx.annotation.StringRes

/**
 * A7 Recuperar contraseña and, once the mail is sent ([isSent]), A8 Correo enviado: the same
 * destination, so going back from A8 does not return to a form that was already used.
 */
data class ForgotPasswordUiState(
    val email: String = "",
    @param:StringRes val emailErrorRes: Int? = null,
    @param:StringRes val generalErrorRes: Int? = null,
    val isSubmitting: Boolean = false,
    val isSent: Boolean = false,
    /** A8: the "Reenviar enlace" is in flight. */
    val isResending: Boolean = false,
    /** A8: seconds until "Reenviar enlace" is enabled again (0:59 in the mockup); 0 when it is. */
    val resendSecondsLeft: Int = 0,
    val isOffline: Boolean = false,
)

sealed interface ForgotPasswordAction {
    data class EmailChanged(val value: String) : ForgotPasswordAction
    data object Submit : ForgotPasswordAction
    data object Resend : ForgotPasswordAction
}

sealed interface ForgotPasswordEffect {
    /** A8: a new link was sent, the snackbar "Te enviamos un nuevo enlace". */
    data object LinkResent : ForgotPasswordEffect
}
