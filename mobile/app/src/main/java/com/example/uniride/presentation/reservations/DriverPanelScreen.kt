package com.example.uniride.presentation.reservations

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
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
import com.example.uniride.domain.usecase.reservation.DriverPanel
import com.example.uniride.domain.usecase.reservation.DriverRequest
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ContentStateHost
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.UniRideTopBar
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import java.time.Instant

/** The [DriverPanelViewModel] of a trip, created with that trip as its parameter. */
@Composable
fun driverPanelViewModel(tripId: String): DriverPanelViewModel =
    hiltViewModel<DriverPanelViewModel, DriverPanelViewModel.Factory>(key = tripId) { factory ->
        factory.create(tripId)
    }

/**
 * Turns the effects of the panel into what the app does: messages (through the snackbar of the
 * app, which outlives the screen), the dialer and WhatsApp (RNF07: the number only exists for an
 * accepted reservation), the trip and the end of the trip.
 */
@Composable
fun DriverPanelEffects(
    viewModel: DriverPanelViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenTrip: (tripId: String) -> Unit,
    onFinished: () -> Unit,
) {
    val appSnackbar = LocalAppSnackbar.current
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        suspend fun say(messageRes: Int) {
            val message = resources.getString(messageRes)
            // The shell's snackbar outlives the screen; previews and tests use their own
            if (appSnackbar != null) appSnackbar.show(message) else snackbarHostState.showSnackbar(message)
        }
        viewModel.effects.collect { effect ->
            when (effect) {
                is DriverPanelEffect.NavigateToTrip -> onOpenTrip(effect.tripId)
                is DriverPanelEffect.ShowMessage -> say(effect.messageRes)
                DriverPanelEffect.TripFinished -> onFinished()
                is DriverPanelEffect.Dial -> context.startOrExplain(
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:${effect.phone}")),
                ) { say(R.string.passenger_home_no_app) }
                is DriverPanelEffect.OpenWhatsApp -> context.startOrExplain(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${effect.phone.filter(Char::isDigit)}")),
                ) { say(R.string.passenger_home_no_app) }
            }
        }
    }
}

private suspend fun Context.startOrExplain(intent: Intent, onMissing: suspend () -> Unit) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onMissing()
    }
}

/** Panel of a trip as its own screen: opened from Mis viajes (C9), from the trip or from a push. */
@Composable
fun DriverPanelRoute(
    tripId: String,
    onBack: () -> Unit,
    onOpenTrip: (tripId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DriverPanelViewModel = driverPanelViewModel(tripId),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // The trip is over: back to where the driver came from, where the snackbar says it
    DriverPanelEffects(viewModel, snackbarHostState, onOpenTrip = onOpenTrip, onFinished = onBack)

    DriverPanelScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * Panel of a trip (RF04) with the same design as the Inicio of the driver (C4, C6): the trip on
 * top, its pending requests and the confirmed passengers. A pending request has "Aceptar" and
 * "Rechazar" until the trip leaves; the phone of the passenger shows up once the request is
 * accepted (RNF07). Offline the answers are saved and sent later (12.1).
 */
@Composable
fun DriverPanelScreen(
    state: DriverPanelUiState,
    onAction: (DriverPanelAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val panel = (state.content as? ContentState.Success)?.data
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            UniRideTopBar(
                title = stringResource(R.string.driver_panel_title),
                onBack = onBack,
                windowInsets = WindowInsets(0),
            )
        },
        bottomBar = {
            if (panel?.canBeFinished == true) {
                FinishTripBar(isFinishing = state.isFinishing, onClick = { onAction(DriverPanelAction.AskFinish) })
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
                onRetry = { onAction(DriverPanelAction.Refresh) },
                modifier = Modifier.weight(1f),
            ) { loaded ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(Dimens.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
                ) {
                    driverPanelItems(panel = loaded, state = state, onAction = onAction)
                }
            }
        }
    }
    DriverPanelOverlays(state = state, onAction = onAction)
}

private fun previewRequest(
    id: String,
    name: String,
    status: ReservationStatus,
    phone: String? = null,
    isPendingSync: Boolean = false,
    rejection: ReservationRejection? = null,
    rating: Double? = 4.6,
) = DriverRequest(
    reservation = Reservation(
        id = ReservationId(id),
        tripId = PreviewData.trip.id,
        passenger = Participant(UserId("user-$id"), name, rating, phone = phone),
        status = status,
        reservedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
        updatedAt = Instant.parse("2026-11-20T21:41:03-03:00"),
    ),
    isPendingSync = isPendingSync,
    rejection = rejection,
)

private val previewCampusNames = mapOf(PreviewData.trip.campus to "Sede Monserrat")

private val previewPanel = DriverPanel(
    trip = PreviewData.trip.copy(availableSeats = 1),
    requests = listOf(
        previewRequest("1", "Tomás Ruiz", ReservationStatus.PENDIENTE),
        previewRequest("2", "Ana López", ReservationStatus.PENDIENTE, rating = 4.9, isPendingSync = true),
        previewRequest("3", "Lucía Romero", ReservationStatus.ACEPTADA, phone = "+5491155550002", rating = 4.7),
        previewRequest(
            "4",
            "Juan Pérez",
            ReservationStatus.PENDIENTE,
            rejection = ReservationRejection.NO_SEATS,
        ),
    ),
    hasStarted = false,
)

private val previewFullPanel = DriverPanel(
    trip = PreviewData.trip.copy(availableSeats = 0, status = TripStatus.COMPLETO),
    requests = listOf(
        previewRequest("1", "Lucía Romero", ReservationStatus.ACEPTADA, phone = "+5491155550002", rating = 4.7),
        previewRequest("2", "Tomás Ruiz", ReservationStatus.ACEPTADA, phone = "+5491155550003"),
        previewRequest("3", "Ana López", ReservationStatus.ACEPTADA, phone = "+5491155550004", rating = 4.9),
    ),
    hasStarted = false,
)

private fun previewState(
    panel: DriverPanel,
    isOffline: Boolean = false,
    profileId: String? = null,
    rejectingId: String? = null,
    isConfirmingFinish: Boolean = false,
) = DriverPanelUiState(
    content = ContentState.Success(panel),
    isOffline = isOffline,
    campusNames = previewCampusNames,
    profileId = profileId,
    rejectingId = rejectingId,
    isConfirmingFinish = isConfirmingFinish,
)

@Composable
private fun PreviewScreen(state: DriverPanelUiState) {
    UniRideTheme { DriverPanelScreen(state = state, onAction = {}, onBack = {}) }
}

/** C4. */
@Preview(showBackground = true, heightDp = 900)
@Composable
private fun DriverPanelPreview() = PreviewScreen(previewState(previewPanel))

/** C4a: trip published without connection. */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun DriverPanelOfflinePreview() = PreviewScreen(
    previewState(previewPanel.copy(isTripPendingSync = true, requests = emptyList()), isOffline = true),
)

/** C5. */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun DriverPanelProfilePreview() = PreviewScreen(previewState(previewPanel, profileId = "1"))

/** C5a. */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun DriverPanelRejectPreview() = PreviewScreen(previewState(previewPanel, rejectingId = "1"))

/** C6. */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun DriverPanelFullPreview() = PreviewScreen(previewState(previewFullPanel))

/** C7. */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun DriverPanelFinishPreview() = PreviewScreen(previewState(previewFullPanel, isConfirmingFinish = true))

@Preview(showBackground = true)
@Composable
private fun DriverPanelErrorPreview() =
    PreviewScreen(DriverPanelUiState(content = ContentState.Error(R.string.common_error_server)))

@Preview(showBackground = true)
@Composable
private fun DriverPanelLoadingPreview() = PreviewScreen(DriverPanelUiState())
