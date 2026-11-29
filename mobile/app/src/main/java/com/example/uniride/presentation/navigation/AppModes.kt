package com.example.uniride.presentation.navigation

import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile

/**
 * Modes the user can switch between with the selector. Driving needs a vehicle, so a profile
 * without one can only be a passenger. With a vehicle it has both modes whatever its
 * [PreferredMode] is: that one only says which mode the start opens in (D1: "Solo define cómo
 * abre el inicio"), and a passenger needs nothing more.
 *
 * Without a profile (until RF01 loads it after login) every mode is available, so the
 * placeholders can be walked.
 */
fun availableModes(profile: Profile?): Set<AppMode> {
    if (profile == null) return AppMode.entries.toSet()
    return if (profile.vehicle != null) AppMode.entries.toSet() else setOf(AppMode.PASAJERO)
}

/** Mode a user who never chose one starts in: the one the profile prefers (a driver starts driving). */
fun startMode(profile: Profile?): AppMode =
    if (profile?.preferredMode == PreferredMode.CONDUCTOR) AppMode.CONDUCTOR else AppMode.PASAJERO

/** [selected] if it is allowed, otherwise the first allowed mode. */
fun effectiveMode(selected: AppMode, available: Set<AppMode>): AppMode =
    if (selected in available) selected else AppMode.entries.first { it in available }
