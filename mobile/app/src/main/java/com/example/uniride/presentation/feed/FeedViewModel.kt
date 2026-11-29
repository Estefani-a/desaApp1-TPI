package com.example.uniride.presentation.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uniride.R
import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.model.TripFilters
import com.example.uniride.domain.usecase.campus.ObserveCampusesUseCase
import com.example.uniride.domain.usecase.campus.RefreshCampusesUseCase
import com.example.uniride.domain.usecase.connectivity.ObserveConnectivityUseCase
import com.example.uniride.domain.usecase.profile.ObserveCurrentUserUseCase
import com.example.uniride.domain.usecase.reservation.ObserveMyActiveTripUseCase
import com.example.uniride.domain.usecase.trip.ObserveFeedFiltersUseCase
import com.example.uniride.domain.usecase.trip.ObserveLastTripsRefreshUseCase
import com.example.uniride.domain.usecase.trip.ObserveTripsUseCase
import com.example.uniride.domain.usecase.trip.RefreshTripsUseCase
import com.example.uniride.domain.usecase.trip.SaveFeedFiltersUseCase
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.Greeting
import com.example.uniride.presentation.common.defaultDirectionAt
import com.example.uniride.presentation.common.firstNameOf
import com.example.uniride.presentation.common.messageRes
import com.example.uniride.presentation.common.toContentError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/**
 * B1 Explorar (RF03). The list always comes from the data saved on the phone, filtered by the
 * last filters the user chose; the server is only asked for news (on open, pull to refresh and
 * when the connection comes back). Offline the saved trips stay on screen under the banner.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FeedViewModel @Inject constructor(
    observeTrips: ObserveTripsUseCase,
    private val refreshTrips: RefreshTripsUseCase,
    observeFeedFilters: ObserveFeedFiltersUseCase,
    private val saveFeedFilters: SaveFeedFiltersUseCase,
    observeCampuses: ObserveCampusesUseCase,
    private val refreshCampuses: RefreshCampusesUseCase,
    observeLastTripsRefresh: ObserveLastTripsRefreshUseCase,
    private val observeConnectivity: ObserveConnectivityUseCase,
    observeCurrentUser: ObserveCurrentUserUseCase,
    observeMyActiveTrip: ObserveMyActiveTripUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val refresh = MutableStateFlow(RefreshStatus())

    private val _effects = Channel<FeedEffect>(Channel.BUFFERED)
    val effects: Flow<FeedEffect> = _effects.receiveAsFlow()

    /** Who looks at the feed and which trip they already hold: neither shows up in the list. */
    private val viewer: Flow<Viewer> = combine(
        observeCurrentUser(),
        observeMyActiveTrip().map { it?.trip?.id }.distinctUntilChanged(),
    ) { user, activeTripId -> Viewer(user?.id, firstNameOf(user?.profile?.fullName), activeTripId) }

    /**
     * The trips of the current filters, together with those filters. The direction is always
     * chosen: the saved one or, if none, the default of the hour ([defaultDirectionAt]). The trip
     * the passenger already requested (B4/B5/B7) and the ones they drive themselves are left out.
     */
    private val filteredTrips: Flow<Pair<TripFilters, List<Trip>>> =
        observeFeedFilters().map { withDirection(it) }.distinctUntilChanged().flatMapLatest { filters ->
            combine(observeTrips(filters), viewer) { trips, viewer ->
                filters to trips.filter { viewer.canSee(it) }
            }
        }

    val uiState: StateFlow<FeedUiState> = combine(
        filteredTrips,
        observeCampuses(),
        observeConnectivity(),
        observeLastTripsRefresh(),
        refresh,
        viewer,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val filtered = values[0] as Pair<TripFilters, List<Trip>>
        val (filters, trips) = filtered
        @Suppress("UNCHECKED_CAST")
        val campuses = values[1] as List<Campus>
        val isOnline = values[2] as Boolean
        val lastRefreshedAt = values[3] as Instant?
        val refreshStatus = values[4] as RefreshStatus
        val viewer = values[5] as Viewer
        FeedUiState(
            content = contentFor(trips, lastRefreshedAt, refreshStatus),
            filters = filters,
            campuses = campuses,
            dateOptions = dateOptions(filters.date),
            today = LocalDate.now(clock),
            isOffline = !isOnline,
            isRefreshing = refreshStatus.isRefreshing && trips.isNotEmpty(),
            lastUpdatedAt = lastRefreshedAt?.atZone(clock.zone)?.toLocalTime(),
            greeting = Greeting.of(LocalTime.now(clock)),
            firstName = viewer.firstName,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FeedUiState(today = LocalDate.now(clock)))

    init {
        refresh(userInitiated = false)
        viewModelScope.launch { refreshCampuses() }
        refreshWhenConnectionReturns()
    }

    fun onAction(action: FeedAction) {
        when (action) {
            is FeedAction.ChangeFilters -> viewModelScope.launch { saveFeedFilters(action.filters) }
            FeedAction.ClearFilters -> viewModelScope.launch {
                saveFeedFilters(TripFilters(direction = uiState.value.filters.direction))
            }
            FeedAction.Refresh -> refresh(userInitiated = true)
            is FeedAction.OpenTrip -> viewModelScope.launch {
                _effects.send(FeedEffect.NavigateToDetail(action.tripId))
            }
        }
    }

    private fun refresh(userInitiated: Boolean) {
        if (refresh.value.isRefreshing) return
        refresh.value = refresh.value.copy(isRefreshing = true)
        viewModelScope.launch {
            val result = refreshTrips()
            val error = (result as? AppResult.Failure)?.error
            refresh.value = RefreshStatus(isRefreshing = false, lastError = error)
            // With trips on screen the error does not replace them: it is a Snackbar
            if (error != null && userInitiated && uiState.value.content is ContentState.Success) {
                _effects.send(FeedEffect.ShowMessage(error.messageRes()))
            }
            if (result is AppResult.Success && uiState.value.campuses.isEmpty()) refreshCampuses()
        }
    }

    /** 12.1: when the phone gets connection again, the feed brings the news by itself. */
    private fun refreshWhenConnectionReturns() {
        viewModelScope.launch {
            var wasOffline = false
            observeConnectivity().distinctUntilChanged().collect { isOnline ->
                if (isOnline && wasOffline) refresh(userInitiated = false)
                wasOffline = !isOnline
            }
        }
    }

    /**
     * Saved trips are shown whenever there are some. Without trips, it depends on whether the
     * feed was ever refreshed: if it was, the list is just empty; if not (first start), it is
     * loading, or an error if the first refresh failed.
     */
    private fun contentFor(trips: List<Trip>, lastRefreshedAt: Instant?, status: RefreshStatus): ContentState<List<Trip>> =
        when {
            trips.isNotEmpty() -> ContentState.Success(trips)
            lastRefreshedAt != null -> ContentState.Empty
            status.isRefreshing -> ContentState.Loading
            else -> when (val error = status.lastError) {
                null -> ContentState.Loading
                DataError.NO_CONNECTION -> ContentState.Error(R.string.feed_first_start_offline)
                else -> error.toContentError()
            }
        }

    /** Today and the next six days; a chosen date further away stays as an option. */
    private fun dateOptions(selected: LocalDate?): List<LocalDate> {
        val today = LocalDate.now(clock)
        val week = (0L until DAYS_TO_CHOOSE).map { today.plusDays(it) }
        return if (selected != null && selected !in week) week + selected else week
    }

    private fun withDirection(filters: TripFilters): TripFilters =
        if (filters.direction != null) filters else filters.copy(direction = defaultDirectionAt(LocalTime.now(clock)))

    private data class Viewer(val userId: UserId?, val firstName: String?, val activeTripId: TripId?) {
        fun canSee(trip: Trip): Boolean = trip.id != activeTripId && (userId == null || !trip.isDrivenBy(userId))
    }

    private data class RefreshStatus(
        val isRefreshing: Boolean = false,
        val lastError: DataError? = null,
    )

    private companion object {
        const val DAYS_TO_CHOOSE = 7L
    }
}
