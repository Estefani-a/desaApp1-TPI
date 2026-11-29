package com.example.uniride.presentation.mytrips

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.usecase.trip.MyTripsEntry
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ContentStateHost
import com.example.uniride.presentation.common.EmptyState
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PendingSyncChip
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.ReservationStatusChip
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.tone
import com.example.uniride.presentation.common.TripStatusChip
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Gets the [MyTripsViewModel], tells it the mode of the shell and turns its effects into
 * navigation.
 */
@Composable
fun MyTripsRoute(
    appMode: AppMode,
    onOpenMyTrip: (tripId: String) -> Unit,
    onOpenDriverPanel: (tripId: String) -> Unit,
    onPublishTrip: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MyTripsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val appSnackbar = LocalAppSnackbar.current
    val resources = LocalResources.current

    LaunchedEffect(viewModel, appMode) { viewModel.onAction(MyTripsAction.ModeChanged(appMode)) }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is MyTripsEffect.NavigateToMyTrip -> onOpenMyTrip(effect.tripId)
                is MyTripsEffect.NavigateToDriverPanel -> onOpenDriverPanel(effect.tripId)
                MyTripsEffect.NavigateToPublish -> onPublishTrip()
                is MyTripsEffect.ShowMessage -> {
                    val message = resources.getString(effect.messageRes)
                    if (appSnackbar != null) appSnackbar.show(message) else snackbarHostState.showSnackbar(message)
                }
            }
        }
    }

    MyTripsScreen(
        state = state,
        onAction = viewModel::onAction,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * Mis viajes (B10 for the passenger, C9 for the driver): the title, the Próximos / Historial tabs
 * and the trips of the chosen tab, each with its date, route and state (the reservation for the
 * passenger, the trip and its seats for the driver). A trip not synced yet says so. Offline it
 * keeps the saved trips under the banner (12.1).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyTripsScreen(
    state: MyTripsUiState,
    onAction: (MyTripsAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    // The shell with the bottom bar already leaves the space of the system bars
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.isOffline) {
                OfflineBanner(lastUpdatedAt = null)
            }
            Text(
                text = stringResource(R.string.my_trips_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .padding(horizontal = Dimens.ScreenPadding)
                    .padding(top = Dimens.SpaceS, bottom = Dimens.SpaceS)
                    .semantics { heading() },
            )
            MyTripsTabs(selected = state.selectedTab, onSelect = { onAction(MyTripsAction.SelectTab(it)) })
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { onAction(MyTripsAction.Refresh) },
                modifier = Modifier.weight(1f),
            ) {
                ContentStateHost(
                    state = state.content,
                    onRetry = { onAction(MyTripsAction.Refresh) },
                    empty = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            MyTripsEmptyState(state.mode, state.selectedTab)
                            if (state.showsPublishAction) PublishAnotherButton(onAction)
                        }
                    },
                ) { entries ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(Dimens.ScreenPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
                    ) {
                        items(entries, key = { it.trip.id.value }) { entry ->
                            MyTripRow(
                                entry = entry,
                                campusName = state.campusNames[entry.trip.campus],
                                onClick = { onAction(MyTripsAction.OpenTrip(entry.trip.id.value)) },
                            )
                        }
                        if (state.showsPublishAction) {
                            item(key = "publish-another") { PublishAnotherButton(onAction) }
                        }
                    }
                }
            }
        }
    }
}

/** End of Próximos in driver mode (C9): the way to publish another trip. */
@Composable
private fun PublishAnotherButton(onAction: (MyTripsAction) -> Unit) {
    SecondaryButton(
        text = stringResource(R.string.driver_publish_another),
        onClick = { onAction(MyTripsAction.PublishTrip) },
        iconRes = R.drawable.ic_plus,
        modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
    )
}

@Composable
private fun MyTripsTabs(selected: MyTripsTab, onSelect: (MyTripsTab) -> Unit) {
    val tabs = listOf(MyTripsTab.UPCOMING to R.string.my_trips_tab_upcoming, MyTripsTab.HISTORY to R.string.my_trips_tab_history)
    Column {
        PrimaryTabRow(
            selectedTabIndex = selected.ordinal,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onSurface,
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selected.ordinal, matchContentSize = true),
                    color = MaterialTheme.colorScheme.secondary,
                    width = 64.dp,
                )
            },
            divider = {},
        ) {
            tabs.forEach { (tab, labelRes) ->
                val isSelected = tab == selected
                Tab(
                    selected = isSelected,
                    onClick = { onSelect(tab) },
                    selectedContentColor = MaterialTheme.colorScheme.onSurface,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** One trip: "Hoy · 22:15", "Sede Monserrat → Caballito" (with the seats, for the driver) and the state. */
@Composable
internal fun MyTripRow(entry: MyTripsEntry, campusName: String?, onClick: () -> Unit) {
    val trip = entry.trip
    val time = formatTime(trip.schedule.departureTime)
    val campus = campusName ?: trip.campus.value
    val (from, to) = if (trip.route.direction == Direction.IDA) {
        trip.route.destinationNeighborhood to campus
    } else {
        campus to trip.route.destinationNeighborhood
    }
    val route = if (entry.reservationStatus == null) {
        stringResource(R.string.my_trips_route_with_seats, from, to, trip.totalSeats - trip.availableSeats, trip.totalSeats)
    } else {
        stringResource(R.string.my_trips_route, from, to)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = stringResource(R.string.my_trips_open_description, time), onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            modifier = Modifier.padding(Dimens.SpaceL),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.my_trips_when, dateLabel(trip.schedule.departureDate), time),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = route,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            EntryStatus(entry)
        }
    }
}

/** What is not synced yet says so first; then the trip if it was cancelled, or the reservation. */
@Composable
private fun EntryStatus(entry: MyTripsEntry) {
    val reservationStatus = entry.reservationStatus
    when {
        entry.isPendingSync -> PendingSyncChip(textRes = R.string.common_pending_sync_short)
        reservationStatus == null || entry.trip.status == TripStatus.CANCELADO || entry.trip.status == TripStatus.FINALIZADO ->
            TripStatusChip(entry.trip.status)
        // B10 says "Confirmado" for an accepted reservation, like B5; the driver's panel keeps "Aceptada"
        reservationStatus == ReservationStatus.ACEPTADA ->
            StatusChip(text = stringResource(R.string.my_trips_passenger_confirmed), tone = reservationStatus.tone)
        else -> ReservationStatusChip(reservationStatus)
    }
}

@Composable
private fun MyTripsEmptyState(mode: AppMode, tab: MyTripsTab) {
    val (titleRes, messageRes) = when (tab) {
        MyTripsTab.UPCOMING -> R.string.my_trips_empty_upcoming_title to
            if (mode == AppMode.PASAJERO) R.string.my_trips_empty_upcoming_passenger else R.string.my_trips_empty_upcoming_driver
        MyTripsTab.HISTORY -> R.string.my_trips_empty_history_title to R.string.my_trips_empty_history_message
    }
    EmptyState(title = stringResource(titleRes), message = stringResource(messageRes), iconRes = R.drawable.ic_nav_ticket)
}

private val previewEntries = listOf(
    MyTripsEntry(PreviewData.trip, ReservationStatus.ACEPTADA, isPendingSync = false),
    MyTripsEntry(PreviewData.fullTrip.copy(id = TripId("preview-2")), ReservationStatus.PENDIENTE, isPendingSync = false),
    MyTripsEntry(PreviewData.trip.copy(id = TripId("preview-3")), ReservationStatus.PENDIENTE, isPendingSync = true),
)

private val previewCampuses = mapOf(CampusCode("MONSERRAT") to "Sede Monserrat")

@Preview(showBackground = true, name = "Pasajero")
@Composable
private fun MyTripsPassengerPreview() {
    UniRideTheme {
        MyTripsScreen(
            state = MyTripsUiState(content = ContentState.Success(previewEntries), campusNames = previewCampuses),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, name = "Conductor sin conexión")
@Composable
private fun MyTripsDriverOfflinePreview() {
    UniRideTheme {
        MyTripsScreen(
            state = MyTripsUiState(
                mode = AppMode.CONDUCTOR,
                content = ContentState.Success(previewEntries.map { it.copy(reservationStatus = null) }),
                campusNames = previewCampuses,
                isOffline = true,
            ),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, name = "Historial vacío")
@Composable
private fun MyTripsEmptyPreview() {
    UniRideTheme {
        MyTripsScreen(
            state = MyTripsUiState(selectedTab = MyTripsTab.HISTORY, content = ContentState.Empty),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, name = "Cargando")
@Composable
private fun MyTripsLoadingPreview() {
    UniRideTheme { MyTripsScreen(state = MyTripsUiState(), onAction = {}) }
}

@Preview(showBackground = true, name = "Error")
@Composable
private fun MyTripsErrorPreview() {
    UniRideTheme {
        MyTripsScreen(state = MyTripsUiState(content = ContentState.Error(R.string.common_error_no_connection)), onAction = {})
    }
}
