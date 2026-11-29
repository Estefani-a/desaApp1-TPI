package com.example.uniride.presentation.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.R
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.usecase.auth.LoginResult
import com.example.uniride.domain.usecase.auth.LoginUseCase
import com.example.uniride.domain.usecase.auth.ResendActivationResult
import com.example.uniride.domain.usecase.auth.ResendActivationUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.validation.EmailValidationResult
import com.example.uniride.domain.validation.EmailValidator
import com.example.uniride.presentation.auth.components.messageRes
import com.example.uniride.presentation.common.messageRes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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

/** A2 Login ViewModel (RF01). */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val resendActivationUseCase: ResendActivationUseCase,
    observeConnectivity: ObserveConnectivityUseCase,
) : ViewModel() {

    private val formState = MutableStateFlow(LoginUiState())

    private val _effects = Channel<LoginEffect>(Channel.BUFFERED)
    val effects: Flow<LoginEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<LoginUiState> = combine(
        formState,
        observeConnectivity(),
    ) { state, isOnline ->
        state.copy(isOffline = !isOnline)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LoginUiState(),
    )

    fun onAction(action: LoginAction) {
        when (action) {
            is LoginAction.EmailChanged -> formState.update {
                it.copy(
                    email = action.value,
                    emailErrorRes = null,
                    isEmailVerified = false,
                    notice = null,
                )
            }
            is LoginAction.PasswordChanged -> formState.update {
                it.copy(
                    password = action.value,
                    passwordErrorRes = null,
                    notice = null,
                )
            }
            LoginAction.EmailFocusLost -> checkEmail()
            LoginAction.PasswordFocusLost -> formState.update {
                if (it.password.isEmpty()) it.copy(passwordErrorRes = R.string.auth_error_password_blank) else it
            }
            LoginAction.Submit -> submit()
            LoginAction.ResendActivation -> resendActivation()
        }
    }

    /** A2d: the mail is sent from here; only when it went out does the user move on to A5. */
    private fun resendActivation() {
        val current = formState.value
        if (current.isResendingActivation || current.isSubmitting) return

        formState.update { it.copy(isResendingActivation = true) }
        viewModelScope.launch {
            when (val result = resendActivationUseCase(current.email)) {
                ResendActivationResult.Sent -> {
                    formState.update { it.copy(isResendingActivation = false) }
                    _effects.send(LoginEffect.NavigateToCheckEmail(EmailValidator.normalize(current.email)))
                }
                is ResendActivationResult.InvalidEmail -> formState.update {
                    it.copy(isResendingActivation = false, emailErrorRes = result.error.messageRes(), notice = null)
                }
                is ResendActivationResult.Failed -> formState.update {
                    it.copy(isResendingActivation = false, notice = LoginNotice.NotActivated(result.error.messageRes()))
                }
            }
        }
    }

    /** A2: on leaving the field, a non blank email is checked and shows its error or the green check. */
    private fun checkEmail() {
        val email = formState.value.email
        if (email.isBlank()) return
        val error = (EmailValidator.validate(email) as? EmailValidationResult.Invalid)?.error
        formState.update {
            it.copy(emailErrorRes = error?.messageRes(), isEmailVerified = error == null)
        }
    }

    private fun submit() {
        val current = formState.value
        if (current.isSubmitting) return

        formState.update {
            it.copy(
                isSubmitting = true,
                emailErrorRes = null,
                passwordErrorRes = null,
                notice = null,
            )
        }
        viewModelScope.launch {
            when (val result = loginUseCase(current.email, current.password)) {
                is LoginResult.LoggedIn -> {
                    formState.update { it.copy(isSubmitting = false) }
                    _effects.send(LoginEffect.NavigateToMain)
                }
                is LoginResult.Invalid -> formState.update {
                    it.copy(
                        isSubmitting = false,
                        emailErrorRes = result.emailError?.messageRes(),
                        isEmailVerified = result.emailError == null,
                        passwordErrorRes = if (result.passwordBlank) R.string.auth_error_password_blank else null,
                    )
                }
                // A2c: the email stays, the password is cleared
                LoginResult.InvalidCredentials -> formState.update {
                    it.copy(
                        isSubmitting = false,
                        password = "",
                        isEmailVerified = true,
                        notice = LoginNotice.InvalidCredentials,
                    )
                }
                LoginResult.NotActivated -> formState.update {
                    it.copy(
                        isSubmitting = false,
                        isEmailVerified = true,
                        notice = LoginNotice.NotActivated(),
                    )
                }
                is LoginResult.Failed -> formState.update {
                    it.copy(
                        isSubmitting = false,
                        notice = if (result.error == DataError.NO_CONNECTION) {
                            LoginNotice.NoConnection
                        } else {
                            LoginNotice.Failed(result.error.messageRes())
                        },
                    )
                }
            }
        }
    }
}
