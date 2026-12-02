package com.example.uniride.presentation.feed

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.model.Shift
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripFilters
import com.example.uniride.presentation.common.BusinessZone
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.Greeting
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.common.TripCard
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.formatShortDate
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.feed.components.FeedFilters
import com.example.uniride.presentation.feed.components.FeedFiltersSheet
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import java.time.LocalDate
import java.time.LocalTime

/**
 * The card of the active trip of the passenger (B4/B5/B7) that [FeedScreen] puts above the list.
 *
 * @param titleRes title under the greeting, instead of the question of the direction
 * @param otherTripsTitleRes heading of the list that follows ("Mientras tanto, otros viajes")
 * @param items what goes in the list before the other trips; it scrolls with them
 */
class ActiveTripSlot(
    @param:StringRes val titleRes: Int,
    @param:StringRes val otherTripsTitleRes: Int,
    val items: LazyListScope.() -> Unit,
)

/** Gets the [FeedViewModel], collects its state and turns its effects into navigation. */
@Composable
fun FeedRoute(
    onOpenTrip: (tripId: String) -> Unit,
    modifier: Modifier = Modifier,
    activeTrip: ActiveTripSlot? = null,
    onRefresh: () -> Unit = {},
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is FeedEffect.NavigateToDetail -> onOpenTrip(effect.tripId)
                is FeedEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
            }
        }
    }

    FeedScreen(
        state = state,
        // Pulling to refresh also brings the news of the trip above the list ([onRefresh])
        onAction = { action ->
            if (action == FeedAction.Refresh) onRefresh()
            viewModel.onAction(action)
        },
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        activeTrip = activeTrip,
    )
}

/**
 * B1 Inicio del pasajero (RF03), as in the guide: the greeting and the question of the direction,
 * the filters (direction, sliders button that opens B2, chips) and the list of trips with pull to
 * refresh, with its own loading (B1a), empty (B1b), offline (B1c) and error (B1d) states.
 *
 * With an [activeTrip] (B4/B5/B7) everything goes in one scrolling list: the greeting, the
 * card of the trip and, under "Mientras tanto, otros viajes", the trips of the feed, without the
 * filters.
 *
 * The day of each card: if every trip of the list is of the same day, the cards leave it out and
 * the header says it ("Hoy · mar 29/09"); with several days each card keeps its own date line.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    state: FeedUiState,
    onAction: (FeedAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    activeTrip: ActiveTripSlot? = null,
) {
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }

    // The shell with the bottom bar already leaves the space of the system bars
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        ) {
            if (state.isOffline) {
                // The hour of the last refresh goes in the header of the list ("Actualizado 21:32")
                OfflineBanner(lastUpdatedAt = null)
            }
            if (activeTrip == null) {
                GreetingHeader(
                    state = state,
                    title = stringResource(headerRes(state.filters.direction)),
                    modifier = Modifier
                        .padding(horizontal = Dimens.ScreenPadding)
                        .padding(top = Dimens.SpaceXs),
                )
                FeedFilters(
                    filters = state.filters,
                    campuses = state.campuses,
                    dateOptions = state.dateOptions,
                    today = state.today,
                    onChange = { onAction(FeedAction.ChangeFilters(it)) },
                    onOpenSheet = { isSheetOpen = true },
                )
            }
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { onAction(FeedAction.Refresh) },
                modifier = Modifier.weight(1f),
            ) {
                if (activeTrip != null) {
                    ActiveTripList(state, activeTrip, onOpenTrip = { onAction(FeedAction.OpenTrip(it)) })
                } else {
                    FeedContent(state, onAction)
                }
            }
        }
    }

    if (isSheetOpen) {
        FeedFiltersSheet(
            filters = state.filters,
            campuses = state.campuses,
            dateOptions = state.dateOptions,
            today = state.today,
            resultCount = (state.content as? ContentState.Success)?.data?.size ?: 0,
            onChange = { onAction(FeedAction.ChangeFilters(it)) },
            onClear = { onAction(FeedAction.ClearFilters) },
            onDismiss = { isSheetOpen = false },
        )
    }
}

/** The question of the guide follows the direction chosen. */
@StringRes
private fun headerRes(direction: Direction?): Int = when (direction) {
    Direction.IDA -> R.string.feed_question_ida
    else -> R.string.feed_question_vuelta
}

/** "Buenas noches, Nicolás" in small and, under it, the title of the screen. */
@Composable
private fun GreetingHeader(state: FeedUiState, title: String, modifier: Modifier = Modifier) {
    val greeting = state.firstName?.let { stringResource(state.greeting.withNameRes, it) }
        ?: stringResource(state.greeting.withoutNameRes)
    Column(modifier = modifier) {
        Text(
            text = greeting,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun FeedContent(state: FeedUiState, onAction: (FeedAction) -> Unit) {
    when (val content = state.content) {
        ContentState.Loading -> SkeletonList()
        ContentState.Empty -> FeedEmptyState(state.hasExtraFilters, onClear = { onAction(FeedAction.ClearFilters) })
        is ContentState.Error -> IllustratedMessage(
            iconRes = R.drawable.ic_cloud_off,
            title = stringResource(R.string.feed_error_title),
            message = stringResource(content.messageRes),
            actionLabel = stringResource(R.string.feed_error_retry).takeIf { content.canRetry },
            onAction = { onAction(FeedAction.Refresh) },
            isAlert = true,
        )
        is ContentState.Success -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = listPadding,
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        ) {
            item(key = "summary") { SummaryRow(content.data, state) }
            tripItems(content.data, state, onOpenTrip = { onAction(FeedAction.OpenTrip(it)) })
        }
    }
}

private val listPadding = PaddingValues(
    start = Dimens.ScreenPadding,
    end = Dimens.ScreenPadding,
    bottom = Dimens.SpaceL,
)

/** B4/B5/B7: greeting, title, the card of the trip and, if there are, the other trips. */
@Composable
private fun ActiveTripList(state: FeedUiState, slot: ActiveTripSlot, onOpenTrip: (String) -> Unit) {
    val trips = (state.content as? ContentState.Success)?.data.orEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        item(key = "greeting") {
            GreetingHeader(state, title = stringResource(slot.titleRes), modifier = Modifier.padding(top = Dimens.SpaceXs))
        }
        slot.items(this)
        item(key = "other-trips-title") {
            Text(
                text = stringResource(slot.otherTripsTitleRes),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(top = Dimens.SpaceS)
                    .semantics { heading() },
            )
        }
        if (trips.isNotEmpty()) {
            tripItems(trips, state, onOpenTrip)
        } else if (state.content !is ContentState.Loading) {
            item(key = "other-trips-empty") {
                Text(
                    text = stringResource(R.string.feed_other_trips_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun LazyListScope.tripItems(trips: List<Trip>, state: FeedUiState, onOpenTrip: (String) -> Unit) {
    val showDate = trips.map { it.schedule.departureDate }.distinct().size > 1
    items(trips, key = { it.id.value }) { trip ->
        TripCard(
            trip = trip,
            campusName = state.campusNames[trip.campus],
            today = state.today,
            showDate = showDate,
            onClick = { onOpenTrip(trip.id.value) },
        )
    }
}

/** "3 viajes disponibles" and the day of the trips, or "3 viajes guardados" and when they were updated offline. */
@Composable
private fun SummaryRow(trips: List<Trip>, state: FeedUiState) {
    val singleDay = trips.map { it.schedule.departureDate }.distinct().singleOrNull()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (state.isOffline) {
                pluralStringResource(R.plurals.feed_trips_saved, trips.size, trips.size)
            } else {
                pluralStringResource(R.plurals.feed_trips_available, trips.size, trips.size)
            },
            style = MaterialTheme.typography.titleSmall,
        )
        val trailing = when {
            state.isOffline && state.lastUpdatedAt != null ->
                stringResource(R.string.common_last_updated_at, formatTime(state.lastUpdatedAt))
            singleDay != null -> dayHeader(singleDay, state.today)
            else -> null
        }
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** `Hoy · mar 29/09`, `Mañana · mié 30/09` or `jue 1/10`. */
@Composable
private fun dayHeader(date: LocalDate, today: LocalDate): String {
    val short = formatShortDate(date)
    return if (date == today || date == today.plusDays(1)) {
        stringResource(R.string.feed_date_header, dateLabel(date, today), short)
    } else {
        short
    }
}

/** Empty because of the filters (with a way out) or because nobody published yet. */
@Composable
private fun FeedEmptyState(hasExtraFilters: Boolean, onClear: () -> Unit) {
    if (hasExtraFilters) {
        IllustratedMessage(
            iconRes = R.drawable.ic_nav_search,
            title = stringResource(R.string.feed_empty_filtered_title),
            message = stringResource(R.string.feed_empty_filtered_message),
            actionLabel = stringResource(R.string.feed_clear_filters),
            onAction = onClear,
        )
    } else {
        IllustratedMessage(
            iconRes = R.drawable.ic_nav_search,
            title = stringResource(R.string.feed_empty_title),
            message = stringResource(R.string.feed_empty_message),
        )
    }
}

/**
 * Centered message of B1b and B1d: a soft square with an icon as the illustration, the title, the
 * text and, if there is an [actionLabel], the button. [isAlert] makes TalkBack read it when it appears.
 */
@Composable
private fun IllustratedMessage(
    @DrawableRes iconRes: Int,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    isAlert: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.SpaceXl, vertical = Dimens.SpaceXxl)
            .then(if (isAlert) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(96.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(24.dp)),
        ) {
            // The title already says what happened: the icon is decorative
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) {
            if (isAlert) {
                PrimaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.width(220.dp))
            } else {
                SecondaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.width(220.dp))
            }
        }
    }
}

/** B1a: "Buscando viajes…" and gray cards that breathe while the first trips arrive. */
@Composable
private fun SkeletonList() {
    val description = stringResource(R.string.common_loading)
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 800), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .semantics { contentDescription = description },
        contentPadding = listPadding,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        userScrollEnabled = false,
    ) {
        item {
            Text(
                text = stringResource(R.string.feed_loading),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        items(SKELETON_CARDS) { SkeletonCard(modifier = Modifier.alpha(alpha)) }
    }
}

private const val SKELETON_CARDS = 3

@Composable
private fun SkeletonCard(modifier: Modifier = Modifier) {
    val bar = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
    ) {
        Column(modifier = Modifier.padding(Dimens.SpaceL), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            Box(Modifier.fillMaxWidth(0.55f).height(16.dp).background(bar, RoundedCornerShape(6.dp)))
            Box(Modifier.fillMaxWidth(0.35f).height(12.dp).background(bar, RoundedCornerShape(6.dp)))
            Box(Modifier.fillMaxWidth(0.7f).height(16.dp).background(bar, RoundedCornerShape(6.dp)))
            Box(Modifier.fillMaxWidth(0.4f).height(12.dp).background(bar, RoundedCornerShape(6.dp)))
        }
    }
}

private val previewCampuses = listOf(
    Campus(CampusCode("MONSERRAT"), "Sede Monserrat", emptyList()),
    Campus(CampusCode("BELGRANO"), "Sede Belgrano", emptyList()),
)

private fun previewState(
    content: ContentState<List<Trip>>,
    filters: TripFilters = TripFilters(direction = Direction.VUELTA),
    isOffline: Boolean = false,
) = FeedUiState(
    content = content,
    filters = filters,
    campuses = previewCampuses,
    dateOptions = listOf(PreviewData.trip.schedule.departureDate),
    today = PreviewData.trip.schedule.departureDate,
    isOffline = isOffline,
    lastUpdatedAt = LocalTime.of(21, 40),
    greeting = Greeting.NIGHT,
    firstName = "Nicolás",
)

@Preview(showBackground = true, name = "Con viajes")
@Composable
private fun FeedScreenContentPreview() {
    UniRideTheme {
        FeedScreen(
            state = previewState(ContentState.Success(PreviewData.trips.take(1))),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, name = "Cargando")
@Composable
private fun FeedScreenLoadingPreview() {
    UniRideTheme { FeedScreen(state = previewState(ContentState.Loading), onAction = {}) }
}

@Preview(showBackground = true, name = "Vacío por filtros")
@Composable
private fun FeedScreenEmptyPreview() {
    UniRideTheme {
        FeedScreen(
            state = previewState(ContentState.Empty, filters = TripFilters(direction = Direction.VUELTA, shift = Shift.MANANA)),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, name = "Primer inicio sin conexión")
@Composable
private fun FeedScreenFirstStartOfflinePreview() {
    UniRideTheme {
        FeedScreen(
            state = previewState(ContentState.Error(R.string.feed_first_start_offline), isOffline = true)
                .copy(lastUpdatedAt = null),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, name = "Sin conexión con datos guardados")
@Composable
private fun FeedScreenOfflinePreview() {
    UniRideTheme {
        FeedScreen(state = previewState(ContentState.Success(PreviewData.trips), isOffline = true), onAction = {})
    }
}
