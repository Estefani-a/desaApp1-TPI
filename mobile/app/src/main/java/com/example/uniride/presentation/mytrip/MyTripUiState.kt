package com.example.uniride.presentation.mytrip

import androidx.annotation.StringRes
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.presentation.common.ContentState

/** State of B6 Mi viaje (RF04), read from the phone so it is the same with or without network. */
data class MyTripUiState(
    val content: ContentState<TripDetail> = ContentState.Loading,
    val isOffline: Boolean = false,
    /** B8 "¿Cancelar tu reserva?" is open. */
    val isConfirmingCancel: Boolean = false,
    /** The cancel is being saved. */
    val isCancelling: Boolean = false,
    /** Name of each campus, for "Sede Monserrat" in the route; empty until they are loaded. */
    val campusNames: Map<CampusCode, String> = emptyMap(),
)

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
