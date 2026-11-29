package com.example.uniride.presentation.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.usecase.auth.ObserveIsLoggedInUseCase
import com.example.uniride.domain.usecase.mode.ObserveCurrentAppModeUseCase
import com.example.uniride.domain.usecase.mode.SetAppModeUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.presentation.common.AppMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Shell of the app (G3): the session, the mode in use (chosen with the selector, kept between
 * launches, or the one of the profile) and the modes the profile allows. The mode itself is
 * decided by [ObserveCurrentAppModeUseCase], the same one Mis viajes reads.
 */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val observeIsLoggedIn: ObserveIsLoggedInUseCase,
    observeCurrentUser: ObserveCurrentUserUseCase,
    observeCurrentAppMode: ObserveCurrentAppModeUseCase,
    private val setAppMode: SetAppModeUseCase,
    appMessages: AppMessages,
) : ViewModel() {

    private val _effects = Channel<AppEffect>(Channel.BUFFERED)
    val effects: Flow<AppEffect> = _effects.receiveAsFlow()

    /** Messages ViewModels post for the snackbar of the shell (see [AppMessages]). */
    val messages: Flow<Int> = appMessages.messages

    private val pendingPush = MutableStateFlow<PushDestination?>(null)

    val uiState: StateFlow<AppUiState> = combine(
        observeIsLoggedIn(),
        observeCurrentUser(),
        observeCurrentAppMode(),
        pendingPush,
    ) { isLoggedIn, user, currentMode, push ->
        AppUiState(
            // With a session but without knowing the mode yet (no profile on the phone) the shell
            // keeps waiting, instead of starting in a mode that may be the wrong one
            session = when {
                !isLoggedIn -> SessionStatus.LOGGED_OUT
                currentMode == null -> SessionStatus.LOADING
                else -> SessionStatus.LOGGED_IN
            },
            appMode = currentMode?.mode ?: AppMode.PASAJERO,
            availableModes = currentMode?.availableModes ?: AppMode.entries.toSet(),
            userName = user?.profile?.fullName,
            pendingPush = push,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    init {
        notifyWhenSessionEnds()
    }

    fun onAction(action: AppAction) {
        when (action) {
            is AppAction.ChangeMode -> viewModelScope.launch { setAppMode(action.mode) }
            is AppAction.OpenFromPush -> openFromPush(action.destination)
            AppAction.PushOpened -> pendingPush.value = null
        }
    }

    /**
     * Waits until the session is read (a tapped push can start the app). Without a session the
     * push is ignored: after logging in, the user sees the same state on the start screen.
     *
     * The mode is saved like a choice made with the selector: the user is now acting in that
     * mode, and the selector takes them back.
     */
    private fun openFromPush(destination: PushDestination) {
        viewModelScope.launch {
            val state = uiState.first { it.session != SessionStatus.LOADING }
            if (state.session != SessionStatus.LOGGED_IN) return@launch
            if (destination.mode != state.appMode && destination.mode in state.availableModes) {
                setAppMode(destination.mode)
            }
            pendingPush.value = destination
        }
    }

    /** Only a session that was open and closed: opening the app without one is not an end. */
    private fun notifyWhenSessionEnds() {
        viewModelScope.launch {
            var wasLoggedIn = false
            observeIsLoggedIn().distinctUntilChanged().collect { isLoggedIn ->
                if (wasLoggedIn && !isLoggedIn) _effects.send(AppEffect.SessionEnded)
                wasLoggedIn = isLoggedIn
            }
        }
    }
}
