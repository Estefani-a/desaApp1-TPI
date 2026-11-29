package com.example.uniride.presentation.mytrips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.mode.ObserveCurrentAppModeUseCase
import com.example.uniride.domain.usecase.trip.MyTripsEntry
import com.example.uniride.domain.usecase.trip.MyTripsOverview
import com.example.uniride.domain.usecase.trip.ObserveDriverTripsUseCase
import com.example.uniride.domain.usecase.trip.ObservePassengerTripsUseCase
import com.example.uniride.domain.usecase.trip.RefreshMyTripsUseCase
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.messageRes
import com.example.uniride.presentation.common.toContentError
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Mis viajes (B10, C9). The lists come from the phone, so they work offline (12.1); the server is
 * only asked for news on open, on pull to refresh and when the connection comes back. The mode
 * comes from [ObserveCurrentAppModeUseCase], the same one the shell uses.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MyTripsViewModel @Inject constructor(
    observeCurrentAppMode: ObserveCurrentAppModeUseCase,
    private val observePassengerTrips: ObservePassengerTripsUseCase,
    private val observeDriverTrips: ObserveDriverTripsUseCase,
    observeCampuses: ObserveCampusesUseCase,
    private val observeConnectivity: ObserveConnectivityUseCase,
    private val refreshMyTrips: RefreshMyTripsUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(MyTripsTab.UPCOMING)
    private val refresh = MutableStateFlow(RefreshStatus())

    private val _effects = Channel<MyTripsEffect>(Channel.BUFFERED)
    val effects: Flow<MyTripsEffect> = _effects.receiveAsFlow()

    /** The trips of the mode in use, which comes from the same use case as the shell: no copy to feed. */
    private val overview: Flow<Pair<AppMode, MyTripsOverview>> =
        observeCurrentAppMode().filterNotNull().map { it.mode }.distinctUntilChanged().flatMapLatest { current ->
            val trips = if (current == AppMode.PASAJERO) observePassengerTrips() else observeDriverTrips()
            trips.map { current to it }
        }

    val uiState: StateFlow<MyTripsUiState> = combine(
        overview,
        selectedTab,
        observeCampuses(),
        observeConnectivity(),
        refresh,
    ) { (current, trips), tab, campuses, isOnline, refreshStatus ->
        val content = contentFor(trips, tab, refreshStatus)
        MyTripsUiState(
            mode = current,
            selectedTab = tab,
            content = content,
            isRefreshing = refreshStatus.isRefreshing && content is ContentState.Success,
            campusNames = campuses.associate { it.code to it.name },
            today = LocalDate.now(clock),
            isOffline = !isOnline,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyTripsUiState(today = LocalDate.now(clock)))

    init {
        refresh()
        refreshWhenConnectionReturns()
    }

    fun onAction(action: MyTripsAction) {
        when (action) {
            is MyTripsAction.SelectTab -> selectedTab.value = action.tab
            MyTripsAction.Refresh -> refresh()
            MyTripsAction.PublishTrip -> send(MyTripsEffect.NavigateToPublish)
            is MyTripsAction.OpenTrip -> send(
                if (uiState.value.mode == AppMode.PASAJERO) {
                    MyTripsEffect.NavigateToMyTrip(action.tripId)
                } else {
                    MyTripsEffect.NavigateToDriverPanel(action.tripId)
                },
            )
        }
    }

    private fun send(effect: MyTripsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun refresh() {
        if (refresh.value.isRefreshing) return
        refresh.value = refresh.value.copy(isRefreshing = true)
        viewModelScope.launch {
            val error = (refreshMyTrips() as? AppResult.Failure)?.error
            refresh.value = RefreshStatus(isRefreshing = false, lastError = error)
            // With trips on screen the error is a Snackbar. Without connection the banner already
            // says it, and an expired session belongs to RF01.
            if (error != null && error != DataError.NO_CONNECTION && error != DataError.UNAUTHORIZED &&
                uiState.value.content is ContentState.Success
            ) {
                send(MyTripsEffect.ShowMessage(error.messageRes()))
            }
        }
    }

    /** 12.1: when the phone gets connection again, the list brings the news by itself. */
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
     * Saved trips are always shown. Without trips in the tab: loading during the first refresh,
     * the error if it failed with nothing saved, and empty otherwise. `UNAUTHORIZED` belongs to
     * RF01, as on the start screens.
     */
    private fun contentFor(trips: MyTripsOverview, tab: MyTripsTab, status: RefreshStatus): ContentState<List<MyTripsEntry>> {
        val entries = if (tab == MyTripsTab.UPCOMING) trips.upcoming else trips.history
        val error = status.lastError
        return when {
            entries.isNotEmpty() -> ContentState.Success(entries)
            !trips.isEmpty -> ContentState.Empty
            status.isRefreshing -> ContentState.Loading
            error == null || error == DataError.UNAUTHORIZED -> ContentState.Empty
            else -> error.toContentError()
        }
    }

    private data class RefreshStatus(
        val isRefreshing: Boolean = false,
        val lastError: DataError? = null,
    )
}
