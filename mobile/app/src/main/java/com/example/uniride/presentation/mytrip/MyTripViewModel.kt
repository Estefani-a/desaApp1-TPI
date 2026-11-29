package com.example.uniride.presentation.mytrip

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.reservation.CancelReservationUseCase
import com.example.uniride.domain.usecase.reservation.DismissReservationRejectionUseCase
import com.example.uniride.domain.usecase.reservation.ObserveTripDetailUseCase
import com.example.uniride.domain.usecase.reservation.RefreshTripDetailUseCase
import com.example.uniride.domain.usecase.reservation.ReservationChangeResult
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.presentation.common.ContentState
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
import java.time.LocalDate
import javax.inject.Inject

/**
 * B6 Mi viaje, B6a without connection and B8 "¿Cancelar tu reserva?" (RF04). Everything is read
 * from the phone, so a confirmed trip is readable offline (12.1); the server is only asked for
 * news, on open and when the connection comes back. The phone of the driver goes out as an effect
 * only while the reservation is accepted (RNF07).
 */
@HiltViewModel
class MyTripViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeTripDetail: ObserveTripDetailUseCase,
    observeCampuses: ObserveCampusesUseCase,
    private val observeConnectivity: ObserveConnectivityUseCase,
    private val refreshTripDetail: RefreshTripDetailUseCase,
    private val cancelReservation: CancelReservationUseCase,
    private val dismissRejection: DismissReservationRejectionUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val tripId = TripId(checkNotNull(savedStateHandle.get<String>(TRIP_ID_KEY)) { "Falta tripId en la ruta" })

    private val refresh = MutableStateFlow(RefreshStatus())
    private val form = MutableStateFlow(FormStatus())

    private val _effects = Channel<MyTripEffect>(Channel.BUFFERED)
    val effects: Flow<MyTripEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<MyTripUiState> = combine(
        observeTripDetail(tripId),
        observeConnectivity(),
        refresh,
        form,
        observeCampuses(),
    ) { detail, isOnline, refreshStatus, formStatus, campuses ->
        MyTripUiState(
            content = contentFor(detail, campuses, refreshStatus),
            isOffline = !isOnline,
            isConfirmingCancel = formStatus.isConfirmingCancel,
            isCancelling = formStatus.isCancelling,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyTripUiState())

    init {
        refresh()
        refreshWhenConnectionReturns()
    }

    fun onAction(action: MyTripAction) {
        when (action) {
            MyTripAction.Refresh -> refresh()
            MyTripAction.AskCancel -> if (currentDetail()?.canCancel == true) {
                form.update { it.copy(isConfirmingCancel = true) }
            }
            MyTripAction.DismissCancel -> form.update { it.copy(isConfirmingCancel = false) }
            MyTripAction.ConfirmCancel -> cancel()
            MyTripAction.DismissRejection -> viewModelScope.launch {
                currentDetail()?.myReservation?.let { dismissRejection(it.id) }
            }
            MyTripAction.CallDriver -> contactPhone()?.let { send(MyTripEffect.Dial(it)) }
            MyTripAction.MessageDriver -> contactPhone()?.let { send(MyTripEffect.OpenWhatsApp(it)) }
            MyTripAction.FindOtherTrips -> send(MyTripEffect.NavigateToHome())
        }
    }

    /** RNF07: the phone is only handed to the screen while the reservation is accepted. */
    private fun contactPhone(): String? = currentDetail()?.contactPhone

    /**
     * B8 confirmed: the cancel is saved on the phone either way (Offline First) and the user goes
     * back to Inicio, where the snackbar says it. When it is not allowed (the trip started) they
     * stay here and are told why. One cancel at a time, so a double tap does not send two.
     */
    private fun cancel() {
        val reservation = currentDetail()?.myReservation
        form.update { it.copy(isConfirmingCancel = false) }
        if (reservation == null || form.value.isCancelling) return
        form.update { it.copy(isCancelling = true) }
        viewModelScope.launch {
            try {
                val effect = when (val result = cancelReservation(tripId, reservation.id)) {
                    ReservationChangeResult.Done -> MyTripEffect.NavigateToHome(
                        if (reservation.status == ReservationStatus.PENDIENTE) {
                            R.string.passenger_home_cancel_done
                        } else {
                            R.string.detail_cancel_done
                        },
                    )
                    is ReservationChangeResult.NotAllowed -> MyTripEffect.ShowMessage(result.reason.passengerMessageRes())
                    is ReservationChangeResult.Failed -> MyTripEffect.ShowMessage(result.error.messageRes())
                }
                _effects.send(effect)
            } finally {
                form.update { it.copy(isCancelling = false) }
            }
        }
    }

    private fun currentDetail(): TripDetail? = (uiState.value.content as? ContentState.Success)?.data?.detail

    private fun send(effect: MyTripEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun refresh() {
        if (refresh.value.isRefreshing) return
        refresh.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            val error = (refreshTripDetail(tripId) as? AppResult.Failure)?.error
            refresh.value = RefreshStatus(isRefreshing = false, hasRefreshed = true, lastError = error)
        }
    }

    /** 12.1: when the connection comes back, the screen brings the news by itself. */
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
     * The saved trip is always shown. Without it: loading until the first refresh answers, then
     * the error of the refresh, or "no encontramos el viaje" if the server does not have it either.
     */
    private fun contentFor(detail: TripDetail?, campuses: List<Campus>, status: RefreshStatus): ContentState<MyTripContent> {
        val error = status.lastError
        return when {
            detail != null -> ContentState.Success(
                MyTripContent(
                    detail = detail,
                    stage = detail.stage,
                    isAccepted = detail.isAccepted,
                    contactPhone = detail.contactPhone,
                    campusName = campuses.firstOrNull { it.code == detail.trip.campus }?.name,
                    today = LocalDate.now(clock),
                ),
            )
            !status.hasRefreshed || status.isRefreshing -> ContentState.Loading
            error == null || error == DataError.NOT_FOUND -> ContentState.Error(R.string.detail_not_found, canRetry = false)
            else -> error.toContentError()
        }
    }

    private data class RefreshStatus(
        val isRefreshing: Boolean = false,
        val hasRefreshed: Boolean = false,
        val lastError: DataError? = null,
    )

    private data class FormStatus(
        val isConfirmingCancel: Boolean = false,
        val isCancelling: Boolean = false,
    )

    companion object {
        const val TRIP_ID_KEY = "tripId"
    }
}
