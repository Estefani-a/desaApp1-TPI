package com.example.uniride.data.push

import com.example.uniride.domain.repository.NotificationPromptReason
import com.example.uniride.domain.repository.NotificationPromptTrigger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Process-scoped [NotificationPromptTrigger] backed by a [MutableStateFlow]. */
@Singleton
class InMemoryNotificationPromptTrigger @Inject constructor() : NotificationPromptTrigger {

    private val pending = MutableStateFlow<NotificationPromptReason?>(null)

    override fun observePending(): Flow<NotificationPromptReason?> = pending.asStateFlow()

    override fun request(reason: NotificationPromptReason) {
        pending.value = reason
    }

    override fun consume() {
        pending.value = null
    }
}
