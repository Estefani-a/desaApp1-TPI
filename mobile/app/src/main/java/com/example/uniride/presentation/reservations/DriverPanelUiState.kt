package com.example.uniride.presentation.reservations

import androidx.annotation.StringRes
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.usecase.reservation.DriverPanel
import com.example.uniride.domain.usecase.reservation.DriverRequest
import com.example.uniride.presentation.common.ContentState

/**
 * State of the panel of a trip (C4, C4a, C5, C5a, C6, C7; RF04). It is the body of the driver's
 * Inicio and also the screen that opens from Mis viajes.
 */
data class DriverPanelUiState(
    val content: ContentState<DriverPanel> = ContentState.Loading,
    val isOffline: Boolean = false,
    /** Request being answered: its buttons show a spinner and the others wait. */
    val answeringId: String? = null,
    val campusNames: Map<CampusCode, String> = emptyMap(),
    /** C5: request whose profile is open in the bottom sheet. */
    val profileId: String? = null,
    /** C5a: request the driver is about to reject. */
    val rejectingId: String? = null,
    /** C7: the driver is about to finish the trip. */
    val isConfirmingFinish: Boolean = false,
    val isFinishing: Boolean = false,
    /** C4 menu ⋮: the driver is about to cancel the trip. */
    val isConfirmingCancel: Boolean = false,
    val isCancelling: Boolean = false,
) {
    private val panel: DriverPanel? get() = (content as? ContentState.Success)?.data

    /** The request of the bottom sheet, as long as it is still on the trip. */
    val profileRequest: DriverRequest? get() = panel?.requests?.firstOrNull { it.reservation.id.value == profileId }

    /** The request of the dialog "¿Rechazar a ...?", as long as it is still on the trip. */
    val rejectingRequest: DriverRequest? get() = panel?.requests?.firstOrNull { it.reservation.id.value == rejectingId }
}

sealed interface DriverPanelAction {
    data object Refresh : DriverPanelAction
    data object OpenTrip : DriverPanelAction
    data class Accept(val reservationId: String) : DriverPanelAction

    /** "Rechazar": opens the confirmation (C5a); nothing is answered yet. */
    data class AskReject(val reservationId: String) : DriverPanelAction
    data object ConfirmReject : DriverPanelAction
    data object DismissReject : DriverPanelAction
    data class OpenProfile(val reservationId: String) : DriverPanelAction
    data object CloseProfile : DriverPanelAction
    data object AskFinish : DriverPanelAction
    data object ConfirmFinish : DriverPanelAction
    data object DismissFinish : DriverPanelAction
    data object AskCancel : DriverPanelAction
    data object ConfirmCancel : DriverPanelAction
    data object DismissCancel : DriverPanelAction
    data class Call(val reservationId: String) : DriverPanelAction
    data class Message(val reservationId: String) : DriverPanelAction
    data class DismissRejection(val reservationId: String) : DriverPanelAction
}

sealed interface DriverPanelEffect {
    data class NavigateToTrip(val tripId: String) : DriverPanelEffect
    data class ShowMessage(@param:StringRes val messageRes: Int) : DriverPanelEffect

    /** The trip is finished: the screen that opened the panel decides where to go. */
    data object TripFinished : DriverPanelEffect

    /** The trip is cancelled: same as [TripFinished], the trip leaves the panel. */
    data object TripCancelled : DriverPanelEffect
    data class Dial(val phone: String) : DriverPanelEffect
    data class OpenWhatsApp(val phone: String) : DriverPanelEffect
}
