package com.example.uniride.domain.usecase.profile

import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Profile
import com.example.uniride.domain.model.User
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.repository.ProfileRepository
import com.example.uniride.domain.validation.ProfileValidationError
import com.example.uniride.domain.validation.ProfileValidationResult
import com.example.uniride.domain.validation.ProfileValidator
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Result of updating the logged-in student's profile (RF01). */
sealed interface UpdateProfileResult {
    data class Updated(val user: User) : UpdateProfileResult
    data class Invalid(val errors: Set<ProfileValidationError>) : UpdateProfileResult
    data class Failed(val error: DataError) : UpdateProfileResult
}

/**
 * Updates the student's editable profile after enforcing domain validation rules (RF01).
 *
 * A passenger does not see the vehicle block of the form, so an error in it could not be shown:
 * if the vehicle that came with a [PreferredMode.PASAJERO] profile is not valid, the one the
 * student already had saved is kept (or none) and the rest of the profile is saved. With any other
 * mode the vehicle is validated as typed and its errors are reported.
 */
class UpdateProfileUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(profile: Profile): UpdateProfileResult {
        val savedVehicle = profileRepository.observeCurrentUser().first()?.profile?.vehicle
        val toSave = profile.keepingSavedVehicleIfPassenger(savedVehicle)
        val validation = ProfileValidator.validate(toSave)
        if (validation is ProfileValidationResult.Invalid) {
            return UpdateProfileResult.Invalid(validation.errors)
        }
        return when (val result = profileRepository.update(ProfileValidator.normalize(toSave))) {
            is AppResult.Success -> UpdateProfileResult.Updated(result.data)
            is AppResult.Failure -> UpdateProfileResult.Failed(result.error)
        }
    }

    private fun Profile.keepingSavedVehicleIfPassenger(saved: Vehicle?): Profile {
        if (preferredMode != PreferredMode.PASAJERO || vehicle == null) return this
        val errors = (ProfileValidator.validate(this) as? ProfileValidationResult.Invalid)?.errors.orEmpty()
        return if (errors.any { it in VEHICLE_ERRORS }) copy(vehicle = saved) else this
    }

    private companion object {
        val VEHICLE_ERRORS = setOf(
            ProfileValidationError.VEHICLE_BRAND_BLANK,
            ProfileValidationError.VEHICLE_MODEL_BLANK,
            ProfileValidationError.VEHICLE_COLOR_BLANK,
            ProfileValidationError.VEHICLE_PLATE_BLANK,
            ProfileValidationError.VEHICLE_PLATE_INVALID,
        )
    }
}
