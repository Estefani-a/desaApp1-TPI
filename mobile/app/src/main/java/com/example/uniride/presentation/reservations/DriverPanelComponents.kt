package com.example.uniride.presentation.reservations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.usecase.reservation.DriverPanel
import com.example.uniride.domain.usecase.reservation.DriverRequest
import com.example.uniride.presentation.common.ConfirmDialog
import com.example.uniride.presentation.common.ContactButton
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.InfoCard
import com.example.uniride.presentation.common.InitialsAvatar
import com.example.uniride.presentation.common.PendingSyncChip
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.RejectionNotice
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.StatusTone
import com.example.uniride.presentation.common.TripStatusChip
import com.example.uniride.presentation.common.VerifiedRating
import com.example.uniride.presentation.common.driverMessageRes
import com.example.uniride.presentation.common.firstNameOf
import com.example.uniride.presentation.common.formatMoney
import com.example.uniride.presentation.common.formatPhone
import com.example.uniride.presentation.common.formatRating
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.theme.Dimens

/*
 * Pieces of the panel of a trip (C4, C4a, C5, C5a, C6, C7), shared by the Inicio of the driver
 * and by the screen that opens from Mis viajes.
 */

/**
 * The items of the panel in a lazy list: the card of the trip, the notice of a trip not synced
 * yet (C4a), the pending requests (C4) and the confirmed passengers (C6). When the trip is full
 * it says so instead of listing the requests, because there is no seat left to give.
 */
fun LazyListScope.driverPanelItems(
    panel: DriverPanel,
    state: DriverPanelUiState,
    onAction: (DriverPanelAction) -> Unit,
) {
    val trip = panel.trip
    item(key = "trip-card") {
        TripStatusCard(
            trip = trip,
            campusName = state.campusNames[trip.campus],
            isPendingSync = panel.isTripPendingSync,
            onClick = { onAction(DriverPanelAction.OpenTrip) },
            onCancel = if (panel.canBeCancelled) {
                { onAction(DriverPanelAction.AskCancel) }
            } else {
                null
            },
            isCancelling = state.isCancelling,
        )
    }
    if (panel.isTripPendingSync) {
        item(key = "trip-pending-alert") { TripPendingAlert() }
    }

    val isFull = trip.availableSeats == 0
    if (isFull) {
        item(key = "full-note") {
            Text(
                text = stringResource(R.string.driver_panel_full_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        item(key = "requests-title") {
            SectionTitle(stringResource(R.string.driver_panel_requests_count, panel.pendingRequests.size))
        }
        if (panel.pendingRequests.isEmpty()) {
            item(key = "requests-empty") {
                Text(
                    text = stringResource(R.string.driver_panel_empty_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(panel.pendingRequests, key = { "request-" + it.reservation.id.value }) { request ->
            RequestCard(
                request = request,
                canAnswer = request.canBeAnswered && !panel.hasStarted,
                isAnswering = state.answeringId == request.reservation.id.value,
                isBusy = state.answeringId != null,
                onAction = onAction,
            )
        }
    }

    if (panel.confirmed.isNotEmpty()) {
        item(key = "confirmed-title") {
            SectionTitle(stringResource(R.string.driver_panel_confirmed_count, panel.confirmed.size))
        }
        items(panel.confirmed, key = { "confirmed-" + it.reservation.id.value }) { request ->
            ConfirmedRow(request = request, onAction = onAction)
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier.semantics { heading() },
    )
}

/**
 * Card of the trip: its state (and "Pendiente de sincronizar" while the server does not have
 * it), the time with the route, the arrival and the contribution, and the seats as little
 * people: filled for each passenger and dashed for each free one. With [onCancel] the corner has
 * the menu ⋮ of the trip; it is `null` when the trip can no longer be cancelled. (The "Editar" of
 * the Figma is not there: the contract has no operation to edit a trip.)
 */
@Composable
fun TripStatusCard(
    trip: Trip,
    campusName: String?,
    isPendingSync: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
    isCancelling: Boolean = false,
) {
    val campus = campusName ?: trip.campus.value
    val neighborhood = trip.route.destinationNeighborhood
    val (origin, destination) = trip.route.originAndDestination(atCampus = campus, atNeighborhood = neighborhood)
    val route = stringResource(R.string.my_trips_route, origin, destination)
    val price = if (trip.contributionPerSeat > 0) {
        stringResource(R.string.driver_panel_price_per_seat, formatMoney(trip.contributionPerSeat))
    } else {
        stringResource(R.string.trip_card_contribution_free)
    }
    val detail = trip.schedule.estimatedArrivalTime?.let {
        stringResource(R.string.driver_panel_arrival_price, formatTime(it), price)
    } ?: price
    val taken = trip.totalSeats - trip.availableSeats
    val openLabel = stringResource(R.string.trip_card_open_description, formatTime(trip.schedule.departureTime))

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = openLabel },
    ) {
        Box {
            Column(modifier = Modifier.padding(Dimens.SpaceL + 2.dp), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS), verticalAlignment = Alignment.CenterVertically) {
                    TripStatusChip(trip.status)
                    if (isPendingSync) PendingSyncChip()
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = formatTime(trip.schedule.departureTime), style = MaterialTheme.typography.headlineMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(text = route, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(trip.totalSeats) { index -> SeatDot(isTaken = index < taken) }
                    Text(
                        text = stringResource(R.string.driver_panel_seats_taken, taken, trip.totalSeats),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = Dimens.SpaceXs),
                    )
                }
            }
            if (onCancel != null) {
                TripMenu(
                    isCancelling = isCancelling,
                    onCancel = onCancel,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp),
                )
            }
        }
    }
}

/** Menu ⋮ of the card of the trip. The button is 48 dp; while the trip is being cancelled it waits. */
@Composable
private fun TripMenu(isCancelling: Boolean, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { isOpen = true }, enabled = !isCancelling, modifier = Modifier.size(Dimens.MinTouchTarget)) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.driver_panel_menu_description),
            )
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.driver_panel_cancel_trip), color = MaterialTheme.colorScheme.error) },
                onClick = {
                    isOpen = false
                    onCancel()
                },
            )
        }
    }
}

@Composable
private fun SeatDot(isTaken: Boolean) {
    val description = stringResource(if (isTaken) R.string.driver_panel_seat_occupied else R.string.driver_panel_seat_free)
    val line = MaterialTheme.colorScheme.outline
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clearAndSetSemantics { contentDescription = description }
            .then(
                if (isTaken) {
                    Modifier.background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small)
                } else {
                    Modifier.dashedBorder(line)
                },
            ),
    ) {
        if (isTaken) {
            Icon(
                painter = painterResource(R.drawable.ic_person),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(Dimens.IconSmall),
            )
        }
    }
}

private fun Modifier.dashedBorder(color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = 1.5.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(8.dp.toPx()),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}

/** C4a: the trip was published without connection; the requests come when it is synced. */
@Composable
private fun TripPendingAlert(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.SpaceL, vertical = Dimens.SpaceM),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_cloud_off),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Text(
                    text = stringResource(R.string.driver_panel_trip_pending_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.driver_panel_trip_pending_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A request: who asks (tap to open the profile, C5) and, while it can be answered, "Rechazar"
 * (which asks for confirmation, C5a) and "Aceptar". [PendingSyncChip] marks an answer saved on
 * the phone that the server did not get yet.
 */
@Composable
private fun RequestCard(
    request: DriverRequest,
    canAnswer: Boolean,
    isAnswering: Boolean,
    isBusy: Boolean,
    onAction: (DriverPanelAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val passenger = request.reservation.passenger
    val id = request.reservation.id.value
    InfoCard(modifier) {
        Column(modifier = Modifier.padding(Dimens.SpaceL), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            request.rejection?.let { rejection ->
                RejectionNotice(
                    messageRes = rejection.driverMessageRes(),
                    onDismiss = { onAction(DriverPanelAction.DismissRejection(id)) },
                )
            }
            val openProfile = stringResource(R.string.driver_panel_open_profile_description, passenger.displayName)
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = openProfile) { onAction(DriverPanelAction.OpenProfile(id)) },
            ) {
                InitialsAvatar(displayName = passenger.displayName, size = 40.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = passenger.displayName, style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        VerifiedRating(rating = passenger.rating)
                        Text(
                            text = stringResource(R.string.driver_panel_request_seats),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (request.isPendingSync) PendingSyncChip()
            if (canAnswer) {
                AnswerButtons(
                    passengerName = passenger.displayName,
                    isAnswering = isAnswering,
                    enabled = !isBusy,
                    onAccept = { onAction(DriverPanelAction.Accept(id)) },
                    onReject = { onAction(DriverPanelAction.AskReject(id)) },
                )
            }
        }
    }
}

@Composable
private fun AnswerButtons(
    passengerName: String,
    isAnswering: Boolean,
    enabled: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rejectDescription = stringResource(R.string.driver_panel_reject_description, passengerName)
    val acceptDescription = stringResource(R.string.driver_panel_accept_description, passengerName)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        SecondaryButton(
            text = stringResource(R.string.driver_panel_reject),
            onClick = onReject,
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = rejectDescription },
        )
        PrimaryButton(
            text = stringResource(R.string.driver_panel_accept),
            onClick = onAccept,
            enabled = enabled,
            isLoading = isAnswering,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = acceptDescription },
        )
    }
}

/**
 * A confirmed passenger with the phone and the call and WhatsApp buttons. The phone is only
 * known for an accepted reservation (RNF07), so without it the buttons are not drawn.
 */
@Composable
private fun ConfirmedRow(request: DriverRequest, onAction: (DriverPanelAction) -> Unit, modifier: Modifier = Modifier) {
    val passenger = request.reservation.passenger
    val id = request.reservation.id.value
    val firstName = firstNameOf(passenger.displayName).orEmpty()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        request.rejection?.let { rejection ->
            RejectionNotice(
                messageRes = rejection.driverMessageRes(),
                onDismiss = { onAction(DriverPanelAction.DismissRejection(id)) },
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
        ) {
            InitialsAvatar(displayName = passenger.displayName, size = 40.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = passenger.displayName, style = MaterialTheme.typography.titleSmall)
                val contact = listOfNotNull(
                    passenger.phone?.let(::formatPhone),
                    passenger.rating?.let { "★ " + formatRating(it) },
                ).joinToString(" · ")
                if (contact.isNotEmpty()) {
                    Text(
                        text = contact,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (request.isPendingSync) PendingSyncChip()
            }
            if (passenger.phone != null) {
                ContactButton(
                    iconRes = R.drawable.ic_phone,
                    description = stringResource(R.string.passenger_home_call, firstName),
                    onClick = { onAction(DriverPanelAction.Call(id)) },
                )
                ContactButton(
                    iconRes = R.drawable.ic_message,
                    description = stringResource(R.string.passenger_home_whatsapp, firstName),
                    onClick = { onAction(DriverPanelAction.Message(id)) },
                )
            }
        }
    }
}

/** "Finalizar viaje" of the bottom bar (C6): outlined, as in the Figma. */
@Composable
fun FinishTripBar(isFinishing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxWidth()) {
        SecondaryButton(
            text = stringResource(R.string.driver_panel_finish),
            onClick = onClick,
            isLoading = isFinishing,
            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceM),
        )
    }
}

/**
 * What the panel opens over the list: the profile of a request (C5), the confirmation to reject
 * (C5a), the one to finish the trip (C7) and the one to cancel it (menu ⋮ of C4).
 */
@Composable
fun DriverPanelOverlays(
    state: DriverPanelUiState,
    onAction: (DriverPanelAction) -> Unit,
) {
    val panel = (state.content as? ContentState.Success)?.data ?: return
    state.profileRequest?.let { request ->
        RequestProfileSheet(
            request = request,
            trip = panel.trip,
            canAnswer = request.canBeAnswered && !panel.hasStarted,
            isBusy = state.answeringId != null,
            onAction = onAction,
        )
    }
    state.rejectingRequest?.let { request ->
        val name = request.reservation.passenger.displayName
        ConfirmDialog(
            title = stringResource(R.string.driver_panel_reject_title, firstNameOf(name).orEmpty()),
            message = stringResource(R.string.driver_panel_reject_message),
            confirm = stringResource(R.string.driver_panel_reject),
            dismiss = stringResource(R.string.driver_panel_dialog_cancel),
            onConfirm = { onAction(DriverPanelAction.ConfirmReject) },
            onDismiss = { onAction(DriverPanelAction.DismissReject) },
        )
    }
    if (state.isConfirmingFinish) {
        val passengers = panel.confirmed.size
        ConfirmDialog(
            title = stringResource(R.string.driver_panel_finish_title),
            message = if (passengers == 0) {
                stringResource(R.string.driver_panel_finish_none)
            } else {
                pluralStringResource(R.plurals.driver_panel_finish_message, passengers, passengers)
            },
            confirm = stringResource(R.string.driver_panel_finish_confirm),
            dismiss = stringResource(R.string.driver_panel_dialog_cancel),
            onConfirm = { onAction(DriverPanelAction.ConfirmFinish) },
            onDismiss = { onAction(DriverPanelAction.DismissFinish) },
            iconRes = R.drawable.ic_check,
            iconAtStart = true,
        )
    }
    if (state.isConfirmingCancel) {
        ConfirmDialog(
            title = stringResource(R.string.driver_panel_cancel_title),
            message = stringResource(R.string.driver_panel_cancel_message),
            confirm = stringResource(R.string.driver_panel_cancel_trip),
            dismiss = stringResource(R.string.driver_panel_cancel_back),
            onConfirm = { onAction(DriverPanelAction.ConfirmCancel) },
            onDismiss = { onAction(DriverPanelAction.DismissCancel) },
        )
    }
}

/**
 * C5: what the driver needs to decide: who asks, that the account is verified, the rating and
 * where the passenger gets on or off. The model only has the name and the rating of the
 * passenger, so the career and the number of trips of the Figma are not shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequestProfileSheet(
    request: DriverRequest,
    trip: Trip,
    canAnswer: Boolean,
    isBusy: Boolean,
    onAction: (DriverPanelAction) -> Unit,
) {
    val passenger = request.reservation.passenger
    val id = request.reservation.id.value
    val toCampus = trip.route.goesToCampus
    ModalBottomSheet(
        onDismissRequest = { onAction(DriverPanelAction.CloseProfile) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(start = Dimens.SpaceXl, end = Dimens.SpaceXl, bottom = Dimens.SpaceXl),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceL), verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(displayName = passenger.displayName, size = 64.dp)
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                    Text(
                        text = passenger.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    StatusChip(
                        text = stringResource(R.string.detail_verified),
                        tone = StatusTone.SUCCESS,
                        iconRes = R.drawable.ic_shield_check,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                ProfileStat(
                    value = passenger.rating?.let(::formatRating) ?: stringResource(R.string.driver_panel_profile_no_rating),
                    label = stringResource(R.string.driver_panel_profile_rating),
                    modifier = Modifier.weight(1f),
                )
                ProfileStat(
                    value = "1",
                    label = stringResource(R.string.driver_panel_profile_seats),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
                Icon(
                    painter = painterResource(R.drawable.ic_map_pin),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = stringResource(
                            if (toCampus) R.string.driver_panel_profile_pickup else R.string.driver_panel_profile_dropoff,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            if (toCampus) R.string.driver_panel_profile_pickup_value else R.string.driver_panel_profile_dropoff_value,
                            trip.route.destinationNeighborhood,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            if (canAnswer) {
                Text(
                    text = stringResource(R.string.driver_panel_profile_phone_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                )
                AnswerButtons(
                    passengerName = passenger.displayName,
                    isAnswering = false,
                    enabled = !isBusy,
                    onAccept = { onAction(DriverPanelAction.Accept(id)) },
                    onReject = { onAction(DriverPanelAction.AskReject(id)) },
                )
            }
        }
    }
}

@Composable
private fun ProfileStat(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.SpaceM),
        ) {
            Text(text = value, style = MaterialTheme.typography.titleMedium)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
