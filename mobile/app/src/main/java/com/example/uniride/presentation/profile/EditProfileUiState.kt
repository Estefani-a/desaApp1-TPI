package com.example.uniride.presentation.profile

import androidx.annotation.StringRes
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ProfileForm

/** The form of D2 and the email, which identifies the account and is shown but never edited. */
data class EditProfileData(
    val email: String = "",
    val form: ProfileForm = ProfileForm(),
) {
    /** As in A4: the vehicle block shows up when the mode includes driving. */
    val showsVehicle: Boolean
        get() = form.preferredMode != PreferredMode.PASAJERO

    /** Only [PreferredMode.CONDUCTOR] requires the vehicle (ProfileValidator); with AMBOS it is optional. */
    val isVehicleRequired: Boolean
        get() = form.preferredMode == PreferredMode.CONDUCTOR
}

data class EditProfileUiState(
    val content: ContentState<EditProfileData> = ContentState.Loading,
    @param:StringRes val errorMessageRes: Int? = null,
    val isSaving: Boolean = false,
    val isOffline: Boolean = false,
)

sealed interface EditProfileAction {
    data class FullNameChanged(val value: String) : EditProfileAction
    data class CareerChanged(val value: String) : EditProfileAction
    data class PhoneChanged(val value: String) : EditProfileAction
    data class PreferredModeChanged(val mode: PreferredMode) : EditProfileAction
    data class VehicleBrandChanged(val value: String) : EditProfileAction
    data class VehicleModelChanged(val value: String) : EditProfileAction
    data class VehicleColorChanged(val value: String) : EditProfileAction
    data class VehiclePlateChanged(val value: String) : EditProfileAction
    data object Save : EditProfileAction
    data object Back : EditProfileAction
}

sealed interface EditProfileEffect {
    /** Saved: back to where D2 was opened from, with the "Cambios guardados" snackbar. */
    data object Saved : EditProfileEffect
    data object NavigateBack : EditProfileEffect
}
