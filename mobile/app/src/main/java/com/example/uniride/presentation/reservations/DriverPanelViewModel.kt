package com.example.uniride.presentation.reservations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.reservation.DismissReservationRejectionUseCase
import com.example.uniride.domain.usecase.reservation.DriverPanel
import com.example.uniride.domain.usecase.reservation.ObserveDriverPanelUseCase
import com.example.uniride.domain.usecase.reservation.RefreshDriverPanelUseCase
import com.example.uniride.domain.usecase.reservation.ReservationChangeResult
import com.example.uniride.domain.usecase.reservation.RespondToRequestUseCase
import com.example.uniride.domain.usecase.trip.CancelTripUseCase
import com.example.uniride.domain.usecase.trip.FinishTripUseCase
import com.example.uniride.presentation.common.AppMessages
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.driverMessageRes
import com.example.uniride.presentation.common.messageRes
import com.example.uniride.presentation.common.toContentError
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * C4 Panel del conductor (RF04): the requests of a trip, answered from the phone. An answer is
 * saved right away (offline too) and sent by the sync; if the server does not take it, the
 * request shows why. It also holds what the panel opens over the list: the profile of a request
 * (C5), the confirmation to reject (C5a) and the one to finish the trip (C7).
 *
 * The trip is a parameter ([Factory]) and not a route argument, because the Inicio of the driver
 * shows the panel of its next trip without navigating to it.
 */
@HiltViewModel(assistedFactory = DriverPanelViewModel.Factory::class)
class DriverPanelViewModel @AssistedInject constructor(
    @Assisted tripIdValue: String,
    observeDriverPanel: ObserveDriverPanelUseCase,
    observeCampuses: ObserveCampusesUseCase,
    private val observeConnectivity: ObserveConnectivityUseCase,
    private val refreshDriverPanel: RefreshDriverPanelUseCase,
    private val respondToRequest: RespondToRequestUseCase,
    private val finishTrip: FinishTripUseCase,
    private val cancelTrip: CancelTripUseCase,
    private val dismissRejection: DismissReservationRejectionUseCase,
    private val appMessages: AppMessages,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(tripIdValue: String): DriverPanelViewModel
    }

    private val tripId = TripId(tripIdValue)

    private val refresh = MutableStateFlow(RefreshStatus())
    private val answering = MutableStateFlow<String?>(null)
    private val overlays = MutableStateFlow(Overlays())

    private val _effects = Channel<DriverPanelEffect>(Channel.BUFFERED)
    val effects: Flow<DriverPanelEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<DriverPanelUiState> = combine(
        observeDriverPanel(tripId),
        observeCampuses(),
        observeConnectivity(),
        refresh,
        answering,
        overlays,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val campuses = values[1] as List<Campus>
        val refreshStatus = values[3] as RefreshStatus
        val overlay = values[5] as Overlays
        DriverPanelUiState(
            content = contentFor(values[0] as DriverPanel?, refreshStatus),
            isOffline = !(values[2] as Boolean),
            answeringId = values[4] as String?,
            campusNames = campuses.associate { it.code to it.name },
            profileId = overlay.profileId,
            rejectingId = overlay.rejectingId,
            isConfirmingFinish = overlay.isConfirmingFinish,
            isFinishing = overlay.isFinishing,
            isConfirmingCancel = overlay.isConfirmingCancel,
            isCancelling = overlay.isCancelling,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DriverPanelUiState())

    init {
        refresh()
        refreshWhenConnectionReturns()
    }

    fun onAction(action: DriverPanelAction) {
        when (action) {
            DriverPanelAction.Refresh -> refresh()
            DriverPanelAction.OpenTrip -> send(DriverPanelEffect.NavigateToTrip(tripId.value))
            is DriverPanelAction.Accept -> {
                overlays.update { it.copy(profileId = null) }
                respond(action.reservationId, accept = true)
            }
            is DriverPanelAction.AskReject ->
                overlays.update { it.copy(profileId = null, rejectingId = action.reservationId) }
            DriverPanelAction.DismissReject -> overlays.update { it.copy(rejectingId = null) }
            DriverPanelAction.ConfirmReject -> confirmReject()
            is DriverPanelAction.OpenProfile -> overlays.update { it.copy(profileId = action.reservationId) }
            DriverPanelAction.CloseProfile -> overlays.update { it.copy(profileId = null) }
            DriverPanelAction.AskFinish -> overlays.update { it.copy(isConfirmingFinish = true) }
            DriverPanelAction.DismissFinish -> overlays.update { it.copy(isConfirmingFinish = false) }
            DriverPanelAction.ConfirmFinish -> finish()
            DriverPanelAction.AskCancel -> askCancel()
            DriverPanelAction.DismissCancel -> overlays.update { it.copy(isConfirmingCancel = false) }
            DriverPanelAction.ConfirmCancel -> cancel()
            is DriverPanelAction.Call -> contactPhone(action.reservationId)?.let { send(DriverPanelEffect.Dial(it)) }
            is DriverPanelAction.Message ->
                contactPhone(action.reservationId)?.let { send(DriverPanelEffect.OpenWhatsApp(it)) }
            is DriverPanelAction.DismissRejection -> viewModelScope.launch {
                dismissRejection(ReservationId(action.reservationId))
            }
        }
    }

    private fun confirmReject() {
        val reservationId = overlays.value.rejectingId ?: return
        overlays.update { it.copy(rejectingId = null) }
        respond(reservationId, accept = false)
    }

    /** RNF07: the phone of a passenger is only used when its reservation is accepted. */
    private fun contactPhone(reservationId: String): String? {
        val panel = (uiState.value.content as? ContentState.Success)?.data ?: return null
        val reservation = panel.requests.map { it.reservation }.firstOrNull { it.id.value == reservationId }
        return reservation?.takeIf { it.status == ReservationStatus.ACEPTADA }?.passenger?.phone
    }

    /** Online only: the server decides. Without connection the trip stays as it was. */
    private fun finish() {
        if (overlays.value.isFinishing) return
        overlays.update { it.copy(isConfirmingFinish = false, isFinishing = true) }
        viewModelScope.launch {
            try {
                when (val result = finishTrip(tripId)) {
                    is AppResult.Success -> {
                        // To the shell and not to this screen: in the Inicio the finished trip leaves the
                        // list and this ViewModel is replaced before an effect would be read
                        appMessages.post(R.string.driver_panel_finished)
                        send(DriverPanelEffect.TripFinished)
                    }
                    is AppResult.Failure -> send(DriverPanelEffect.ShowMessage(result.error.messageRes()))
                }
            } finally {
                overlays.update { it.copy(isFinishing = false) }
            }
        }
    }

    /** The menu only offers it while the trip can be cancelled; the dialog follows the same rule. */
    private fun askCancel() {
        val panel = (uiState.value.content as? ContentState.Success)?.data ?: return
        if (!panel.canBeCancelled || overlays.value.isCancelling) return
        overlays.update { it.copy(isConfirmingCancel = true) }
    }

    /** Online only, like finishing: the server decides and cancels the reservations with the trip. */
    private fun cancel() {
        if (overlays.value.isCancelling) return
        // The dialog may have been open while the trip left or changed
        val panel = (uiState.value.content as? ContentState.Success)?.data
        if (panel?.canBeCancelled != true) {
            overlays.update { it.copy(isConfirmingCancel = false) }
            send(DriverPanelEffect.ShowMessage(R.string.driver_panel_cancel_not_allowed))
            return
        }
        overlays.update { it.copy(isConfirmingCancel = false, isCancelling = true) }
        viewModelScope.launch {
            try {
                when (val result = cancelTrip(tripId)) {
                    is AppResult.Success -> {
                        // To the shell, like finishing: the cancelled trip leaves the Inicio and this
                        // ViewModel is replaced before an effect would be read
                        appMessages.post(R.string.driver_panel_cancelled)
                        send(DriverPanelEffect.TripCancelled)
                    }
                    is AppResult.Failure -> {
                        // 409 INVALID_STATUS_TRANSITION: the trip is already finished
                        val message = if (result.error == DataError.CONFLICT) {
                            R.string.driver_panel_cancel_not_allowed
                        } else {
                            result.error.messageRes()
                        }
                        send(DriverPanelEffect.ShowMessage(message))
                    }
                }
            } finally {
                overlays.update { it.copy(isCancelling = false) }
            }
        }
    }

    /** One answer at a time: a double tap does not answer twice. */
    private fun respond(reservationId: String, accept: Boolean) {
        if (answering.value != null) return
        answering.value = reservationId
        viewModelScope.launch {
            try {
                val message = when (val result = respondToRequest(tripId, ReservationId(reservationId), accept)) {
                    ReservationChangeResult.Done ->
                        if (accept) R.string.driver_panel_accepted else R.string.driver_panel_rejected
                    is ReservationChangeResult.NotAllowed -> result.reason.driverMessageRes()
                    is ReservationChangeResult.Failed -> result.error.messageRes()
                }
                send(DriverPanelEffect.ShowMessage(message))
            } finally {
                answering.update { null }
            }
        }
    }

    private fun send(effect: DriverPanelEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun refresh() {
        if (refresh.value.isRefreshing) return
        refresh.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            val error = (refreshDriverPanel(tripId) as? AppResult.Failure)?.error
            refresh.value = RefreshStatus(isRefreshing = false, hasRefreshed = true, lastError = error)
        }
    }

    /** 12.1: when the connection comes back, the panel brings the new requests by itself. */
    private fun refreshWhenConnectionReturns() {
        viewModelScope.launch {
            var wasOffline = false
            observeConnectivity().distinctUntilChanged().collect { isOnline ->
                if (isOnline && wasOffline) refresh()
                wasOffline = !isOnline
            }
        }
    }

    /**
     * The saved trip is always shown, with or without requests (the screen says when there are
     * none). Without it: loading until the first refresh answers, then its error.
     */
    private fun contentFor(panel: DriverPanel?, status: RefreshStatus): ContentState<DriverPanel> {
        val error = status.lastError
        return when {
            panel != null -> ContentState.Success(panel)
            !status.hasRefreshed || status.isRefreshing -> ContentState.Loading
            error == null || error == DataError.NOT_FOUND -> ContentState.Error(R.string.detail_not_found, canRetry = false)
            else -> error.toContentError()
        }
    }

    private data class Overlays(
        val profileId: String? = null,
        val rejectingId: String? = null,
        val isConfirmingFinish: Boolean = false,
        val isFinishing: Boolean = false,
        val isConfirmingCancel: Boolean = false,
        val isCancelling: Boolean = false,
    )

    private data class RefreshStatus(
        val isRefreshing: Boolean = false,
        val hasRefreshed: Boolean = false,
        val lastError: DataError? = null,
    )
}
