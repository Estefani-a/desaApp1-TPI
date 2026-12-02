package com.example.uniride.domain.usecase

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Clock

private const val MINUTE_MILLIS = 60_000L

/**
 * Emits now and then at the start of every minute of this clock. What depends on the time of day
 * (a trip that leaves, a button that appears when it does) combines its data with this flow, so
 * it updates when the minute comes and not only when Room happens to emit. It uses the
 * `delay` of the collector, so tests drive it with virtual time and a clock that follows it.
 */
fun Clock.minuteTicks(): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(MINUTE_MILLIS - millis() % MINUTE_MILLIS)
    }
}
