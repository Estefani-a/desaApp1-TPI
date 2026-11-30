package com.example.uniride.presentation.push

import com.example.uniride.domain.repository.NotificationPromptReason

/** UI state of the shell-hosted contextual `POST_NOTIFICATIONS` prompt (RNF08). */
data class NotificationPermissionUiState(
    /** Non-null only when a contextual action fired and the device has not been prompted yet. */
    val pendingReason: NotificationPromptReason? = null,
)

sealed interface NotificationPermissionAction {
    data object Confirm : NotificationPermissionAction
    data object Dismiss : NotificationPermissionAction
    data object AlreadyGrantedOrNotRequired : NotificationPermissionAction
    data class SystemResult(val granted: Boolean) : NotificationPermissionAction
}

sealed interface NotificationPermissionEffect {
    data object LaunchSystemRequest : NotificationPermissionEffect
}
