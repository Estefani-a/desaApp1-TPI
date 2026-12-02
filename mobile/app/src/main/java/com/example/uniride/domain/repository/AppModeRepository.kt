package com.example.uniride.domain.repository

import com.example.uniride.domain.model.AppMode
import kotlinx.coroutines.flow.Flow

/** Mode (passenger or driver) the user chose last, kept between sessions. */
interface AppModeRepository {

    /** `null` until the user chooses a mode: the app then starts in the one the profile prefers. */
    fun observeAppMode(): Flow<AppMode?>

    suspend fun setAppMode(mode: AppMode)
}
