package com.example.uniride.presentation.auth.checkemail

import androidx.annotation.StringRes

data class CheckEmailUiState(
    val email: String = "",
    @param:StringRes val errorMessageRes: Int? = null,
    val isResending: Boolean = false,
    /** Seconds until "Reenviar enlace" is enabled again (0:59 in the mockup); 0 when it is. */
    val resendSecondsLeft: Int = 0,
    val isOffline: Boolean = false,
)

sealed interface CheckEmailAction {
    data object ResendActivation : CheckEmailAction
}

sealed interface CheckEmailEffect {
    /** A new link was sent: the snackbar "Te enviamos un nuevo enlace". */
    data object LinkResent : CheckEmailEffect
}
