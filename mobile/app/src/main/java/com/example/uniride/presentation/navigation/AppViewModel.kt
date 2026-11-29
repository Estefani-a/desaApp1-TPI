package com.example.uniride.presentation.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.core.result.AppResult
import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.usecase.auth.ObserveIsLoggedInUseCase
import com.example.uniride.domain.usecase.mode.CurrentAppMode
import com.example.uniride.domain.usecase.mode.ObserveCurrentAppModeUseCase
import com.example.uniride.domain.usecase.mode.SetAppModeUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.profile.RefreshProfileUseCase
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
    private val observeCurrentAppMode: ObserveCurrentAppModeUseCase,
    private val refreshProfile: RefreshProfileUseCase,
    private val setAppMode: SetAppModeUseCase,
    appMessages: AppMessages,
) : ViewModel() {

    private val _effects = Channel<AppEffect>(Channel.BUFFERED)
    val effects: Flow<AppEffect> = _effects.receiveAsFlow()

    /** Messages ViewModels post for the snackbar of the shell (see [AppMessages]). */
    val messages: Flow<Int> = appMessages.messages

    private val pendingPush = MutableStateFlow<PushDestination?>(null)

    /** The last mode the shell knew while there was a session: a passing `null` does not take it away. */
    private var lastKnownMode: CurrentAppMode? = null

    /** The profile could not be brought: the shell stops waiting and starts as a passenger. */
    private val profileUnavailable = MutableStateFlow(false)

    private var isRefreshingProfile = false

    val uiState: StateFlow<AppUiState> = combine(
        observeIsLoggedIn(),
        observeCurrentUser(),
        observeCurrentAppMode(),
        pendingPush,
        profileUnavailable,
    ) { isLoggedIn, user, currentMode, push, unavailable ->
        if (!isLoggedIn) lastKnownMode = null
        if (currentMode != null) lastKnownMode = currentMode
        // Room may emit `null` for a moment while the profile is replaced: the last mode stays
        val mode = currentMode ?: lastKnownMode
        AppUiState(
            // LOADING only until the mode is known the first time: with a session but without a
            // profile on the phone the shell waits for it (see [loadMissingProfile]) instead of
            // starting in a mode that may be the wrong one, and gives up if it cannot be brought
            session = when {
                !isLoggedIn -> SessionStatus.LOGGED_OUT
                mode == null && !unavailable -> SessionStatus.LOADING
                else -> SessionStatus.LOGGED_IN
            },
            appMode = mode?.mode ?: AppMode.PASAJERO,
            availableModes = mode?.availableModes
                ?: if (unavailable) setOf(AppMode.PASAJERO) else AppMode.entries.toSet(),
            userName = user?.profile?.fullName,
            pendingPush = push,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    init {
        notifyWhenSessionEnds()
        loadMissingProfile()
    }

    /**
     * A session without a profile on the phone and without a mode chosen: the profile is asked for
     * once. If it cannot be brought, the shell goes on as a passenger instead of waiting forever.
     */
    private fun loadMissingProfile() {
        viewModelScope.launch {
            combine(observeIsLoggedIn(), observeCurrentAppMode()) { loggedIn, mode -> loggedIn to mode }
                .distinctUntilChanged()
                .collect { (loggedIn, mode) ->
                    when {
                        !loggedIn || mode != null -> profileUnavailable.value = false
                        lastKnownMode == null && !isRefreshingProfile -> {
                            isRefreshingProfile = true
                            try {
                                if (refreshProfile() is AppResult.Failure) profileUnavailable.value = true
                            } finally {
                                isRefreshingProfile = false
                            }
                        }
                    }
                }
        }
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
