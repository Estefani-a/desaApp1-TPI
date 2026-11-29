package com.example.uniride.presentation.navigation

import com.example.uniride.domain.model.AppMode

/** Whether there is a session. [LOADING] only while the session is read when the app opens or, with
 * a session, while the mode is not known yet (nothing chosen and no profile on the phone). */
enum class SessionStatus { LOADING, LOGGED_IN, LOGGED_OUT }

/**
 * State of the shell: the session decides where the app starts, and the profile which modes the
 * selector offers.
 *
 * @param appMode mode in use: the one chosen last if the profile allows it
 * @param availableModes modes the selector offers; with one, the selector is hidden
 * @param userName full name of the user, for the initials of the Perfil tab; `null` until the
 * profile loads
 * @param pendingPush screen of a tapped push that the shell still has to open. It is state and
 * not an effect so it survives a rotation while the session loads.
 */
data class AppUiState(
    val session: SessionStatus = SessionStatus.LOADING,
    val appMode: AppMode = AppMode.PASAJERO,
    val availableModes: Set<AppMode> = AppMode.entries.toSet(),
    val userName: String? = null,
    val pendingPush: PushDestination? = null,
)

sealed interface AppAction {
    data class ChangeMode(val mode: AppMode) : AppAction

    /** A push was tapped: the activity got its intent. */
    data class OpenFromPush(val destination: PushDestination) : AppAction

    /** The shell opened [AppUiState.pendingPush]. */
    data object PushOpened : AppAction
}

sealed interface AppEffect {
    /** The session ended (logout, or a 401 anywhere): back to the start of the auth graph. */
    data object SessionEnded : AppEffect
}
