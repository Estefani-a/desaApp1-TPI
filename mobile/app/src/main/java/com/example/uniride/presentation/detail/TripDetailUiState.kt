package com.example.uniride.presentation.detail

import androidx.annotation.StringRes
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.UnknownToday
import java.time.LocalDate

/** State of B3 Detalle del viaje, also used by B6 Mi viaje (RF04). */
data class TripDetailUiState(
    val content: ContentState<TripDetail> = ContentState.Loading,
    val isOffline: Boolean = false,
    /** A request or a cancel is being saved: the button shows a spinner. */
    val isSubmitting: Boolean = false,
    /** "¿Cancelar la reserva?" is open. */
    val isConfirmingCancel: Boolean = false,
    /** B3a "¿Solicitar un asiento?" is open. */
    val isConfirmingRequest: Boolean = false,
    /** B3c "Este viaje ya no tiene lugares" is open: the server (or the phone) found no seats. */
    val isNoSeatsConflict: Boolean = false,
    /** Name of each campus, for "Sede Monserrat" in the route; empty until they are loaded. */
    val campusNames: Map<CampusCode, String> = emptyMap(),
    /** Today in Buenos Aires, from the clock of the ViewModel, to say "Hoy" or the date. */
    val today: LocalDate = UnknownToday,
)

sealed interface TripDetailAction {
    data object Refresh : TripDetailAction
    /** Tap on "Solicitar asiento": opens B3a. */
    data object RequestSeat : TripDetailAction
    data object ConfirmRequest : TripDetailAction
    data object DismissRequest : TripDetailAction
    /** "Ver otros viajes" of B3c: closes the notice and goes to the Home. */
    data object ViewOtherTrips : TripDetailAction
    data object AskCancel : TripDetailAction
    data object ConfirmCancel : TripDetailAction
    data object DismissCancel : TripDetailAction
    data object DismissRejection : TripDetailAction
    data object OpenDriverPanel : TripDetailAction
}

sealed interface TripDetailEffect {
    /** The request was saved and sent: the Home shows it (B4). */
    data object NavigateToHome : TripDetailEffect
    data class NavigateToDriverPanel(val tripId: String) : TripDetailEffect
    data class ShowMessage(@param:StringRes val messageRes: Int) : TripDetailEffect
}
