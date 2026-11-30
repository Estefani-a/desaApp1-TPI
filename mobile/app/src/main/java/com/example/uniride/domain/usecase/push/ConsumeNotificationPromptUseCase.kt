package com.example.uniride.domain.usecase.push

import com.example.uniride.domain.repository.NotificationPromptTrigger
import javax.inject.Inject

/** Clears the pending contextual notification prompt event once handled by the shell. */
class ConsumeNotificationPromptUseCase @Inject constructor(
    private val trigger: NotificationPromptTrigger,
) {
    operator fun invoke() = trigger.consume()
}
