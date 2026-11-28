package com.example.uniride.presentation.passenger

import androidx.annotation.StringRes
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.usecase.reservation.MyTrip
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.TripProgressStep

/**
 * State of the active trip on the start of the passenger (RF04, B4/B5/B7): the next trip, or
 * `Empty` if there is none. The feed below it has its own state.
 */
data class PassengerHomeUiState(
    val content: ContentState<PassengerHomeContent> = ContentState.Loading,
    val isOffline: Boolean = false,
    /** B8 "¿Cancelar tu solicitud?" is open. */
    val isConfirmingCancel: Boolean = false,
    val isCancelling: Boolean = false,
)

data class PassengerHomeContent(
    val myTrip: MyTrip,
    /** Name of the campus of the trip, or `null` while the campuses are not loaded. */
    val campusName: String?,
    /** Stage of the stepper of the card. */
    val step: TripProgressStep = TripProgressStep.REQUESTED,
) {
    val kind: ActiveTripKind get() = ActiveTripKind.of(myTrip)
}

/** Which card of the Figma the active trip gets. */
enum class ActiveTripKind {
    /** B4: the request waits for the driver. */
    PENDING,

    /** B5: the seat is confirmed. */
    CONFIRMED,

    /** B7: the driver did not accept the request. */
    REJECTED,

    /** Like B7: the driver cancelled the trip. */
    CANCELLED,
    ;

    /** B7 and the cancelled one: the trip is over for the passenger and the card offers other trips. */
    val isEnded: Boolean get() = this == REJECTED || this == CANCELLED

    companion object {
        fun of(myTrip: MyTrip): ActiveTripKind = when {
            myTrip.isCancelledByDriver -> CANCELLED
            myTrip.isRejectedByDriver -> REJECTED
            myTrip.reservation.status == ReservationStatus.ACEPTADA -> CONFIRMED
            else -> PENDING
        }
    }
}

sealed interface PassengerHomeAction {
    data object Refresh : PassengerHomeAction
    data object OpenMyTrip : PassengerHomeAction
    data object DismissRejection : PassengerHomeAction

    /** "Cancelar" of the card: opens B8. */
    data object AskCancel : PassengerHomeAction
    data object DismissCancel : PassengerHomeAction
    data object ConfirmCancel : PassengerHomeAction

    /** "Buscar otros viajes": hides the card of a rejected or cancelled trip. */
    data object DismissEnded : PassengerHomeAction
    data object CallDriver : PassengerHomeAction
    data object MessageDriver : PassengerHomeAction
}

sealed interface PassengerHomeEffect {
    data class NavigateToMyTrip(val tripId: String) : PassengerHomeEffect
    data class ShowMessage(@param:StringRes val messageRes: Int) : PassengerHomeEffect

    /** Opens the dialer with [phone]. Only sent once the reservation is accepted (RNF07). */
    data class Dial(val phone: String) : PassengerHomeEffect

    /** Opens a WhatsApp chat with [phone]. */
    data class OpenWhatsApp(val phone: String) : PassengerHomeEffect
}
