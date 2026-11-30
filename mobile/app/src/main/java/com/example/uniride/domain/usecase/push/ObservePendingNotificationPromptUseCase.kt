package com.example.uniride.domain.usecase.push

import com.example.uniride.domain.repository.NotificationPromptReason
import com.example.uniride.domain.repository.NotificationPromptTrigger
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Observes the pending contextual notification prompt event hosted by the shell (RNF08). */
class ObservePendingNotificationPromptUseCase @Inject constructor(
    private val trigger: NotificationPromptTrigger,
) {
    operator fun invoke(): Flow<NotificationPromptReason?> = trigger.observePending()
}
