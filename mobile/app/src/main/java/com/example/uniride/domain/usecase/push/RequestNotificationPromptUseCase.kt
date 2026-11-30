package com.example.uniride.domain.usecase.push

import com.example.uniride.domain.repository.NotificationPromptReason
import com.example.uniride.domain.repository.NotificationPromptTrigger
import javax.inject.Inject

/** Signals the shell to ask for notification permission in context (RNF08, CONVENCIONES §7.7). */
class RequestNotificationPromptUseCase @Inject constructor(
    private val trigger: NotificationPromptTrigger,
) {
    operator fun invoke(reason: NotificationPromptReason) = trigger.request(reason)
}
