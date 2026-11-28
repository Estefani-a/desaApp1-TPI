package com.example.uniride.presentation.passenger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.Reservation
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationRejection
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.usecase.reservation.MyTrip
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.TripCard
import com.example.uniride.presentation.feed.FeedRoute
import com.example.uniride.presentation.reservations.components.RejectionNotice
import com.example.uniride.presentation.reservations.components.ReservationStatusRow
import com.example.uniride.presentation.reservations.passengerMessageRes
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import java.time.Instant

/**
 * B1 Inicio del pasajero: the feed ([FeedRoute], RF03) with the active trip on top when there is
 * one (RF04, B4/B5/B7). Each part keeps its own ViewModel: this one only adds the active trip.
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

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PassengerHomeEffect.NavigateToMyTrip -> onOpenMyTrip(effect.tripId)
                is PassengerHomeEffect.ShowMessage -> appSnackbar?.show(resources.getString(effect.messageRes))
            }
        }
    }

    FeedRoute(
        onOpenTrip = onOpenTrip,
        modifier = modifier,
        activeTrip = if (state.content is ContentState.Success) {
            { PassengerHomeScreen(state = state, onAction = viewModel::onAction) }
        } else {
            null
        },
    )
}

/**
 * Active trip of the passenger, on top of the feed (B4/B5/B7): the status of the request (or
 * the notice that the driver cancelled the trip) and the card of the trip. Only drawn with a
 * trip: without one (loading, empty or a failed refresh) the start is just the feed, which
 * shows its own loading, empty, error and offline states.
 */
@Composable
fun PassengerHomeScreen(
    state: PassengerHomeUiState,
    onAction: (PassengerHomeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = (state.content as? ContentState.Success)?.data ?: return
    val myTrip = content.myTrip
    Column(
        modifier = modifier.padding(horizontal = Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        myTrip.rejection?.let { rejection ->
            RejectionNotice(
                messageRes = rejection.passengerMessageRes(),
                onDismiss = { onAction(PassengerHomeAction.DismissRejection) },
            )
        }
        Text(
            text = stringResource(
                if (myTrip.isCancelledByDriver) R.string.passenger_home_cancelled_title else R.string.passenger_home_next_trip,
            ),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        if (myTrip.isCancelledByDriver) {
            Text(
                text = stringResource(R.string.passenger_home_cancelled_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            ReservationStatusRow(status = myTrip.reservation.status, isPendingSync = myTrip.isPendingSync)
        }
        TripCard(
            trip = myTrip.trip,
            campusName = content.campusName,
            onClick = { onAction(PassengerHomeAction.OpenMyTrip) },
        )
    }
}

private val previewMyTrip = MyTrip(
    trip = PreviewData.trip,
    reservation = Reservation(
        id = ReservationId("res-1"),
        tripId = PreviewData.trip.id,
        passenger = Participant(UserId("passenger-1"), "Martín G.", 4.5, phone = null),
        status = ReservationStatus.ACEPTADA,
        reservedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
        updatedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
    ),
    isPendingSync = false,
    rejection = null,
)

@Preview(showBackground = true)
@Composable
private fun PassengerHomeTripPreview() {
    UniRideTheme {
        PassengerHomeScreen(
            state = PassengerHomeUiState(
                content = ContentState.Success(PassengerHomeContent(previewMyTrip, "Sede Monserrat")),
            ),
            onAction = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PassengerHomeRejectionPreview() {
    val myTrip = previewMyTrip.copy(isPendingSync = true, rejection = ReservationRejection.TRIP_ALREADY_DEPARTED)
    UniRideTheme {
        PassengerHomeScreen(
            state = PassengerHomeUiState(
                content = ContentState.Success(PassengerHomeContent(myTrip, campusName = null)),
                isOffline = true,
            ),
            onAction = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PassengerHomeCancelledByDriverPreview() {
    val myTrip = previewMyTrip.copy(
        trip = PreviewData.trip.copy(status = TripStatus.CANCELADO),
        reservation = previewMyTrip.reservation.copy(status = ReservationStatus.CANCELADA),
    )
    UniRideTheme {
        PassengerHomeScreen(
            state = PassengerHomeUiState(
                content = ContentState.Success(PassengerHomeContent(myTrip, "Sede Monserrat")),
            ),
            onAction = {},
        )
    }
}
