package com.example.uniride.domain.usecase.mode

import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.model.availableModes
import com.example.uniride.domain.model.effectiveMode
import com.example.uniride.domain.model.startMode
import com.example.uniride.domain.repository.AppModeRepository
import com.example.uniride.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

/** The mode the app is in and the modes the user may switch to. */
data class CurrentAppMode(
    val mode: AppMode,
    val availableModes: Set<AppMode>,
)

/**
 * The one place that decides the mode of the app (RF01, RF04): the mode the user chose with the
 * selector, otherwise the one their profile prefers, and always limited by what the profile allows
 * (driving needs a vehicle). The shell and Mis viajes both observe this, so they cannot disagree.
 *
 * Emits `null` while the mode cannot be known: nothing was chosen and the profile is not on the
 * phone yet. Starting as a passenger then would show a driver the passenger screens for a moment.
 */
class ObserveCurrentAppModeUseCase @Inject constructor(
    private val appModeRepository: AppModeRepository,
    private val profileRepository: ProfileRepository,
) {
    operator fun invoke(): Flow<CurrentAppMode?> =
        combine(appModeRepository.observeAppMode(), profileRepository.observeCurrentUser()) { chosen, user ->
            val profile = user?.profile
            if (chosen == null && profile == null) return@combine null
            val available = availableModes(profile)
            CurrentAppMode(
                mode = effectiveMode(chosen ?: startMode(profile), available),
                availableModes = available,
            )
        }.distinctUntilChanged()
}
