package com.example.uniride.presentation.publish

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripRoute
import com.example.uniride.domain.model.TripSchedule
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.model.TripVehicle
import com.example.uniride.domain.model.UserId
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.domain.model.Direction
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ContentStateHost
import com.example.uniride.presentation.common.EmptyState
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.SpanishArgentina
import com.example.uniride.presentation.common.TripCard
import com.example.uniride.presentation.common.UniRideTopBar
import com.example.uniride.presentation.common.InfoCard
import com.example.uniride.presentation.common.estimatedMinutes
import com.example.uniride.presentation.common.formatPlate
import com.example.uniride.presentation.publish.components.PublishTripForm
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Gets the [PublishTripViewModel] and turns its effects into Snackbars and navigation. After
 * publishing, the message goes to the Snackbar of the shell and the screen goes back at once,
 * so the driver does not stay looking at a locked form.
 */
@Composable
fun PublishTripRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PublishTripViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val appSnackbar = LocalAppSnackbar.current
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PublishTripEffect.Published -> {
                    val message = resources.getString(effect.messageRes)
                    if (appSnackbar != null) {
                        appSnackbar.show(message)
                    } else {
                        scope.launch { snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short) }
                    }
                    onBack()
                }
                is PublishTripEffect.ShowMessage -> snackbarHostState.showSnackbar(
                    resources.getString(effect.messageRes),
                )
            }
        }
    }

    PublishTripScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * C2 Publicar viaje and C3 Revisar publicación (RF02), by [PublishTripUiState.step]. C2 is the
 * form with "Revisar publicación" at the bottom; C3 shows the trip as the passengers will see it
 * and "Publicar viaje". Without connection both keep working under the "Sin conexión" banner,
 * because the trip is saved on the phone and sent later. Closing C2 with data asks first; back
 * from C3 returns to C2 with everything that was typed.
 */
@Composable
fun PublishTripScreen(
    state: PublishTripUiState,
    onAction: (PublishTripAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var showDiscardDialog by remember { mutableStateOf(false) }
    val isReview = state.step == PublishStep.REVIEW
    val close = { if (state.form.hasData && !state.isSubmitting) showDiscardDialog = true else onBack() }

    BackHandler {
        if (isReview) onAction(PublishTripAction.EditData) else close()
    }

    // The shell with the bottom bar already leaves the space of the system bars
    Scaffold(
        modifier = modifier,
        topBar = {
            if (isReview) {
                UniRideTopBar(
                    title = stringResource(R.string.publish_review_title),
                    onBack = { onAction(PublishTripAction.EditData) },
                    windowInsets = WindowInsets(0),
                )
            } else {
                UniRideTopBar(
                    title = stringResource(R.string.publish_title),
                    onBack = close,
                    navigationIconRes = R.drawable.ic_close,
                    navigationDescription = stringResource(R.string.common_close),
                    windowInsets = WindowInsets(0),
                )
            }
        },
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.isOffline) {
                OfflineBanner(lastUpdatedAt = null)
            }
            ContentStateHost(
                state = state.campuses,
                modifier = Modifier.weight(1f),
                onRetry = { onAction(PublishTripAction.RetryCampuses) },
                empty = {
                    EmptyState(
                        title = stringResource(R.string.publish_campuses_empty_title),
                        message = stringResource(R.string.publish_campuses_empty_message),
                    )
                },
            ) { campuses ->
                val preview = state.preview
                if (isReview && preview != null) {
                    ReviewStep(state = state, preview = preview, onAction = onAction)
                } else {
                    FormStep(state = state, campuses = campuses, onAction = onAction)
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.publish_discard_title)) },
            text = { Text(stringResource(R.string.publish_discard_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onBack()
                }) { Text(stringResource(R.string.publish_discard_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.publish_discard_keep))
                }
            },
        )
    }
}

/** C2: the scrolling form and, below it and always visible, "Revisar publicación". */
@Composable
private fun FormStep(
    state: PublishTripUiState,
    campuses: List<Campus>,
    onAction: (PublishTripAction) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        PublishTripForm(
            state = state,
            campuses = campuses,
            onAction = onAction,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PrimaryButton(
            text = stringResource(R.string.publish_review),
            onClick = { onAction(PublishTripAction.Review) },
            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceM),
        )
    }
}

/** C3: the card of the feed, the summary and the notice of privacy, then "Publicar viaje". */
@Composable
private fun ReviewStep(
    state: PublishTripUiState,
    preview: PublishPreview,
    onAction: (PublishTripAction) -> Unit,
) {
    val trip = preview.trip
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
        ) {
            Text(
                text = stringResource(R.string.publish_review_heading),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() },
            )
            TripCard(trip = trip, onClick = {}, today = state.today, campusName = preview.campusName, showDate = false)
            SummaryCard(trip = trip, vehicle = preview.vehicle)
            InlineFeedbackBanner(
                message = stringResource(R.string.publish_review_privacy),
                isError = false,
                iconRes = R.drawable.ic_lock,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceM),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
        ) {
            PrimaryButton(
                text = stringResource(R.string.publish_submit),
                onClick = { onAction(PublishTripAction.Publish) },
                isLoading = state.isSubmitting,
            )
            TextButton(
                onClick = { onAction(PublishTripAction.EditData) },
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget),
            ) {
                Text(stringResource(R.string.publish_edit_data), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** The card with the date and the vehicle of the driver; the plate is shown because it is the own one. */
@Composable
private fun SummaryCard(trip: Trip, vehicle: Vehicle?) {
    val schedule = trip.schedule
    val day = schedule.departureDate.format(WeekdayFormatter).replaceFirstChar { it.uppercase() }
    val arrival = schedule.estimatedArrivalTime
    val minutes = schedule.estimatedMinutes()
    val dateText = when {
        arrival == null -> stringResource(R.string.publish_review_date_value_no_arrival, day)
        minutes == null -> stringResource(R.string.publish_review_date_value, day, arrival.formatHm())
        else -> stringResource(R.string.publish_review_date_value_duration, day, arrival.formatHm(), minutes)
    }
    InfoCard {
        Column(modifier = Modifier.padding(Dimens.SpaceL), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            SummaryRow(R.drawable.ic_calendar, stringResource(R.string.publish_review_date), dateText)
            if (vehicle != null) {
                SummaryRow(
                    R.drawable.ic_car,
                    stringResource(R.string.publish_review_vehicle),
                    stringResource(
                        R.string.publish_review_vehicle_value,
                        "${vehicle.brand} ${vehicle.model}",
                        vehicle.color,
                        formatPlate(vehicle.plate),
                    ),
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(iconRes: Int, label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = value, style = MaterialTheme.typography.titleSmall)
        }
    }
}

private val WeekdayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d/MM", SpanishArgentina)

private fun LocalTime.formatHm(): String = format(DateTimeFormatter.ofPattern("HH:mm"))

private val previewCampuses = listOf(
    Campus(CampusCode("MONSERRAT"), "Sede Monserrat", listOf("Salida Lima 717", "Av. Independencia 1000")),
    Campus(CampusCode("BELGRANO"), "Sede Belgrano", listOf("Puerta Zapiola")),
)

private val previewForm = PublishTripForm(
    campus = CampusCode("MONSERRAT"),
    direction = Direction.VUELTA,
    meetingPoint = "Salida Lima 717",
    neighborhood = "Ramos Mejía",
    reference = "Estación de tren",
    departureDate = LocalDate.now().plusDays(1),
    departureTime = LocalTime.of(22, 15),
    arrivalTime = LocalTime.of(23, 0),
    contribution = "3500",
)

private val previewVehicle = Vehicle("Fiat", "Cronos", "Blanco", "AE456FG")

private fun previewTrip() = Trip(
    id = TripId("preview"),
    driver = Participant(UserId("me"), "Nicolás B.", 4.9, null),
    campus = CampusCode("MONSERRAT"),
    route = TripRoute(Direction.VUELTA, "Salida Lima 717", "Ramos Mejía", "Estación de tren"),
    schedule = TripSchedule(LocalDate.now().plusDays(1), LocalTime.of(22, 15), LocalTime.of(23, 0)),
    totalSeats = 3,
    availableSeats = 3,
    contributionPerSeat = 3500,
    vehicle = TripVehicle("Cronos", "Blanco", null),
    status = TripStatus.ABIERTO,
    updatedAt = Instant.EPOCH,
)

private fun previewState(
    form: PublishTripForm = previewForm,
    campuses: ContentState<List<Campus>> = ContentState.Success(previewCampuses),
    errors: Map<PublishField, Int> = emptyMap(),
    isSubmitting: Boolean = false,
    isOffline: Boolean = false,
    step: PublishStep = PublishStep.FORM,
) = PublishTripUiState(
    campuses = campuses,
    form = form,
    errors = errors,
    isSubmitting = isSubmitting,
    isOffline = isOffline,
    step = step,
    preview = if (step == PublishStep.REVIEW) PublishPreview(previewTrip(), "Sede Monserrat", previewVehicle) else null,
)

@Preview(showBackground = true, name = "Cargando sedes")
@Composable
private fun PublishTripScreenLoadingPreview() {
    UniRideTheme {
        PublishTripScreen(state = previewState(campuses = ContentState.Loading), onAction = {}, onBack = {})
    }
}

@Preview(showBackground = true, name = "Formulario vacío")
@Composable
private fun PublishTripScreenEmptyFormPreview() {
    UniRideTheme {
        PublishTripScreen(
            state = previewState(form = PublishTripForm(departureDate = LocalDate.now())),
            onAction = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "C2 Formulario completo")
@Composable
private fun PublishTripScreenFilledPreview() {
    UniRideTheme { PublishTripScreen(state = previewState(), onAction = {}, onBack = {}) }
}

@Preview(showBackground = true, name = "C2a Con errores")
@Composable
private fun PublishTripScreenErrorsPreview() {
    UniRideTheme {
        PublishTripScreen(
            state = previewState(
                form = PublishTripForm(departureDate = LocalDate.now()),
                errors = mapOf(
                    PublishField.CAMPUS to R.string.publish_error_campus,
                    PublishField.MEETING_POINT to R.string.publish_error_meeting_point,
                    PublishField.NEIGHBORHOOD to R.string.publish_error_neighborhood,
                    PublishField.DEPARTURE to R.string.publish_error_departure_missing,
                    PublishField.CONTRIBUTION to R.string.publish_error_contribution,
                ),
            ),
            onAction = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "C3 Revisar publicación")
@Composable
private fun PublishTripScreenReviewPreview() {
    UniRideTheme { PublishTripScreen(state = previewState(step = PublishStep.REVIEW), onAction = {}, onBack = {}) }
}

@Preview(showBackground = true, name = "C3 Publicando")
@Composable
private fun PublishTripScreenSubmittingPreview() {
    UniRideTheme {
        PublishTripScreen(
            state = previewState(step = PublishStep.REVIEW, isSubmitting = true),
            onAction = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "Sin conexión con formulario")
@Composable
private fun PublishTripScreenOfflinePreview() {
    UniRideTheme {
        PublishTripScreen(state = previewState(isOffline = true), onAction = {}, onBack = {})
    }
}

@Preview(showBackground = true, name = "Sin sedes y sin conexión")
@Composable
private fun PublishTripScreenNoCampusesOfflinePreview() {
    UniRideTheme {
        PublishTripScreen(
            state = previewState(
                campuses = ContentState.Error(R.string.publish_campuses_offline),
                isOffline = true,
            ),
            onAction = {},
            onBack = {},
        )
    }
}
