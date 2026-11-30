package com.example.uniride.presentation.common

import androidx.annotation.StringRes
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Messages for the snackbar of the shell that must not depend on a screen still being there to
 * read them: a ViewModel posts one and the shell shows it. The case is "Viaje finalizado" when the
 * driver finishes the trip from the Inicio: the trip leaves the list, the panel of that trip is
 * replaced by another one, and an effect of the replaced ViewModel would have nobody to collect it.
 */
@Singleton
class AppMessages @Inject constructor() {

    private val channel = Channel<Int>(Channel.BUFFERED)

    /** The messages posted and not shown yet, in order. The shell is the only collector. */
    val messages: Flow<Int> = channel.receiveAsFlow()

    fun post(@StringRes messageRes: Int) {
        channel.trySend(messageRes)
    }
}
