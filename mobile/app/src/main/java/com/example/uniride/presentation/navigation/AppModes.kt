package com.example.uniride.presentation.navigation

import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile

/**
 * Modes the user can switch between with the selector. Driving needs a vehicle, so a
 * `CONDUCTOR` or `AMBOS` profile without one can only be a passenger. With a vehicle both can use
 * both modes: `CONDUCTOR` is only the mode they prefer, and a passenger needs nothing more.
 *
 * Without a profile (until RF01 loads it after login) every mode is available, so the
 * placeholders can be walked.
 */
fun availableModes(profile: Profile?): Set<AppMode> {
    if (profile == null) return AppMode.entries.toSet()
    val canDrive = profile.vehicle != null
    return when (profile.preferredMode) {
        PreferredMode.PASAJERO -> setOf(AppMode.PASAJERO)
        // A driver can always travel as a passenger, which asks nothing from them
        PreferredMode.CONDUCTOR, PreferredMode.AMBOS ->
            if (canDrive) AppMode.entries.toSet() else setOf(AppMode.PASAJERO)
    }
}

/** Mode a user who never chose one starts in: the one the profile prefers (a driver starts driving). */
fun startMode(profile: Profile?): AppMode =
    if (profile?.preferredMode == PreferredMode.CONDUCTOR) AppMode.CONDUCTOR else AppMode.PASAJERO

/** [selected] if it is allowed, otherwise the first allowed mode. */
fun effectiveMode(selected: AppMode, available: Set<AppMode>): AppMode =
    if (selected in available) selected else AppMode.entries.first { it in available }
