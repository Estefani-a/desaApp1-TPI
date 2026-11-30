package com.example.uniride.presentation.profile

import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Rating
import com.example.uniride.domain.model.User
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.presentation.common.ContentState

/** What D1 shows of the user, read from Room (RF01). */
data class ProfileData(
    val fullName: String = "",
    val email: String = "",
    val career: String = "",
    val phone: String = "",
    val preferredMode: PreferredMode = PreferredMode.PASAJERO,
    val vehicle: Vehicle? = null,
    val rating: Rating? = null,
)

internal fun User.toProfileData(): ProfileData = ProfileData(
    fullName = profile.fullName,
    email = email,
    career = profile.career,
    phone = profile.phone,
    preferredMode = profile.preferredMode,
    vehicle = profile.vehicle,
    rating = rating,
)

data class ProfileUiState(
    val content: ContentState<ProfileData> = ContentState.Loading,
    val isLoggingOut: Boolean = false,
    /** D3: the confirmation dialog of the logout. */
    val showLogoutDialog: Boolean = false,
    val isOffline: Boolean = false,
)

sealed interface ProfileAction {
    data object RetryLoad : ProfileAction

    /** Any of the pencils or "Editar perfil": D2. */
    data object EditProfile : ProfileAction
    data object RequestLogout : ProfileAction
    data object DismissLogoutDialog : ProfileAction
    data object ConfirmLogout : ProfileAction
}

sealed interface ProfileEffect {
    data object NavigateToEdit : ProfileEffect
}
