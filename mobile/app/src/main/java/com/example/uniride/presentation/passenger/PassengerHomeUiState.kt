package com.example.uniride.presentation.passenger

import androidx.annotation.StringRes
import com.example.uniride.domain.model.PassengerTripStage
import com.example.uniride.domain.usecase.reservation.MyTrip
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.TripProgressStep
import com.example.uniride.presentation.common.step
import java.time.LocalDate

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
    /** Today in Buenos Aires, from the clock of the ViewModel, to say "Hoy" or the date. */
    val today: LocalDate,
) {
    /** Same classification as Mi viaje (B6): see [PassengerTripStage]. */
    val stage: PassengerTripStage get() = myTrip.stage

    /** Stage of the stepper of the card; `null` for the cards of a trip that is over. */
    val step: TripProgressStep? get() = stage.step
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
