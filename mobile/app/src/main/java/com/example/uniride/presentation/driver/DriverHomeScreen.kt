package com.example.uniride.presentation.driver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.RejectedTrip
import com.example.uniride.domain.model.Reservation
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.usecase.reservation.DriverPanel
import com.example.uniride.domain.usecase.reservation.DriverRequest
import com.example.uniride.domain.usecase.trip.MyTripsEntry
import com.example.uniride.presentation.common.BusinessZone
import com.example.uniride.presentation.common.CompactTripRow
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ContentStateHost
import com.example.uniride.presentation.common.Greeting
import com.example.uniride.presentation.common.InfoCard
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.common.TripCard
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.common.messageRes
import com.example.uniride.presentation.reservations.DriverPanelAction
import com.example.uniride.presentation.reservations.DriverPanelEffects
import com.example.uniride.presentation.reservations.DriverPanelOverlays
import com.example.uniride.presentation.reservations.DriverPanelUiState
import com.example.uniride.presentation.reservations.FinishTripBar
import com.example.uniride.presentation.reservations.driverPanelItems
import com.example.uniride.presentation.reservations.driverPanelViewModel
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import java.time.Instant
import java.time.LocalDate

/**
 * Gets the [DriverHomeViewModel] and, when there is a next trip, the panel of that trip
 * ([driverPanelViewModel]); turns the effects into the callbacks: [onPublishTrip] opens C2,
 * [onOpenTrip] opens the trip and [onEditVehicle] the vehicle of the profile (D2).
 */
@Composable
fun DriverHomeRoute(
    onPublishTrip: () -> Unit,
    onOpenTrip: (tripId: String) -> Unit,
    onEditVehicle: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DriverHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val appSnackbar = LocalAppSnackbar.current
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                DriverHomeEffect.NavigateToPublish -> onPublishTrip()
                DriverHomeEffect.NavigateToVehicle -> onEditVehicle()
                is DriverHomeEffect.NavigateToPanel -> onOpenTrip(effect.tripId)
                is DriverHomeEffect.ShowMessage -> {
                    val message = resources.getString(effect.messageRes)
                    // The shell's snackbar outlives the screen; previews and tests use their own
                    if (appSnackbar != null) appSnackbar.show(message) else snackbarHostState.showSnackbar(message)
                }
            }
        }
    }

    // One panel per trip: when the next trip changes (finished, a new one is first) it is another one.
    //
    // Known limitation: `hiltViewModel(key = tripId)` stores each panel ViewModel in the owner of this
    // destination, and nothing removes the ones of trips that already left the list (there is no API to
    // clear a single key). They stay idle until the Inicio is popped: the flows of a ViewModel stop 5 s
    // after nobody collects them (WhileSubscribed), so what stays is a few small objects per trip the
    // driver handled in one session. A single ViewModel that changes its trip would avoid it, but it
    // would reset the overlays and the refresh state on every change; not worth it here.
    val nextTripId = state.nextTrip?.id?.value
    val panelViewModel = nextTripId?.let { driverPanelViewModel(it) }
    val panelState = panelViewModel?.let {
        DriverPanelEffects(
            viewModel = it,
            snackbarHostState = snackbarHostState,
            onOpenTrip = onOpenTrip,
            onTripClosed = {},
        )
        it.uiState.collectAsStateWithLifecycle().value
    }

    DriverHomeScreen(
        state = state,
        panelState = panelState,
        onAction = viewModel::onAction,
        onPanelAction = { panelViewModel?.onAction(it) },
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * Inicio del conductor (RF02, RF04). Deliberate composition between features: this Inicio embeds the
 * panel of `reservations` (C4), which is the same screen the driver opens from Mis viajes, instead of
 * copying it. Everything else shared lives in `presentation/common`.
 *
 * Without a published trip it is C1: greeting, the question,
 * the button to publish and the vehicle. With one it is C4 (or C6 when it is full): the panel of
 * the next trip with its requests and passengers; the other upcoming trips go under it. Offline
 * it keeps showing what is saved under the "Sin conexión" banner (C4a) and a trip or an answer not
 * synced yet carries its mark (12.1).
 */
@Composable
fun DriverHomeScreen(
    state: DriverHomeUiState,
    panelState: DriverPanelUiState?,
    onAction: (DriverHomeAction) -> Unit,
    onPanelAction: (DriverPanelAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val panel = (panelState?.content as? ContentState.Success)?.data
    // The shell with the bottom bar already leaves the space of the system bars
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (panelState != null && panel?.canBeFinished == true) {
                FinishTripBar(
                    isFinishing = panelState.isFinishing,
                    onClick = { onPanelAction(DriverPanelAction.AskFinish) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.isOffline) {
                OfflineBanner(lastUpdatedAt = null)
            }
            ContentStateHost(
                state = state.content,
                onRetry = { onAction(DriverHomeAction.Refresh) },
                modifier = Modifier.weight(1f),
                empty = { DriverHomeList { emptyHomeItems(state, onAction) } },
            ) { content ->
                DriverHomeList {
                    items(content.rejections, key = { "rejected-" + it.tripId.value }) { rejected ->
                        RejectionCard(
                            rejected = rejected,
                            today = content.today,
                            onDismiss = { onAction(DriverHomeAction.DismissRejection(rejected.tripId.value)) },
                        )
                    }
                    if (content.trips.isEmpty()) {
                        emptyHomeItems(state, onAction)
                    } else {
                        tripItems(content, panelState, panel, onAction, onPanelAction)
                    }
                }
            }
        }
    }
    if (panelState != null) {
        DriverPanelOverlays(state = panelState, onAction = onPanelAction)
    }
}

@Composable
private fun DriverHomeList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.ScreenPadding,
            end = Dimens.ScreenPadding,
            top = Dimens.SpaceXs,
            bottom = Dimens.SpaceL,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        content = content,
    )
}

/** C4 / C6: the title, the panel of the next trip and, under it, the other upcoming trips. */
private fun LazyListScope.tripItems(
    content: DriverHomeContent,
    panelState: DriverPanelUiState?,
    panel: DriverPanel?,
    onAction: (DriverHomeAction) -> Unit,
    onPanelAction: (DriverPanelAction) -> Unit,
) {
    val next = content.trips.first()
    item(key = "title") {
        Text(
            text = stringResource(
                if (next.schedule.departureDate == content.today) R.string.passenger_home_today_trip else R.string.passenger_home_next_trip,
            ),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
    }
    if (panelState != null && panel != null) {
        driverPanelItems(panel = panel, state = panelState, onAction = onPanelAction)
    } else {
        // The panel is still loading: the saved trip is already there to see
        item(key = "next-trip") {
            TripCard(
                trip = next,
                campusName = content.campusNames[next.campus],
                today = content.today,
                isPendingSync = next.id in content.pendingTripIds,
                onClick = { onAction(DriverHomeAction.OpenTrip(next.id.value)) },
            )
        }
    }
    val others = content.trips.drop(1)
    if (others.isNotEmpty()) {
        item(key = "others-title") {
            Text(
                text = stringResource(R.string.driver_home_trips_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(top = Dimens.SpaceS)
                    .semantics { heading() },
            )
        }
        // The same compact row as C9 Mis viajes: the feed card would show the driver herself
        items(others, key = { it.id.value }) { trip ->
            CompactTripRow(
                entry = MyTripsEntry(
                    trip = trip,
                    reservationStatus = null,
                    isPendingSync = trip.id in content.pendingTripIds,
                    pendingRequests = content.pendingRequestsOf(trip.id),
                ),
                campusName = content.campusNames[trip.campus],
                today = content.today,
                onClick = { onAction(DriverHomeAction.OpenTrip(trip.id.value)) },
            )
        }
    }
    // Once there is a trip, the way to publish another one is here (C1 only has it while empty)
    item(key = "publish-another") {
        SecondaryButton(
            text = stringResource(R.string.driver_publish_another),
            onClick = { onAction(DriverHomeAction.PublishTrip) },
            iconRes = R.drawable.ic_plus,
            modifier = Modifier.padding(top = Dimens.SpaceS),
        )
    }
}

/** C1: greeting, title, empty state with the button to publish, and the vehicle. */
private fun LazyListScope.emptyHomeItems(state: DriverHomeUiState, onAction: (DriverHomeAction) -> Unit) {
    item(key = "greeting") {
        val greeting = state.firstName?.let { stringResource(state.greeting.withNameRes, it) }
            ?: stringResource(state.greeting.withoutNameRes)
        Column {
            Text(
                text = greeting,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.driver_home_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
    item(key = "empty") {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.SpaceL),
        ) {
            CarIllustration()
            Text(
                text = stringResource(R.string.driver_home_empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.driver_home_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (state.vehicle != null) {
                PrimaryButton(
                    text = stringResource(R.string.driver_home_publish),
                    onClick = { onAction(DriverHomeAction.PublishTrip) },
                    modifier = Modifier.padding(top = Dimens.SpaceS),
                )
            } else {
                // Driving needs a vehicle: the way out is to load it (D2)
                PrimaryButton(
                    text = stringResource(R.string.driver_home_load_vehicle),
                    onClick = { onAction(DriverHomeAction.EditVehicle) },
                    modifier = Modifier.padding(top = Dimens.SpaceS),
                )
            }
        }
    }
    state.vehicle?.let { vehicle ->
        item(key = "vehicle") { VehicleRow(vehicle = vehicle, onEdit = { onAction(DriverHomeAction.EditVehicle) }) }
    }
}

/** Stand-in of the illustration of C1: the guide has no drawing for it yet, only a placeholder. */
@Composable
private fun CarIllustration(modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.outline
    val description = stringResource(R.string.driver_home_illustration_description)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = 180.dp, height = 120.dp)
            .clearAndSetSemantics { contentDescription = description }
            .drawWithContent {
                drawContent()
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    color = line,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                    ),
                )
            },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_car),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
    }
}

/** Vehicle of the profile, with the pencil that leads to edit it (D2). */
@Composable
private fun VehicleRow(vehicle: Vehicle, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    InfoCard(modifier) {
        Row(
            modifier = Modifier.padding(Dimens.SpaceL),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painter = painterResource(R.drawable.ic_car), contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.driver_home_vehicle_name, vehicle.brand, vehicle.model, vehicle.color),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.driver_home_vehicle_plate, vehicle.plate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.driver_home_edit_vehicle),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Notice of a trip the server refused: the reason and a button to forget it. */
@Composable
private fun RejectionCard(rejected: RejectedTrip, today: LocalDate, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.SpaceL),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
        ) {
            Text(
                text = stringResource(R.string.driver_home_rejected_title),
                style = MaterialTheme.typography.titleMedium,
            )
            rejected.trip?.let { trip ->
                Text(
                    text = stringResource(
                        R.string.driver_home_rejected_trip,
                        dateLabel(trip.schedule.departureDate, today),
                        formatTime(trip.schedule.departureTime),
                        trip.route.destinationNeighborhood,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = stringResource(rejected.error.messageRes()),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = Dimens.MinTouchTarget),
            ) {
                Text(stringResource(R.string.driver_home_rejected_dismiss))
            }
        }
    }
}

private val previewCampusNames = mapOf(
    PreviewData.trip.campus to "Sede Monserrat",
    PreviewData.fullTrip.campus to "Sede Belgrano",
)

private val previewVehicle = Vehicle(brand = "Fiat", model = "Cronos", color = "Blanco", plate = "AE 456 FG")

private val previewContent = DriverHomeContent(
    trips = PreviewData.trips,
    today = PreviewData.trip.schedule.departureDate,
    pendingTripIds = setOf(PreviewData.fullTrip.id),
    campusNames = previewCampusNames,
)

private val previewRejection = RejectedTrip(
    tripId = TripId("rejected"),
    trip = PreviewData.trip.copy(id = TripId("rejected"), status = TripStatus.CANCELADO),
    error = DataError.VALIDATION,
)

private fun previewState(
    content: ContentState<DriverHomeContent>,
    isOffline: Boolean = false,
    vehicle: Vehicle? = previewVehicle,
) = DriverHomeUiState(
    content = content,
    isOffline = isOffline,
    greeting = Greeting.NIGHT,
    firstName = "Nicolás",
    vehicle = vehicle,
)

private fun previewPanelState(requests: Boolean = true) = DriverPanelUiState(
    content = ContentState.Success(
        DriverPanel(
            trip = PreviewData.trip.copy(availableSeats = if (requests) 1 else 0),
            requests = if (requests) {
                listOf(
                    previewDriverRequest("1", "Tomás Ruiz", ReservationStatus.PENDIENTE),
                    previewDriverRequest("2", "Lucía Romero", ReservationStatus.ACEPTADA, phone = "+5491155550002"),
                )
            } else {
                listOf(previewDriverRequest("2", "Lucía Romero", ReservationStatus.ACEPTADA, phone = "+5491155550002"))
            },
            hasStarted = false,
        ),
    ),
    campusNames = previewCampusNames,
)

private fun previewDriverRequest(id: String, name: String, status: ReservationStatus, phone: String? = null) =
    DriverRequest(
        reservation = Reservation(
            id = ReservationId(id),
            tripId = PreviewData.trip.id,
            passenger = Participant(UserId("user-$id"), name, 4.6, phone),
            status = status,
            reservedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
            updatedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
        ),
        isPendingSync = false,
        rejection = null,
    )

@Composable
private fun PreviewScreen(state: DriverHomeUiState, panelState: DriverPanelUiState? = null) {
    UniRideTheme { DriverHomeScreen(state = state, panelState = panelState, onAction = {}, onPanelAction = {}) }
}

@Preview(showBackground = true, name = "Cargando")
@Composable
private fun DriverHomeLoadingPreview() = PreviewScreen(previewState(ContentState.Loading))

/** C1. */
@Preview(showBackground = true, heightDp = 780, name = "C1 Sin viaje")
@Composable
private fun DriverHomeEmptyPreview() = PreviewScreen(previewState(ContentState.Empty))

/** C1 sin vehículo. */
@Preview(showBackground = true, heightDp = 780, name = "C1 Sin vehículo")
@Composable
private fun DriverHomeNoVehiclePreview() = PreviewScreen(previewState(ContentState.Empty, vehicle = null))

/** C4. */
@Preview(showBackground = true, heightDp = 900, name = "C4 Con viaje")
@Composable
private fun DriverHomeContentPreview() =
    PreviewScreen(previewState(ContentState.Success(previewContent)), previewPanelState())

/** C6. */
@Preview(showBackground = true, heightDp = 780, name = "C6 Viaje completo")
@Composable
private fun DriverHomeFullPreview() =
    PreviewScreen(previewState(ContentState.Success(previewContent)), previewPanelState(requests = false))

/** C4a. */
@Preview(showBackground = true, heightDp = 780, name = "C4a Sin conexión")
@Composable
private fun DriverHomeOfflinePreview() =
    PreviewScreen(previewState(ContentState.Success(previewContent), isOffline = true), previewPanelState())

@Preview(showBackground = true, name = "Con un rechazo")
@Composable
private fun DriverHomeRejectionPreview() = PreviewScreen(
    previewState(ContentState.Success(previewContent.copy(rejections = listOf(previewRejection)))),
)

@Preview(showBackground = true, name = "Error sin viajes")
@Composable
private fun DriverHomeErrorPreview() =
    PreviewScreen(previewState(ContentState.Error(R.string.common_error_server)))
