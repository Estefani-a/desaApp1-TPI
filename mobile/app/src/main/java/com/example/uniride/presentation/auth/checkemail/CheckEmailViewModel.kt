package com.example.uniride.presentation.auth.checkemail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.domain.usecase.auth.ResendActivationResult
import com.example.uniride.domain.usecase.auth.ResendActivationUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.presentation.auth.components.ResendCountdown
import com.example.uniride.presentation.auth.components.messageRes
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
 * A5 "Verificá tu correo" ViewModel (RF01). Counts the wait to resend the link (60 s) and, when
 * the screen is opened from the login with a pending account (A2d, [RESEND_ON_OPEN_KEY]), sends
 * the link again as soon as it opens.
 */
@HiltViewModel
class CheckEmailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val resendActivationUseCase: ResendActivationUseCase,
    observeConnectivity: ObserveConnectivityUseCase,
) : ViewModel() {

    private val email: String = savedStateHandle.get<String>(EMAIL_KEY).orEmpty()

    private val countdown = ResendCountdown(viewModelScope)
    private val formState = MutableStateFlow(CheckEmailUiState(email = email))

    val uiState: StateFlow<CheckEmailUiState> = combine(
        formState,
        observeConnectivity(),
        countdown.secondsLeft,
    ) { state, isOnline, secondsLeft ->
        state.copy(isOffline = !isOnline, resendSecondsLeft = secondsLeft)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CheckEmailUiState(email = email),
    )

    private val _effects = Channel<CheckEmailEffect>(Channel.BUFFERED)
    val effects: Flow<CheckEmailEffect> = _effects.receiveAsFlow()

    init {
        val resendOnOpen = savedStateHandle.get<Boolean>(RESEND_ON_OPEN_KEY) == true &&
            savedStateHandle.get<Boolean>(RESENT_ON_OPEN_KEY) != true
        if (resendOnOpen) {
            // Once per screen: recreating the ViewModel must not send the mail again
            savedStateHandle[RESENT_ON_OPEN_KEY] = true
            resend()
        } else {
            // The mail was just sent by the sign-up
            countdown.start()
        }
    }

    fun onAction(action: CheckEmailAction) {
        when (action) {
            CheckEmailAction.ResendActivation -> if (countdown.secondsLeft.value == 0) resend()
        }
    }

    private fun resend() {
        if (formState.value.isResending) return

        formState.update { it.copy(isResending = true, errorMessageRes = null) }
        viewModelScope.launch {
            when (val result = resendActivationUseCase(email)) {
                ResendActivationResult.Sent -> {
                    formState.update { it.copy(isResending = false) }
                    countdown.start()
                    _effects.send(CheckEmailEffect.LinkResent)
                }
                is ResendActivationResult.InvalidEmail -> formState.update {
                    it.copy(isResending = false, errorMessageRes = result.error.messageRes())
                }
                is ResendActivationResult.Failed -> formState.update {
                    it.copy(isResending = false, errorMessageRes = result.error.messageRes())
                }
            }
        }
    }

    companion object {
        const val EMAIL_KEY = "email"
        const val RESEND_ON_OPEN_KEY = "resendOnOpen"
        internal const val RESENT_ON_OPEN_KEY = "resentOnOpen"
    }
}
