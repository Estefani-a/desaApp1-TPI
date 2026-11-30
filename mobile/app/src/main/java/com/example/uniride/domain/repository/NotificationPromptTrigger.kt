package com.example.uniride.domain.repository

import kotlinx.coroutines.flow.Flow

/** Why the app wants to ask for `POST_NOTIFICATIONS` in context (RNF08, CONVENCIONES §7.7). */
enum class NotificationPromptReason {
    SEAT_REQUESTED,
    TRIP_PUBLISHED,
}

/**
 * In-memory event trigger connecting contextual actions (requesting a seat or publishing a trip)
 * to the single notification permission prompt hosted in the shell.
 */
interface NotificationPromptTrigger {

    fun observePending(): Flow<NotificationPromptReason?>

    fun request(reason: NotificationPromptReason)

    fun consume()
}
