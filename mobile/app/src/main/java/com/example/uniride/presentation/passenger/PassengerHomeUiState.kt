package com.example.uniride.presentation.passenger

import androidx.annotation.StringRes
import com.example.uniride.domain.usecase.reservation.MyTrip
import com.example.uniride.presentation.common.ContentState

/**
 * State of the active trip on the start of the passenger (RF04, B4/B5/B7): the next trip, or
 * `Empty` if there is none. The feed below it has its own state.
 */
data class PassengerHomeUiState(
    val content: ContentState<PassengerHomeContent> = ContentState.Loading,
    val isOffline: Boolean = false,
)

data class PassengerHomeContent(
    val myTrip: MyTrip,
    /** Name of the campus of the trip, or `null` while the campuses are not loaded. */
    val campusName: String?,
)

sealed interface PassengerHomeAction {
    data object Refresh : PassengerHomeAction
    data object OpenMyTrip : PassengerHomeAction
    data object DismissRejection : PassengerHomeAction
}

sealed interface PassengerHomeEffect {
    data class NavigateToMyTrip(val tripId: String) : PassengerHomeEffect
    data class ShowMessage(@param:StringRes val messageRes: Int) : PassengerHomeEffect
}
