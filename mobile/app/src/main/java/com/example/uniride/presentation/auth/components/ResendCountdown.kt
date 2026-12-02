package com.example.uniride.presentation.auth.components

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Wait before the "Reenviar enlace" of A5 and A8 is enabled again (the mockup shows 0:59 and the
 * note says "habilitado a los 60 s"). It lives in the ViewModel's [scope] and counts with
 * [tick], so the tests move the virtual time instead of sleeping.
 */
class ResendCountdown(
    private val scope: CoroutineScope,
    private val totalSeconds: Int = DEFAULT_SECONDS,
    private val tick: suspend () -> Unit = { delay(ONE_SECOND_MS) },
) {
    private val _secondsLeft = MutableStateFlow(0)

    /** Seconds until the resend is enabled; 0 when it already is. */
    val secondsLeft: StateFlow<Int> = _secondsLeft.asStateFlow()

    private var job: Job? = null

    /** Starts (or restarts) the wait from [totalSeconds]. */
    fun start() {
        job?.cancel()
        _secondsLeft.value = totalSeconds
        job = scope.launch {
            while (_secondsLeft.value > 0) {
                tick()
                _secondsLeft.update { (it - 1).coerceAtLeast(0) }
            }
        }
    }

    companion object {
        const val DEFAULT_SECONDS = 60
        private const val ONE_SECOND_MS = 1_000L
    }
}

/** "0:59" for the label of the resend button. */
fun formatCountdown(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)
