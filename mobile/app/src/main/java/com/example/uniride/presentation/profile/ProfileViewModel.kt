package com.example.uniride.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.core.result.AppResult
import com.example.uniride.domain.usecase.auth.LogoutUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.profile.RefreshProfileUseCase
import com.example.uniride.presentation.common.ContentState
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
 * D1 Perfil ViewModel (RF01). Reads the cached user from Room and refreshes it in the background.
 * Editing lives in D2 ([EditProfileViewModel]); this one only opens it and handles the logout (D3).
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val observeCurrentUserUseCase: ObserveCurrentUserUseCase,
    private val refreshProfileUseCase: RefreshProfileUseCase,
    private val logoutUseCase: LogoutUseCase,
    observeConnectivity: ObserveConnectivityUseCase,
) : ViewModel() {

    private val _effects = Channel<ProfileEffect>(Channel.BUFFERED)
    val effects: Flow<ProfileEffect> = _effects.receiveAsFlow()

    private val screenState = MutableStateFlow(ProfileUiState())

    val uiState: StateFlow<ProfileUiState> = combine(
        screenState,
        observeConnectivity(),
    ) { state, isOnline ->
        state.copy(isOffline = !isOnline)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(),
    )

    init {
        observeUser()
        refresh()
    }

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.RetryLoad -> refresh()
            ProfileAction.EditProfile -> _effects.trySend(ProfileEffect.NavigateToEdit)
            ProfileAction.RequestLogout -> screenState.update { it.copy(showLogoutDialog = true) }
            ProfileAction.DismissLogoutDialog -> screenState.update { it.copy(showLogoutDialog = false) }
            ProfileAction.ConfirmLogout -> logout()
        }
    }

    private fun observeUser() {
        viewModelScope.launch {
            observeCurrentUserUseCase().collect { user ->
                if (user != null) {
                    screenState.update { it.copy(content = ContentState.Success(user.toProfileData())) }
                }
            }
        }
    }

    private fun refresh() {
        screenState.update { state ->
            if (state.content is ContentState.Success) state else state.copy(content = ContentState.Loading)
        }
        viewModelScope.launch {
            when (val result = refreshProfileUseCase()) {
                is AppResult.Success -> screenState.update { state ->
                    if (state.content is ContentState.Success) state else state.copy(content = ContentState.Empty)
                }
                is AppResult.Failure -> screenState.update { state ->
                    if (state.content is ContentState.Success) {
                        state
                    } else {
                        state.copy(
                            content = ContentState.Error(
                                messageRes = result.error.messageRes(),
                                canRetry = true,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun logout() {
        if (screenState.value.isLoggingOut) return
        screenState.update { it.copy(showLogoutDialog = false, isLoggingOut = true) }
        viewModelScope.launch {
            logoutUseCase()
            screenState.update { it.copy(isLoggingOut = false) }
        }
    }
}
