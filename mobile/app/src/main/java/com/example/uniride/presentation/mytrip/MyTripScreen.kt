package com.example.uniride.presentation.mytrip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.PassengerTripStage
import com.example.uniride.domain.model.Reservation
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationRejection
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.model.TripVehicle
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.domain.validation.SeatRequestDecision
import com.example.uniride.presentation.common.ContactButton
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ContentStateHost
import com.example.uniride.presentation.common.DriverCard
import com.example.uniride.presentation.common.InfoCard
import com.example.uniride.presentation.common.InitialsAvatar
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PendingSyncChip
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.RejectionNotice
import com.example.uniride.presentation.common.RouteCard
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.TripProgressStepper
import com.example.uniride.presentation.common.UniRideTopBar
import com.example.uniride.presentation.common.VehicleCard
import com.example.uniride.presentation.common.chipRes
import com.example.uniride.presentation.common.chipTone
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.firstNameOf
import com.example.uniride.presentation.common.formatMoney
import com.example.uniride.presentation.common.formatPhone
import com.example.uniride.presentation.common.formatRating
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.common.openDialer
import com.example.uniride.presentation.common.openWhatsApp
import com.example.uniride.presentation.common.step
import com.example.uniride.presentation.reservations.passengerMessageRes
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors
import java.time.Instant

/**
 * Gets the [MyTripViewModel] and turns its effects into navigation, the dialer and WhatsApp.
 * The "Cancelaste tu reserva" message goes through the snackbar of the app, because the screen
 * is gone when it shows (B8 → B1).
 */
@Composable
fun MyTripRoute(
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MyTripViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val appSnackbar = LocalAppSnackbar.current
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is MyTripEffect.NavigateToHome -> {
                    effect.messageRes?.let { appSnackbar?.show(resources.getString(it)) }
                    onGoHome()
                }
                is MyTripEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                is MyTripEffect.Dial -> if (!context.openDialer(effect.phone)) {
                    snackbarHostState.showSnackbar(resources.getString(R.string.passenger_home_no_app))
                }
                is MyTripEffect.OpenWhatsApp -> if (!context.openWhatsApp(effect.phone)) {
                    snackbarHostState.showSnackbar(resources.getString(R.string.passenger_home_no_app))
                }
            }
        }
    }

    MyTripScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * B6 Mi viaje as the guide: the status chip and the day, the stepper, the dark card of the route,
 * the vehicle with the plate, the driver with the call and WhatsApp buttons, the contribution and
 * "Cancelar reserva". The plate and the contact only show up with an accepted reservation (RNF07).
 * Without connection (B6a) the same data is shown under the banner. When the reservation was
 * rejected or cancelled, or the driver cancelled the trip, a notice replaces the stepper.
 */
@Composable
fun MyTripScreen(
    state: MyTripUiState,
    onAction: (MyTripAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val content = (state.content as? ContentState.Success)?.data
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            UniRideTopBar(title = stringResource(R.string.my_trip_title), onBack = onBack, windowInsets = WindowInsets(0))
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.isOffline) {
                OfflineBanner(lastUpdatedAt = null, message = stringResource(R.string.my_trip_offline_message))
            }
            ContentStateHost(
                state = state.content,
                onRetry = { onAction(MyTripAction.Refresh) },
                modifier = Modifier.weight(1f),
            ) { loaded ->
                MyTripBody(
                    content = loaded,
                    isCancelling = state.isCancelling,
                    onAction = onAction,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (state.isConfirmingCancel && content != null) {
        CancelDialog(content = content, onAction = onAction)
    }
}

@Composable
private fun MyTripBody(
    content: MyTripContent,
    isCancelling: Boolean,
    onAction: (MyTripAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = content.detail
    val trip = content.trip
    val stage = content.stage
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The "no seats" rejection is already the notice of the rejected request; the others are told here
        detail.rejection?.takeIf { it != ReservationRejection.NO_SEATS }?.let { rejection ->
            RejectionNotice(
                messageRes = rejection.passengerMessageRes(),
                onDismiss = { onAction(MyTripAction.DismissRejection) },
            )
        }
        StatusLine(content)
        stage.step?.let { TripProgressStepper(current = it) }
        EndedNotice(stage = stage)
        RouteCard(trip = trip, campusName = content.campusName, today = content.today)
        VehicleCard(vehicle = trip.vehicle)
        if (content.isAccepted) {
            ContactCard(driver = trip.driver, phone = content.contactPhone, onAction = onAction)
        } else {
            DriverCard(driver = trip.driver)
        }
        if (!stage.isEnded && trip.contributionPerSeat > 0) {
            InlineFeedbackBanner(
                message = stringResource(R.string.my_trip_contribution_note, formatMoney(trip.contributionPerSeat)),
                isError = false,
                iconRes = R.drawable.ic_wallet,
            )
        }
        when {
            stage.isEnded -> PrimaryButton(
                text = stringResource(R.string.passenger_home_find_other),
                onClick = { onAction(MyTripAction.FindOtherTrips) },
            )
            detail.canCancel -> TextButton(
                onClick = { onAction(MyTripAction.AskCancel) },
                enabled = !isCancelling,
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget),
            ) {
                Text(
                    text = stringResource(
                        if (stage == PassengerTripStage.PENDING) R.string.passenger_home_cancel_confirm else R.string.detail_cancel_reservation,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** Chip of the state on the left and "Hoy · 22:15" on the right, as the top of B6. */
@Composable
private fun StatusLine(content: MyTripContent) {
    val schedule = content.trip.schedule
    val stage = content.stage
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS), verticalAlignment = Alignment.CenterVertically) {
            val chipRes = stage.chipRes
            val tone = stage.chipTone
            if (chipRes != null && tone != null) {
                StatusChip(text = stringResource(chipRes), tone = tone)
            }
            if (content.detail.isPendingSync) {
                PendingSyncChip()
            }
        }
        Text(
            text = stringResource(
                R.string.my_trips_when,
                dateLabel(schedule.departureDate, content.today),
                formatTime(schedule.departureTime),
            ),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** What happened when the trip is over for the passenger, in the style of the info box of the guide. */
@Composable
private fun EndedNotice(stage: PassengerTripStage) {
    val (title, message) = when (stage) {
        PassengerTripStage.REJECTED -> R.string.passenger_home_rejected_title to R.string.my_trip_rejected_message
        PassengerTripStage.CANCELLED -> R.string.my_trip_cancelled_title to R.string.my_trip_cancelled_message
        PassengerTripStage.TRIP_CANCELLED -> R.string.passenger_home_cancelled_card_title to R.string.passenger_home_cancelled_message
        else -> return
    }
    InlineFeedbackBanner(
        title = stringResource(title),
        message = stringResource(message),
        isError = stage != PassengerTripStage.CANCELLED,
    )
}

/**
 * The driver with the call and the WhatsApp buttons (RNF07: only with an accepted reservation, so
 * [phone] is `null` until then and the buttons are not drawn). Both open another app; there is no
 * chat inside UniRide.
 */
@Composable
private fun ContactCard(
    driver: Participant,
    phone: String?,
    onAction: (MyTripAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    InfoCard(modifier) {
        Row(
            modifier = Modifier.padding(Dimens.SpaceL),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InitialsAvatar(displayName = driver.displayName, size = 48.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = driver.displayName, style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.detail_driver_role),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (driver.rating != null) {
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_star),
                            contentDescription = stringResource(R.string.trip_card_rating_description),
                            tint = MaterialTheme.extendedColors.rating,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(text = formatRating(driver.rating), style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (phone != null) {
                    Text(
                        text = formatPhone(phone),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (phone != null) {
                val name = firstNameOf(driver.displayName).orEmpty()
                ContactButton(
                    iconRes = R.drawable.ic_phone,
                    description = stringResource(R.string.passenger_home_call, name),
                    onClick = { onAction(MyTripAction.CallDriver) },
                )
                ContactButton(
                    iconRes = R.drawable.ic_message,
                    description = stringResource(R.string.passenger_home_whatsapp, name),
                    onClick = { onAction(MyTripAction.MessageDriver) },
                )
            }
        }
    }
}

/**
 * B8 from B6: "¿Cancelar tu reserva?". A request that was not answered yet (B4) says it with the
 * words of the Inicio: "¿Cancelar tu solicitud?".
 */
@Composable
private fun CancelDialog(content: MyTripContent, onAction: (MyTripAction) -> Unit) {
    val isRequest = content.stage == PassengerTripStage.PENDING
    AlertDialog(
        onDismissRequest = { onAction(MyTripAction.DismissCancel) },
        title = {
            Text(stringResource(if (isRequest) R.string.passenger_home_cancel_title else R.string.my_trip_cancel_title))
        },
        text = {
            Text(
                if (isRequest) {
                    stringResource(R.string.passenger_home_cancel_message, firstNameOf(content.trip.driver.displayName).orEmpty())
                } else {
                    stringResource(R.string.my_trip_cancel_message)
                },
            )
        },
        dismissButton = {
            TextButton(onClick = { onAction(MyTripAction.DismissCancel) }) {
                Text(stringResource(R.string.passenger_home_cancel_back))
            }
        },
        confirmButton = {
            TextButton(onClick = { onAction(MyTripAction.ConfirmCancel) }) {
                Text(
                    stringResource(if (isRequest) R.string.passenger_home_cancel_confirm else R.string.my_trip_cancel_confirm),
                )
            }
        },
    )
}

private val previewDriver = Participant(UserId("driver-1"), "Martina González", 4.8, phone = "+5491155550001")

private val previewTrip: Trip = PreviewData.trip.copy(
    driver = previewDriver,
    vehicle = TripVehicle(model = "VW Gol Trend", color = "Gris plata", plate = "AB123CD"),
    contributionPerSeat = 2500,
)

private fun previewReservation(status: ReservationStatus) = Reservation(
    id = ReservationId("res-1"),
    tripId = previewTrip.id,
    passenger = Participant(UserId("passenger-1"), "Nicolás B.", 4.5, phone = null),
    status = status,
    reservedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
    updatedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
)

private fun previewState(
    status: ReservationStatus?,
    tripStatus: TripStatus = TripStatus.ABIERTO,
    hasStarted: Boolean = false,
    isPendingSync: Boolean = false,
    isOffline: Boolean = false,
    isConfirmingCancel: Boolean = false,
    rejection: ReservationRejection? = null,
) = previewDetail(status, tripStatus, hasStarted, isPendingSync, rejection).let { detail ->
    MyTripUiState(
        content = ContentState.Success(
            MyTripContent(
                detail = detail,
                stage = detail.stage,
                isAccepted = detail.isAccepted,
                contactPhone = detail.contactPhone,
                campusName = "Sede Monserrat",
                today = previewTrip.schedule.departureDate,
            ),
        ),
        isOffline = isOffline,
        isConfirmingCancel = isConfirmingCancel,
    )
}

private fun previewDetail(
    status: ReservationStatus?,
    tripStatus: TripStatus,
    hasStarted: Boolean,
    isPendingSync: Boolean,
    rejection: ReservationRejection?,
) = TripDetail(
    trip = previewTrip.copy(status = tripStatus).visibleTo(status),
    myReservation = status?.let(::previewReservation),
    isDriver = false,
    seatRequest = SeatRequestDecision.ALREADY_RESERVED,
    hasStarted = hasStarted,
    isPendingSync = isPendingSync,
    rejection = rejection,
)

@Composable
private fun PreviewScreen(state: MyTripUiState) {
    UniRideTheme { MyTripScreen(state = state, onAction = {}, onBack = {}) }
}

/** B6. */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun MyTripConfirmedPreview() = PreviewScreen(previewState(ReservationStatus.ACEPTADA))

/** B6a. */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun MyTripOfflinePreview() = PreviewScreen(previewState(ReservationStatus.ACEPTADA, isOffline = true))

/** B8 from B6. */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun MyTripCancelDialogPreview() =
    PreviewScreen(previewState(ReservationStatus.ACEPTADA, isConfirmingCancel = true))

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun MyTripPendingPreview() = PreviewScreen(previewState(ReservationStatus.PENDIENTE, isPendingSync = true))

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun MyTripRejectedPreview() = PreviewScreen(previewState(ReservationStatus.RECHAZADA))

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun MyTripTripCancelledPreview() =
    PreviewScreen(previewState(ReservationStatus.PENDIENTE, tripStatus = TripStatus.CANCELADO))

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun MyTripLoadingPreview() = PreviewScreen(MyTripUiState())
