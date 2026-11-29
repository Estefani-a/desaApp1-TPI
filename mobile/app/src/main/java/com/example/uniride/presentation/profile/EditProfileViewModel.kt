package com.example.uniride.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.profile.UpdateProfileResult
import com.example.uniride.domain.usecase.profile.UpdateProfileUseCase
import com.example.uniride.domain.validation.ProfileValidationError
import com.example.uniride.domain.validation.ProfileValidationResult
import com.example.uniride.domain.validation.ProfileValidator
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ProfileForm
import com.example.uniride.presentation.common.messageRes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * D2 Editar perfil y vehículo ViewModel (RF01). The form starts from the user cached in Room and
 * keeps the edits: Room emitting again (a refresh) does not overwrite what the user typed.
 *
 * Saving is `PUT /users/me`, which needs the server: without connection the use case fails and
 * the screen says so, keeping the form. The shell derives the available modes from the saved
 * profile, so a new mode or vehicle shows up in the selector as soon as Room has it.
 */
@HiltViewModel
class EditProfileViewModel @Inject constructor(
    observeCurrentUserUseCase: ObserveCurrentUserUseCase,
    private val updateProfileUseCase: UpdateProfileUseCase,
    observeConnectivity: ObserveConnectivityUseCase,
) : ViewModel() {

    private val _effects = Channel<EditProfileEffect>(Channel.BUFFERED)
    val effects: Flow<EditProfileEffect> = _effects.receiveAsFlow()

    /** Vehicle the profile had when D2 opened: what a passenger keeps if the one typed is incomplete. */
    private var originalVehicle: Vehicle? = null

    private val formState = MutableStateFlow(EditProfileUiState())

    val uiState: StateFlow<EditProfileUiState> = combine(
        formState,
        observeConnectivity(),
    ) { state, isOnline ->
        state.copy(isOffline = !isOnline)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EditProfileUiState(),
    )

    init {
        viewModelScope.launch {
            observeCurrentUserUseCase().collect { user ->
                if (user == null) return@collect
                formState.update { state ->
                    // Only the first emission fills the form: later ones must not undo the edits
                    if (state.content is ContentState.Success) {
                        state
                    } else {
                        originalVehicle = user.profile.vehicle
                        state.copy(
                            content = ContentState.Success(
                                EditProfileData(email = user.email, form = ProfileForm.fromProfile(user.profile)),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun onAction(action: EditProfileAction) {
        when (action) {
            is EditProfileAction.FullNameChanged ->
                editForm { copy(fullName = action.value, fullNameErrorRes = null) }
            is EditProfileAction.CareerChanged ->
                editForm { copy(career = action.value, careerErrorRes = null) }
            is EditProfileAction.PhoneChanged ->
                editForm { copy(phone = action.value, phoneErrorRes = null) }
            is EditProfileAction.PreferredModeChanged -> editForm { withPreferredMode(action.mode) }
            is EditProfileAction.VehicleBrandChanged ->
                editForm { copy(vehicleBrand = action.value, vehicleBrandErrorRes = null) }
            is EditProfileAction.VehicleModelChanged ->
                editForm { copy(vehicleModel = action.value, vehicleModelErrorRes = null) }
            is EditProfileAction.VehicleColorChanged ->
                editForm { copy(vehicleColor = action.value, vehicleColorErrorRes = null) }
            is EditProfileAction.VehiclePlateChanged ->
                editForm { copy(vehiclePlate = action.value, vehiclePlateErrorRes = null) }
            EditProfileAction.Save -> save()
            EditProfileAction.Back -> _effects.trySend(EditProfileEffect.NavigateBack)
        }
    }

    /** Applies [change] to the form and recomputes whether a vehicle is sent (see [withEditVehicle]). */
    private fun editForm(change: ProfileForm.() -> ProfileForm) {
        formState.update { state ->
            val data = (state.content as? ContentState.Success)?.data ?: return@update state
            state.copy(
                content = ContentState.Success(data.copy(form = data.form.change().withEditVehicle())),
                errorMessageRes = null,
            )
        }
    }

    private fun save() {
        val current = formState.value
        if (current.isSaving) return
        val data = (current.content as? ContentState.Success)?.data ?: return

        formState.update {
            it.copy(
                content = ContentState.Success(data.copy(form = data.form.clearErrors())),
                isSaving = true,
                errorMessageRes = null,
            )
        }
        viewModelScope.launch {
            when (val result = updateProfileUseCase(data.form.toProfile().withPassengerVehicle(originalVehicle))) {
                is UpdateProfileResult.Updated -> {
                    formState.update { it.copy(isSaving = false) }
                    _effects.send(EditProfileEffect.Saved)
                }
                is UpdateProfileResult.Invalid -> formState.update { state ->
                    val latest = (state.content as? ContentState.Success)?.data
                    state.copy(
                        content = latest?.let {
                            ContentState.Success(it.copy(form = it.form.withErrors(result.errors)))
                        } ?: state.content,
                        isSaving = false,
                    )
                }
                is UpdateProfileResult.Failed -> formState.update {
                    it.copy(isSaving = false, errorMessageRes = result.error.messageRes())
                }
            }
        }
    }
}

/**
 * Whether the profile has a vehicle while editing: [PreferredMode.CONDUCTOR] always (so the
 * validator asks for every field) and any other mode only if the user has something typed in it.
 * Unlike A4, a passenger keeps the vehicle they already had instead of losing it on save.
 */
internal fun ProfileForm.withEditVehicle(): ProfileForm {
    val hasVehicle = preferredMode == PreferredMode.CONDUCTOR || hasAnyVehicleField()
    return if (hasVehicle == this.hasVehicle) this else withHasVehicle(hasVehicle)
}

/**
 * A passenger does not see the vehicle block, so errors in it could not be shown: if the vehicle
 * typed is not valid, the one the profile already had is kept (or none). With any other mode the
 * vehicle is left as typed and the validator reports its fields on screen.
 */
internal fun Profile.withPassengerVehicle(original: Vehicle?): Profile {
    if (preferredMode != PreferredMode.PASAJERO || vehicle == null) return this
    val errors = (ProfileValidator.validate(this) as? ProfileValidationResult.Invalid)?.errors.orEmpty()
    val vehicleErrors = setOf(
        ProfileValidationError.VEHICLE_BRAND_BLANK,
        ProfileValidationError.VEHICLE_MODEL_BLANK,
        ProfileValidationError.VEHICLE_COLOR_BLANK,
        ProfileValidationError.VEHICLE_PLATE_BLANK,
        ProfileValidationError.VEHICLE_PLATE_INVALID,
    )
    return if (errors.any { it in vehicleErrors }) copy(vehicle = original) else this
}
