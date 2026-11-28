package com.example.uniride.presentation.auth.resetpassword

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.domain.usecase.auth.RequestPasswordResetResult
import com.example.uniride.domain.usecase.auth.RequestPasswordResetUseCase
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

/** A7 / A8 password recovery request ViewModel (RF01), with the wait to resend the link. */
@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(
    private val requestPasswordResetUseCase: RequestPasswordResetUseCase,
    observeConnectivity: ObserveConnectivityUseCase,
) : ViewModel() {

    private val countdown = ResendCountdown(viewModelScope)
    private val formState = MutableStateFlow(ForgotPasswordUiState())

    val uiState: StateFlow<ForgotPasswordUiState> = combine(
        formState,
        observeConnectivity(),
        countdown.secondsLeft,
    ) { state, isOnline, secondsLeft ->
        state.copy(isOffline = !isOnline, resendSecondsLeft = secondsLeft)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ForgotPasswordUiState(),
    )

    private val _effects = Channel<ForgotPasswordEffect>(Channel.BUFFERED)
    val effects: Flow<ForgotPasswordEffect> = _effects.receiveAsFlow()

    fun onAction(action: ForgotPasswordAction) {
        when (action) {
            is ForgotPasswordAction.EmailChanged -> formState.update {
                it.copy(email = action.value, emailErrorRes = null, generalErrorRes = null)
            }
            ForgotPasswordAction.Submit -> submit()
            ForgotPasswordAction.Resend -> if (countdown.secondsLeft.value == 0) resend()
        }
    }

    private fun submit() {
        val current = formState.value
        if (current.isSubmitting) return

        formState.update { it.copy(isSubmitting = true, emailErrorRes = null, generalErrorRes = null) }
        viewModelScope.launch {
            when (val result = requestPasswordResetUseCase(current.email)) {
                RequestPasswordResetResult.Sent -> {
                    formState.update { it.copy(isSubmitting = false, isSent = true) }
                    countdown.start()
                }
                is RequestPasswordResetResult.InvalidEmail -> formState.update {
                    it.copy(isSubmitting = false, emailErrorRes = result.error.messageRes())
                }
                is RequestPasswordResetResult.Failed -> formState.update {
                    it.copy(isSubmitting = false, generalErrorRes = result.error.messageRes())
                }
            }
        }
    }

    private fun resend() {
        val current = formState.value
        if (current.isResending) return

        formState.update { it.copy(isResending = true, generalErrorRes = null) }
        viewModelScope.launch {
            when (val result = requestPasswordResetUseCase(current.email)) {
                RequestPasswordResetResult.Sent -> {
                    formState.update { it.copy(isResending = false) }
                    countdown.start()
                    _effects.send(ForgotPasswordEffect.LinkResent)
                }
                is RequestPasswordResetResult.InvalidEmail -> formState.update {
                    it.copy(isResending = false, generalErrorRes = result.error.messageRes())
                }
                is RequestPasswordResetResult.Failed -> formState.update {
                    it.copy(isResending = false, generalErrorRes = result.error.messageRes())
                }
            }
        }
    }
}
