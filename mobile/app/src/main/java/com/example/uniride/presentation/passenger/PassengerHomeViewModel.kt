package com.example.uniride.presentation.passenger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.reservation.CancelReservationUseCase
import com.example.uniride.domain.usecase.reservation.DismissReservationRejectionUseCase
import com.example.uniride.domain.usecase.reservation.MyTrip
import com.example.uniride.domain.usecase.reservation.ObserveMyActiveTripUseCase
import com.example.uniride.domain.usecase.reservation.ReservationChangeResult
import com.example.uniride.domain.usecase.trip.RefreshMyTripsUseCase
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.TripProgressStep
import com.example.uniride.presentation.common.messageRes
import com.example.uniride.presentation.common.toContentError
import com.example.uniride.presentation.reservations.passengerMessageRes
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
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Active trip on the start of the passenger (RF04): the card of the next trip, read from the
 * phone so it works offline (12.1), above the feed of B1. The server is only asked for news, on open and
 * when the connection comes back. It also cancels the pending request (B8) and hands the phone of
 * the driver to the screen once the seat is confirmed.
 */
@HiltViewModel
class PassengerHomeViewModel @Inject constructor(
    observeMyActiveTrip: ObserveMyActiveTripUseCase,
    observeCampuses: ObserveCampusesUseCase,
    private val observeConnectivity: ObserveConnectivityUseCase,
    private val refreshMyTrips: RefreshMyTripsUseCase,
    private val dismissRejection: DismissReservationRejectionUseCase,
    private val cancelReservation: CancelReservationUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val refresh = MutableStateFlow(RefreshStatus())
    private val form = MutableStateFlow(FormStatus())

    private val _effects = Channel<PassengerHomeEffect>(Channel.BUFFERED)
    val effects: Flow<PassengerHomeEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<PassengerHomeUiState> = combine(
        observeMyActiveTrip(),
        observeCampuses(),
        observeConnectivity(),
        refresh,
        form,
    ) { myTrip, campuses, isOnline, refreshStatus, formStatus ->
        val content = myTrip
            ?.let { mine ->
                PassengerHomeContent(mine, campuses.firstOrNull { it.code == mine.trip.campus }?.name, stepOf(mine))
            }
            ?.takeUnless { it.kind.isEnded && it.myTrip.reservation.id in formStatus.dismissed }
        PassengerHomeUiState(
            content = contentFor(content, refreshStatus),
            isOffline = !isOnline,
            isConfirmingCancel = formStatus.isConfirmingCancel,
            isCancelling = formStatus.isCancelling,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PassengerHomeUiState())

    init {
        refresh()
        refreshWhenConnectionReturns()
    }

    fun onAction(action: PassengerHomeAction) {
        when (action) {
            PassengerHomeAction.Refresh -> refresh()
            PassengerHomeAction.OpenMyTrip -> currentTrip()?.let {
                send(PassengerHomeEffect.NavigateToMyTrip(it.trip.id.value))
            }
            PassengerHomeAction.DismissRejection -> viewModelScope.launch {
                currentTrip()?.let { dismissRejection(it.reservation.id) }
            }
            PassengerHomeAction.AskCancel -> if (currentTrip()?.reservation?.canBeCancelled == true) {
                form.update { it.copy(isConfirmingCancel = true) }
            }
            PassengerHomeAction.DismissCancel -> form.update { it.copy(isConfirmingCancel = false) }
            PassengerHomeAction.ConfirmCancel -> cancel()
            PassengerHomeAction.DismissEnded -> currentTrip()?.let { mine ->
                form.update { it.copy(dismissed = it.dismissed + mine.reservation.id) }
            }
            PassengerHomeAction.CallDriver -> driverPhone()?.let { send(PassengerHomeEffect.Dial(it)) }
            PassengerHomeAction.MessageDriver -> driverPhone()?.let { send(PassengerHomeEffect.OpenWhatsApp(it)) }
        }
    }

    private fun currentTrip(): MyTrip? = (uiState.value.content as? ContentState.Success)?.data?.myTrip

    /** The phone of the driver is only known with an accepted reservation (RNF07). */
    private fun driverPhone(): String? = currentTrip()
        ?.takeIf { it.reservation.status == ReservationStatus.ACEPTADA }
        ?.trip?.driver?.phone

    /** Stage of the stepper: waiting, confirmed, or already on the way once the trip left. */
    private fun stepOf(myTrip: MyTrip): TripProgressStep = when {
        myTrip.reservation.status != ReservationStatus.ACEPTADA -> TripProgressStep.REQUESTED
        myTrip.trip.schedule.hasDepartedAt(LocalDateTime.now(clock)) -> TripProgressStep.IN_TRIP
        else -> TripProgressStep.CONFIRMED
    }

    /** B8 confirmed: one cancel at a time, so a double tap does not send two. */
    private fun cancel() {
        val mine = currentTrip()
        form.update { it.copy(isConfirmingCancel = false) }
        if (mine == null || form.value.isCancelling) return
        form.update { it.copy(isCancelling = true) }
        viewModelScope.launch {
            try {
                val message = when (val result = cancelReservation(mine.trip.id, mine.reservation.id)) {
                    ReservationChangeResult.Done -> R.string.passenger_home_cancel_done
                    is ReservationChangeResult.NotAllowed -> result.reason.passengerMessageRes()
                    is ReservationChangeResult.Failed -> result.error.messageRes()
                }
                send(PassengerHomeEffect.ShowMessage(message))
            } finally {
                form.update { it.copy(isCancelling = false) }
            }
        }
    }

    private fun send(effect: PassengerHomeEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun refresh() {
        if (refresh.value.isRefreshing) return
        refresh.value = refresh.value.copy(isRefreshing = true)
        viewModelScope.launch {
            val error = (refreshMyTrips() as? AppResult.Failure)?.error
            refresh.value = RefreshStatus(isRefreshing = false, lastError = error)
            // With a trip on screen the error does not replace it: it is a Snackbar. Without
            // connection the banner already says it, and an expired session belongs to RF01.
            if (error != null && error != DataError.NO_CONNECTION && error != DataError.UNAUTHORIZED &&
                uiState.value.content is ContentState.Success
            ) {
                send(PassengerHomeEffect.ShowMessage(error.messageRes()))
            }
        }
    }

    /** 12.1: when the phone gets connection again, the start brings the news by itself. */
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
     * A saved trip is always shown. Without it: empty, unless the refresh failed with an error
     * the user can retry. `UNAUTHORIZED` belongs to RF01, as in C1.
     */
    private fun contentFor(content: PassengerHomeContent?, status: RefreshStatus): ContentState<PassengerHomeContent> {
        val error = status.lastError
        return when {
            content != null -> ContentState.Success(content)
            error == null || error == DataError.UNAUTHORIZED -> ContentState.Empty
            status.isRefreshing -> ContentState.Loading
            else -> error.toContentError()
        }
    }

    private data class FormStatus(
        val isConfirmingCancel: Boolean = false,
        val isCancelling: Boolean = false,
        /** Rejected or cancelled trips the passenger already saw ("Buscar otros viajes"). Not kept after a restart. */
        val dismissed: Set<ReservationId> = emptySet(),
    )

    private data class RefreshStatus(
        val isRefreshing: Boolean = false,
        val lastError: DataError? = null,
    )
}
