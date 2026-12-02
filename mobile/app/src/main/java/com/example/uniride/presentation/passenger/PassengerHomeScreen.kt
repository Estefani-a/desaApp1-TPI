package com.example.uniride.presentation.passenger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.example.uniride.domain.usecase.reservation.MyTrip
import com.example.uniride.presentation.common.BusinessZone
import com.example.uniride.presentation.common.ConfirmDialog
import com.example.uniride.presentation.common.ContactButton
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.InitialsAvatar
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.PendingSyncChip
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.RejectionNotice
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.TripProgressStepper
import com.example.uniride.presentation.common.chipRes
import com.example.uniride.presentation.common.chipTone
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.formatPlate
import com.example.uniride.presentation.common.firstNameOf
import com.example.uniride.presentation.common.formatMoney
import com.example.uniride.presentation.common.formatRating
import com.example.uniride.presentation.common.formatShortDate
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.common.openDialer
import com.example.uniride.presentation.common.openWhatsApp
import com.example.uniride.presentation.feed.ActiveTripSlot
import com.example.uniride.presentation.feed.FeedRoute
import com.example.uniride.presentation.common.passengerMessageRes
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors
import java.time.Instant
import java.time.LocalDate

/**
 * B1 Inicio del pasajero: the feed ([FeedRoute], RF03) with the active trip above the list when
 * there is one (RF04, B4/B5/B7). Each part keeps its own ViewModel: this one only adds the card
 * of the active trip, the dialog to cancel the request (B8) and the call / WhatsApp of the driver.
 * Embedding the feed of `feed` here is deliberate composition between features: B1 is one screen
 * made of both. Everything else shared lives in `presentation/common`.
 */
@Composable
fun PassengerHomeRoute(
    onOpenMyTrip: (tripId: String) -> Unit,
    onOpenTrip: (tripId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PassengerHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appSnackbar = LocalAppSnackbar.current
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PassengerHomeEffect.NavigateToMyTrip -> onOpenMyTrip(effect.tripId)
                is PassengerHomeEffect.ShowMessage -> appSnackbar?.show(resources.getString(effect.messageRes))
                is PassengerHomeEffect.Dial -> if (!context.openDialer(effect.phone)) {
                    appSnackbar?.show(resources.getString(R.string.passenger_home_no_app))
                }
                is PassengerHomeEffect.OpenWhatsApp -> if (!context.openWhatsApp(effect.phone)) {
                    appSnackbar?.show(resources.getString(R.string.passenger_home_no_app))
                }
            }
        }
    }

    val content = (state.content as? ContentState.Success)?.data
    FeedRoute(
        onOpenTrip = onOpenTrip,
        modifier = modifier,
        activeTrip = content?.let { activeTripSlot(it, state.isCancelling, viewModel::onAction) },
        onRefresh = { viewModel.onAction(PassengerHomeAction.Refresh) },
    )
    if (state.isConfirmingCancel && content != null) {
        CancelRequestDialog(
            driverName = content.myTrip.trip.driver.displayName,
            onAction = viewModel::onAction,
        )
    }
}

/**
 * What [com.example.uniride.presentation.feed.FeedScreen] shows above its list for the active
 * trip: the title ("Tu viaje de hoy"), the card and the heading of the other trips ("Mientras
 * tanto, otros viajes" or, when the trip is over for the passenger, "Otros viajes compatibles").
 */
fun activeTripSlot(
    content: PassengerHomeContent,
    isCancelling: Boolean,
    onAction: (PassengerHomeAction) -> Unit,
): ActiveTripSlot = ActiveTripSlot(
    titleRes = if (content.myTrip.trip.schedule.departureDate == content.today) {
        R.string.passenger_home_today_trip
    } else {
        R.string.passenger_home_next_trip
    },
    otherTripsTitleRes = if (content.stage.isEnded) R.string.feed_other_trips else R.string.feed_meanwhile,
    items = {
        activeTripItems(content, isCancelling, onAction)
    },
)

private fun LazyListScope.activeTripItems(
    content: PassengerHomeContent,
    isCancelling: Boolean,
    onAction: (PassengerHomeAction) -> Unit,
) {
    val rejection = content.myTrip.rejection
    if (rejection != null) {
        item(key = "rejection-notice") {
            RejectionNotice(
                messageRes = rejection.passengerMessageRes(),
                onDismiss = { onAction(PassengerHomeAction.DismissRejection) },
            )
        }
    }
    item(key = "active-trip") {
        ActiveTripCard(content = content, isCancelling = isCancelling, onAction = onAction)
    }
}

/**
 * Card of the active trip, as B4 (pending), B5 (confirmed) and B7 (rejected) of the Figma, with
 * the same layout for the trip the driver cancelled. The phone of the driver is only on the trip
 * once the seat is confirmed (RNF07), so the call buttons only show then.
 */
@Composable
fun ActiveTripCard(
    content: PassengerHomeContent,
    onAction: (PassengerHomeAction) -> Unit,
    modifier: Modifier = Modifier,
    isCancelling: Boolean = false,
) {
    val myTrip = content.myTrip
    val trip = myTrip.trip
    val stage = content.stage
    val departure = formatTime(trip.schedule.departureTime)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.5.dp, if (stage.isEnded) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(Dimens.SpaceL), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            StatusLine(content)
            Text(
                text = when (stage) {
                    PassengerTripStage.REJECTED -> stringResource(R.string.passenger_home_rejected_title)
                    // The trip the driver cancelled; a reservation the passenger cancelled never gets here
                    PassengerTripStage.TRIP_CANCELLED, PassengerTripStage.CANCELLED ->
                        stringResource(R.string.passenger_home_cancelled_card_title)
                    PassengerTripStage.CONFIRMED, PassengerTripStage.IN_TRIP, PassengerTripStage.FINISHED ->
                        if (trip.schedule.departureDate == content.today) {
                            stringResource(R.string.passenger_home_you_have_a_seat, departure)
                        } else {
                            stringResource(
                                R.string.passenger_home_you_have_a_seat_on,
                                formatShortDate(trip.schedule.departureDate),
                                departure,
                            )
                        }
                    PassengerTripStage.PENDING, PassengerTripStage.NONE, PassengerTripStage.FINISHED_UNANSWERED ->
                        stringResource(R.string.passenger_home_waiting_for, firstNameOf(trip.driver.displayName).orEmpty())
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            when (stage) {
                PassengerTripStage.REJECTED -> BodyText(stringResource(R.string.passenger_home_rejected_message, departure))
                PassengerTripStage.TRIP_CANCELLED, PassengerTripStage.CANCELLED ->
                    BodyText(stringResource(R.string.passenger_home_cancelled_message))
                else -> content.step?.let { TripProgressStepper(current = it) }
            }
            if (stage.hasSeat) {
                VehicleRow(trip.vehicle)
                DriverRow(trip = trip, onAction = onAction)
            } else {
                TripSummary(trip = trip, campusName = content.campusName, today = content.today)
            }
            ActiveTripButtons(stage = stage, isCancelling = isCancelling, onAction = onAction)
        }
    }
}

/** The card shows the vehicle and the driver with the contact: the seat is confirmed (B5). */
private val PassengerTripStage.hasSeat: Boolean
    get() = this == PassengerTripStage.CONFIRMED || this == PassengerTripStage.IN_TRIP || this == PassengerTripStage.FINISHED

@Composable
private fun BodyText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * The chip of the status ("Pendiente") with the time or the offline note on the right and, under
 * them, "Pendiente de sincronizar" if the change was not sent: on its own line so the three do
 * not crowd. A request not sent yet says "Guardada", not "Enviada".
 */
@Composable
private fun StatusLine(content: PassengerHomeContent) {
    val myTrip = content.myTrip
    val stage = content.stage
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val chipRes = stage.chipRes
            val tone = stage.chipTone
            if (chipRes != null && tone != null) StatusChip(text = stringResource(chipRes), tone = tone)
            when {
                stage == PassengerTripStage.PENDING -> MutedLabel(
                    stringResource(
                        if (myTrip.isPendingSync) R.string.passenger_home_saved_at else R.string.passenger_home_sent_at,
                        formatTime(myTrip.reservation.reservedAt.atZone(BusinessZone).toLocalTime()),
                    ),
                )
                stage.hasSeat -> Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.extendedColors.success,
                        modifier = Modifier.size(Dimens.IconSmall),
                    )
                    MutedLabel(stringResource(R.string.passenger_home_available_offline))
                }
                else -> MutedLabel(formatTime(myTrip.reservation.updatedAt.atZone(BusinessZone).toLocalTime()))
            }
        }
        if (myTrip.isPendingSync) PendingSyncChip()
    }
}

@Composable
private fun MutedLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
    )
}

/** "22:15  Sede Monserrat → Caballito / Hoy · $2.500 por asiento". */
@Composable
private fun TripSummary(trip: Trip, campusName: String?, today: LocalDate) {
    val campus = campusName ?: trip.campus.value
    val neighborhood = trip.route.destinationNeighborhood
    val (origin, destination) = trip.route.originAndDestination(atCampus = campus, atNeighborhood = neighborhood)
    val day = dateLabel(trip.schedule.departureDate, today)
    val meta = if (trip.contributionPerSeat > 0) {
        stringResource(R.string.passenger_home_trip_meta, day, formatMoney(trip.contributionPerSeat))
    } else {
        stringResource(R.string.feed_date_header, day, stringResource(R.string.trip_card_contribution_free))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = formatTime(trip.schedule.departureTime),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        Column {
            Text(
                text = stringResource(R.string.passenger_home_trip_summary, origin, destination),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(text = meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** B5: the vehicle ("Gol Trend · Gris") and, in a box, the plate that is only visible once the seat is confirmed. */
@Composable
private fun VehicleRow(vehicle: TripVehicle) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.passenger_home_vehicle, vehicle.model, vehicle.color),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        if (vehicle.plate != null) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(
                    text = formatPlate(vehicle.plate),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = Dimens.SpaceM, vertical = Dimens.SpaceXs),
                )
            }
        }
    }
}

/** B5: who drives, with the buttons to call and write by WhatsApp (only with the phone, RNF07). */
@Composable
private fun DriverRow(trip: Trip, onAction: (PassengerHomeAction) -> Unit) {
    val driver = trip.driver
    Row(verticalAlignment = Alignment.CenterVertically) {
        InitialsAvatar(driver.displayName)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(text = driver.displayName, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.passenger_home_driver_role),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (driver.rating != null) {
                    Text(
                        text = stringResource(R.string.common_separator_dot),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_star),
                        contentDescription = stringResource(R.string.trip_card_rating_description),
                        tint = MaterialTheme.extendedColors.rating,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = formatRating(driver.rating),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        if (driver.phone != null) {
            ContactButton(
                iconRes = R.drawable.ic_phone,
                description = stringResource(R.string.passenger_home_call, firstNameOf(driver.displayName).orEmpty()),
                onClick = { onAction(PassengerHomeAction.CallDriver) },
            )
            ContactButton(
                iconRes = R.drawable.ic_message,
                description = stringResource(R.string.passenger_home_whatsapp, firstNameOf(driver.displayName).orEmpty()),
                onClick = { onAction(PassengerHomeAction.MessageDriver) },
            )
        }
    }
}

@Composable
private fun ActiveTripButtons(stage: PassengerTripStage, isCancelling: Boolean, onAction: (PassengerHomeAction) -> Unit) {
    when {
        stage == PassengerTripStage.PENDING || stage == PassengerTripStage.NONE ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                SecondaryButton(
                    text = stringResource(R.string.passenger_home_cancel),
                    onClick = { onAction(PassengerHomeAction.AskCancel) },
                    isLoading = isCancelling,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = stringResource(R.string.passenger_home_view_trip),
                    onClick = { onAction(PassengerHomeAction.OpenMyTrip) },
                    modifier = Modifier.weight(1f),
                )
            }
        stage.hasSeat -> PrimaryButton(
            text = stringResource(R.string.passenger_home_view_my_trip),
            onClick = { onAction(PassengerHomeAction.OpenMyTrip) },
        )
        else -> PrimaryButton(
            text = stringResource(R.string.passenger_home_find_other),
            onClick = { onAction(PassengerHomeAction.DismissEnded) },
        )
    }
}

/** B8 "¿Cancelar tu solicitud?": "Volver" keeps it, "Cancelar solicitud" cancels it. */
@Composable
private fun CancelRequestDialog(driverName: String, onAction: (PassengerHomeAction) -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.passenger_home_cancel_title),
        message = stringResource(R.string.passenger_home_cancel_message, firstNameOf(driverName).orEmpty()),
        confirm = stringResource(R.string.passenger_home_cancel_confirm),
        dismiss = stringResource(R.string.passenger_home_cancel_back),
        onConfirm = { onAction(PassengerHomeAction.ConfirmCancel) },
        onDismiss = { onAction(PassengerHomeAction.DismissCancel) },
    )
}

private val previewMyTrip = MyTrip(
    trip = PreviewData.trip.copy(
        driver = Participant(UserId("driver-1"), "Martina G.", 4.8, phone = "+5491155550000"),
        vehicle = TripVehicle(model = "VW Gol Trend", color = "Gris plata", plate = "AB 123 CD"),
    ),
    reservation = Reservation(
        id = ReservationId("res-1"),
        tripId = PreviewData.trip.id,
        passenger = Participant(UserId("passenger-1"), "Nicolás B.", 4.5, phone = null),
        status = ReservationStatus.PENDIENTE,
        reservedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
        updatedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
    ),
    isPendingSync = false,
    rejection = null,
)

private fun previewContent(myTrip: MyTrip) =
    PassengerHomeContent(myTrip, "Sede Monserrat", today = PreviewData.trip.schedule.departureDate)

@Preview(showBackground = true, name = "B4 pendiente")
@Composable
private fun ActiveTripPendingPreview() {
    UniRideTheme {
        ActiveTripCard(content = previewContent(previewMyTrip), onAction = {}, modifier = Modifier.padding(Dimens.SpaceL))
    }
}

@Preview(showBackground = true, name = "B5 confirmado")
@Composable
private fun ActiveTripConfirmedPreview() {
    val myTrip = previewMyTrip.copy(reservation = previewMyTrip.reservation.copy(status = ReservationStatus.ACEPTADA))
    UniRideTheme {
        ActiveTripCard(
            content = previewContent(myTrip),
            onAction = {},
            modifier = Modifier.padding(Dimens.SpaceL),
        )
    }
}

@Preview(showBackground = true, name = "B7 rechazada")
@Composable
private fun ActiveTripRejectedPreview() {
    val myTrip = previewMyTrip.copy(reservation = previewMyTrip.reservation.copy(status = ReservationStatus.RECHAZADA))
    UniRideTheme {
        ActiveTripCard(content = previewContent(myTrip), onAction = {}, modifier = Modifier.padding(Dimens.SpaceL))
    }
}

@Preview(showBackground = true, name = "Cancelado por el conductor")
@Composable
private fun ActiveTripCancelledPreview() {
    val myTrip = previewMyTrip.copy(
        trip = previewMyTrip.trip.copy(status = TripStatus.CANCELADO),
        reservation = previewMyTrip.reservation.copy(status = ReservationStatus.CANCELADA),
        rejection = ReservationRejection.OTHER,
    )
    UniRideTheme {
        ActiveTripCard(content = previewContent(myTrip), onAction = {}, modifier = Modifier.padding(Dimens.SpaceL))
    }
}
