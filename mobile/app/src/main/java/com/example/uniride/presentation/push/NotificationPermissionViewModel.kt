package com.example.uniride.presentation.push

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.R
import com.example.uniride.domain.usecase.push.ConsumeNotificationPromptUseCase
import com.example.uniride.domain.usecase.push.MarkNotificationPermissionPromptedUseCase
import com.example.uniride.domain.usecase.push.ObserveNotificationPermissionPromptedUseCase
import com.example.uniride.domain.usecase.push.ObservePendingNotificationPromptUseCase
import com.example.uniride.presentation.common.AppMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Coordinates the one-time contextual `POST_NOTIFICATIONS` prompt in the app shell (RNF08).
 *
 * Only surfaces a [NotificationPermissionUiState.pendingReason] when the device has not been
 * prompted yet, and posts refusal feedback to [AppMessages] so it renders on the shell snackbar
 * regardless of which screen is visible (CONVENCIONES §7.7).
 */
@HiltViewModel
class NotificationPermissionViewModel @Inject constructor(
    observePrompted: ObserveNotificationPermissionPromptedUseCase,
    observePendingPrompt: ObservePendingNotificationPromptUseCase,
    private val markPrompted: MarkNotificationPermissionPromptedUseCase,
    private val consumePrompt: ConsumeNotificationPromptUseCase,
    private val appMessages: AppMessages,
) : ViewModel() {

    val uiState: StateFlow<NotificationPermissionUiState> = combine(
        observePrompted(),
        observePendingPrompt(),
    ) { hasPrompted, pendingReason ->
        NotificationPermissionUiState(
            pendingReason = if (!hasPrompted) pendingReason else null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationPermissionUiState())

    private val _effects = Channel<NotificationPermissionEffect>(Channel.BUFFERED)
    val effects: Flow<NotificationPermissionEffect> = _effects.receiveAsFlow()

    fun onAction(action: NotificationPermissionAction) {
        when (action) {
            NotificationPermissionAction.Confirm -> {
                consumePrompt()
                viewModelScope.launch {
                    markPrompted()
                    _effects.send(NotificationPermissionEffect.LaunchSystemRequest)
                }
            }
            NotificationPermissionAction.Dismiss -> {
                consumePrompt()
                viewModelScope.launch {
                    markPrompted()
                    appMessages.post(R.string.push_permission_declined)
                }
            }
            NotificationPermissionAction.AlreadyGrantedOrNotRequired -> consumePrompt()
            is NotificationPermissionAction.SystemResult -> if (!action.granted) {
                appMessages.post(R.string.push_permission_declined)
            }
        }
    }
}
