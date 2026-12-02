package com.example.uniride.presentation.mytrip

import androidx.annotation.StringRes
import com.example.uniride.domain.model.PassengerTripStage
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.presentation.common.ContentState
import java.time.LocalDate

/** State of B6 Mi viaje (RF04), read from the phone so it is the same with or without network. */
data class MyTripUiState(
    val content: ContentState<MyTripContent> = ContentState.Loading,
    val isOffline: Boolean = false,
    /** B8 "¿Cancelar tu reserva?" is open. */
    val isConfirmingCancel: Boolean = false,
    /** The cancel is being saved. */
    val isCancelling: Boolean = false,
)

/**
 * The trip with everything the screen needs already decided by the ViewModel, so the composable
 * only draws: it does not classify, filter or ask for the date.
 */
data class MyTripContent(
    /** The trip as the user may see it: the plate and the phone only with a confirmed seat (RNF07). */
    val detail: TripDetail,
    /** What B6 says about the trip: the same classification as the Inicio. */
    val stage: PassengerTripStage,
    /** The seat is confirmed: the card of the driver has the contact buttons. */
    val isAccepted: Boolean,
    /** Phone to call or write to; `null` unless the seat is confirmed and the phone is known. */
    val contactPhone: String?,
    /** "Sede Monserrat", or `null` while the campuses are not loaded. */
    val campusName: String?,
    /** Today in Buenos Aires, from the clock of the ViewModel, to say "Hoy" or the date. */
    val today: LocalDate,
) {
    val trip: Trip get() = detail.trip
}

sealed interface MyTripAction {
    data object Refresh : MyTripAction
    data object AskCancel : MyTripAction
    data object ConfirmCancel : MyTripAction
    data object DismissCancel : MyTripAction
    data object DismissRejection : MyTripAction
    data object CallDriver : MyTripAction
    data object MessageDriver : MyTripAction

    /** "Buscar otros viajes": the trip is over for the passenger. */
    data object FindOtherTrips : MyTripAction
}

sealed interface MyTripEffect {
    /** Back to Inicio, with the [messageRes] in the snackbar of the app when there is one (B8). */
    data class NavigateToHome(@param:StringRes val messageRes: Int? = null) : MyTripEffect
    data class ShowMessage(@param:StringRes val messageRes: Int) : MyTripEffect

    /** Opens the dialer with the number: the user still has to press "call". */
    data class Dial(val phone: String) : MyTripEffect
    data class OpenWhatsApp(val phone: String) : MyTripEffect
}
