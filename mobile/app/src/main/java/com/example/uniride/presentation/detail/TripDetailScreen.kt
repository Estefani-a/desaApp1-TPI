package com.example.uniride.presentation.detail

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.Reservation
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationRejection
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.domain.validation.SeatRequestDecision
import com.example.uniride.presentation.common.BusinessZone
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ContentStateHost
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.UniRideTopBar
import com.example.uniride.presentation.common.formatMoney
import com.example.uniride.presentation.common.labelRes
import com.example.uniride.presentation.common.tone
import com.example.uniride.presentation.reservations.components.RejectionNotice
import com.example.uniride.presentation.reservations.components.ReservationStatusRow
import com.example.uniride.presentation.reservations.messageRes
import com.example.uniride.presentation.reservations.passengerMessageRes
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import java.time.Instant
import java.time.LocalDate

/**
 * Gets the [TripDetailViewModel] and turns its effects into navigation. [titleRes] tells B3
 * ("Detalle del viaje") from B6 ("Mi viaje"): same data, same actions.
 */
@Composable
fun TripDetailRoute(
    @StringRes titleRes: Int,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onOpenDriverPanel: (tripId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TripDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                TripDetailEffect.NavigateToHome -> onGoHome()
                is TripDetailEffect.NavigateToDriverPanel -> onOpenDriverPanel(effect.tripId)
                is TripDetailEffect.ShowMessage -> {
                    val message = resources.getString(effect.messageRes)
                    // The local host, so the message sits above the bottom bar (B3b)
                    snackbarHostState.showSnackbar(message)
                }
            }
        }
    }

    TripDetailScreen(
        state = state,
        titleRes = titleRes,
        onAction = viewModel::onAction,
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * B3 Detalle del viaje / B6 Mi viaje (RF04), as the guide: the dark card of the route, the driver,
 * the vehicle with the plate hidden, the free seats and the contribution, and a bottom bar with
 * the price and the main action. The plate and the phone only show up when the server sends them
 * (accepted reservation, RNF07). The action depends on who looks: the driver goes to the requests
 * (C4), a passenger asks for a seat (B3a) or cancels; when it is not allowed the screen says why.
 * Offline it keeps the saved trip under the banner (12.1) and a request waits as "Pendiente de
 * envío" (B3b).
 */
@Composable
fun TripDetailScreen(
    state: TripDetailUiState,
    @StringRes titleRes: Int,
    onAction: (TripDetailAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val detail = (state.content as? ContentState.Success)?.data
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            UniRideTopBar(title = stringResource(titleRes), onBack = onBack, windowInsets = WindowInsets(0))
        },
        bottomBar = {
            if (detail != null) BottomBar(detail = detail, isSubmitting = state.isSubmitting, onAction = onAction)
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.isOffline) {
                OfflineBanner(lastUpdatedAt = null)
            }
            ContentStateHost(
                state = state.content,
                onRetry = { onAction(TripDetailAction.Refresh) },
                modifier = Modifier.weight(1f),
            ) { loaded ->
                TripDetailContent(
                    detail = loaded,
                    campusName = state.campusNames[loaded.trip.campus],
                    onAction = onAction,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (state.isConfirmingRequest && detail != null) {
        ConfirmRequestDialog(detail = detail, onAction = onAction)
    }
    if (state.isNoSeatsConflict) {
        NoSeatsDialog(onAction = onAction)
    }
    if (state.isConfirmingCancel) {
        AlertDialog(
            onDismissRequest = { onAction(TripDetailAction.DismissCancel) },
            title = { Text(stringResource(R.string.detail_cancel_confirm_title)) },
            text = { Text(stringResource(R.string.detail_cancel_confirm_message)) },
            confirmButton = {
                TextButton(onClick = { onAction(TripDetailAction.ConfirmCancel) }) {
                    Text(stringResource(R.string.detail_cancel_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(TripDetailAction.DismissCancel) }) {
                    Text(stringResource(R.string.detail_cancel_keep))
                }
            },
        )
    }
}

/** B3a: the driver answers the request; the contribution is agreed with them, not paid in the app. */
@Composable
internal fun ConfirmRequestDialog(detail: TripDetail, onAction: (TripDetailAction) -> Unit) {
    val trip = detail.trip
    AlertDialog(
        onDismissRequest = { onAction(TripDetailAction.DismissRequest) },
        title = { Text(stringResource(R.string.detail_request_confirm_title)) },
        text = {
            Text(
                stringResource(
                    R.string.detail_request_confirm_message,
                    firstNameOf(trip.driver.displayName),
                    formatMoney(trip.contributionPerSeat),
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = { onAction(TripDetailAction.ConfirmRequest) }) {
                Text(stringResource(R.string.detail_request_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(TripDetailAction.DismissRequest) }) {
                Text(stringResource(R.string.detail_request_cancel))
            }
        },
    )
}

/** B3c: the last seat was taken before the request arrived. The only way out is the Home. */
@Composable
internal fun NoSeatsDialog(onAction: (TripDetailAction) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAction(TripDetailAction.ViewOtherTrips) },
        icon = { Icon(painter = painterResource(R.drawable.ic_error_outline), contentDescription = null) },
        title = { Text(stringResource(R.string.detail_no_seats_title)) },
        text = { Text(stringResource(R.string.detail_no_seats_message)) },
        confirmButton = {
            TextButton(onClick = { onAction(TripDetailAction.ViewOtherTrips) }) {
                Text(stringResource(R.string.detail_no_seats_action))
            }
        },
    )
}

@Composable
private fun TripDetailContent(
    detail: TripDetail,
    campusName: String?,
    onAction: (TripDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trip = detail.trip
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // The "no seats" rejection has its own dialog (B3c); the others are told here
        detail.rejection?.takeIf { it != ReservationRejection.NO_SEATS }?.let { rejection ->
            RejectionNotice(
                messageRes = rejection.passengerMessageRes(),
                onDismiss = { onAction(TripDetailAction.DismissRejection) },
            )
        }
        if (trip.status != TripStatus.ABIERTO) {
            StatusChip(text = stringResource(trip.status.labelRes), tone = trip.status.tone)
        }
        RouteCard(trip = trip, campusName = campusName, today = LocalDate.now(BusinessZone))
        DriverCard(driver = trip.driver)
        VehicleCard(vehicle = trip.vehicle)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM), modifier = Modifier.height(IntrinsicSize.Max)) {
            StatCard(
                iconRes = R.drawable.ic_users,
                label = stringResource(R.string.detail_seats_label),
                value = trip.availableSeats.toString(),
                unit = stringResource(R.string.detail_seats_of, trip.totalSeats),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            val hasContribution = trip.contributionPerSeat > 0
            StatCard(
                iconRes = R.drawable.ic_wallet,
                label = stringResource(R.string.detail_contribution_label),
                value = if (hasContribution) formatMoney(trip.contributionPerSeat) else stringResource(R.string.trip_card_contribution_free),
                unit = if (hasContribution) stringResource(R.string.detail_contribution_each) else "",
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        InlineFeedbackBanner(message = stringResource(R.string.detail_contribution_note), isError = false)
        detail.myReservation?.let { mine ->
            Text(
                text = stringResource(R.string.detail_my_reservation),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(top = Dimens.SpaceS)
                    .semantics { heading() },
            )
            ReservationStatusRow(status = mine.status, isPendingSync = detail.isPendingSync)
        }
    }
}

/**
 * Bottom bar of the guide (RNF01): the price on the left and the action on the right. "Ver
 * solicitudes" for the driver, "Pendiente de envío" (disabled) for a request that has not left the
 * phone, "Cancelar reserva" for a passenger with an active reservation, "Solicitar asiento" when
 * allowed; otherwise the reason.
 */
@Composable
private fun BottomBar(detail: TripDetail, isSubmitting: Boolean, onAction: (TripDetailAction) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RectangleShape,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = Dimens.SpaceL, top = Dimens.SpaceM, bottom = Dimens.SpaceM),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PriceBlock(contributionPerSeat = detail.trip.contributionPerSeat)
            Box(modifier = Modifier.weight(1f)) {
                MainAction(detail = detail, isSubmitting = isSubmitting, onAction = onAction)
            }
        }
    }
}

@Composable
private fun MainAction(detail: TripDetail, isSubmitting: Boolean, onAction: (TripDetailAction) -> Unit) {
    val isWaitingToSend = detail.isPendingSync && detail.myReservation?.status == ReservationStatus.PENDIENTE
    when {
        detail.isDriver -> PrimaryButton(
            text = stringResource(R.string.detail_open_driver_panel),
            onClick = { onAction(TripDetailAction.OpenDriverPanel) },
        )

        isWaitingToSend -> PrimaryButton(
            text = stringResource(R.string.detail_request_pending),
            onClick = {},
            enabled = false,
        )

        detail.canCancel -> SecondaryButton(
            text = stringResource(R.string.detail_cancel_reservation),
            onClick = { onAction(TripDetailAction.AskCancel) },
            enabled = !isSubmitting,
        )

        detail.seatRequest == SeatRequestDecision.ALLOWED -> PrimaryButton(
            text = stringResource(R.string.detail_request_seat),
            onClick = { onAction(TripDetailAction.RequestSeat) },
            isLoading = isSubmitting,
        )

        else -> detail.seatRequest.messageRes?.let { reason ->
            // A started trip with an accepted reservation has nothing to say here
            if (detail.myReservation?.isActive != true) {
                Text(
                    text = stringResource(reason),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private val previewReservation = Reservation(
    id = ReservationId("res-1"),
    tripId = PreviewData.trip.id,
    passenger = Participant(UserId("passenger-1"), "Martín G.", 4.5, phone = null),
    status = ReservationStatus.PENDIENTE,
    reservedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
    updatedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
)

private val previewCampusNames = mapOf(CampusCode("MONSERRAT") to "Sede Monserrat")

private fun previewDetail(
    myReservation: Reservation? = null,
    seatRequest: SeatRequestDecision = SeatRequestDecision.ALLOWED,
    rejection: ReservationRejection? = null,
    isPendingSync: Boolean = false,
    trip: com.example.uniride.domain.model.Trip = PreviewData.trip,
) = TripDetail(
    trip = trip,
    myReservation = myReservation,
    isDriver = false,
    seatRequest = seatRequest,
    hasStarted = false,
    isPendingSync = isPendingSync,
    rejection = rejection,
)

@Preview(showBackground = true)
@Composable
private fun TripDetailRequestPreview() {
    UniRideTheme {
        TripDetailScreen(
            state = TripDetailUiState(content = ContentState.Success(previewDetail()), campusNames = previewCampusNames),
            titleRes = R.string.detail_title,
            onAction = {},
            onBack = {},
        )
    }
}

/** B3a. */
@Preview(showBackground = true)
@Composable
private fun TripDetailConfirmRequestPreview() {
    UniRideTheme {
        TripDetailScreen(
            state = TripDetailUiState(
                content = ContentState.Success(previewDetail()),
                isConfirmingRequest = true,
                campusNames = previewCampusNames,
            ),
            titleRes = R.string.detail_title,
            onAction = {},
            onBack = {},
        )
    }
}

/** B3b. */
@Preview(showBackground = true)
@Composable
private fun TripDetailPendingOfflinePreview() {
    UniRideTheme {
        TripDetailScreen(
            state = TripDetailUiState(
                content = ContentState.Success(
                    previewDetail(
                        myReservation = previewReservation,
                        seatRequest = SeatRequestDecision.ALREADY_RESERVED,
                        isPendingSync = true,
                    ),
                ),
                isOffline = true,
                campusNames = previewCampusNames,
            ),
            titleRes = R.string.detail_title,
            onAction = {},
            onBack = {},
        )
    }
}

/** B3c. */
@Preview(showBackground = true)
@Composable
private fun TripDetailNoSeatsPreview() {
    UniRideTheme {
        TripDetailScreen(
            state = TripDetailUiState(
                content = ContentState.Success(previewDetail()),
                isNoSeatsConflict = true,
                campusNames = previewCampusNames,
            ),
            titleRes = R.string.detail_title,
            onAction = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TripDetailAcceptedWithRejectionPreview() {
    val accepted = previewReservation.copy(status = ReservationStatus.ACEPTADA)
    val trip = PreviewData.trip.copy(
        vehicle = PreviewData.trip.vehicle.copy(plate = "AB123CD"),
        driver = PreviewData.trip.driver.copy(phone = "+5491155550000"),
    )
    UniRideTheme {
        TripDetailScreen(
            state = TripDetailUiState(
                content = ContentState.Success(
                    previewDetail(
                        myReservation = accepted,
                        seatRequest = SeatRequestDecision.ALREADY_RESERVED,
                        rejection = ReservationRejection.TRIP_ALREADY_DEPARTED,
                        trip = trip,
                    ),
                ),
                campusNames = previewCampusNames,
            ),
            titleRes = R.string.my_trip_title,
            onAction = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TripDetailLoadingPreview() {
    UniRideTheme {
        TripDetailScreen(state = TripDetailUiState(), titleRes = R.string.detail_title, onAction = {}, onBack = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun TripDetailNotFoundPreview() {
    UniRideTheme {
        TripDetailScreen(
            state = TripDetailUiState(content = ContentState.Error(R.string.detail_not_found, canRetry = false)),
            titleRes = R.string.detail_title,
            onAction = {},
            onBack = {},
        )
    }
}
