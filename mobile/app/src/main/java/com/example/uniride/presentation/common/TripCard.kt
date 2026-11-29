package com.example.uniride.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors
import java.time.LocalDate

/**
 * Card of a trip in a list, as the TripCard of the guide: the times next to the route (violet dot
 * = departure, hollow dot = arrival, joined by a rail), the contribution in violet on the right
 * and, under a line, the driver ("Verificado UADE" and the rating) with the free seats. Used by
 * the feed and by the start screens. It only shows public data (RNF07): no plate, no phone.
 *
 * @param today today in Buenos Aires, from the ViewModel: it decides which day is worth writing
 * @param campusName name of the campus ("Sede Monserrat"); if the campuses are not loaded yet,
 * the code of the trip is shown
 * @param showDate draws the day of the trip when it is not today; the start leaves it out when
 * the whole list is of one day and the header already says it
 * @param isPendingSync the trip was created or changed on this phone and is not on the server yet
 */
@Composable
fun TripCard(
    trip: Trip,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate,
    campusName: String? = null,
    isPendingSync: Boolean = false,
    showDate: Boolean = true,
) {
    val departure = formatTime(trip.schedule.departureTime)
    val openLabel = stringResource(R.string.trip_card_open_description, departure)
    val campus = campusName ?: trip.campus.value
    val campusStop = Stop(title = campus, detail = trip.route.meetingPoint)
    val neighborhoodStop = Stop(title = trip.route.destinationNeighborhood, detail = trip.route.destinationReference)
    val (origin, destination) = trip.route.originAndDestination(atCampus = campusStop, atNeighborhood = neighborhoodStop)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = openLabel, onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(Dimens.SpaceL)) {
            if (showDate && trip.schedule.departureDate != today) {
                Text(
                    text = dateLabel(trip.schedule.departureDate, today),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Dimens.SpaceS),
                )
            }
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    StopRow(time = departure, stop = origin, isOrigin = true)
                    StopRow(
                        time = trip.schedule.estimatedArrivalTime?.let(::formatTime),
                        stop = destination,
                        isOrigin = false,
                    )
                }
                Price(trip.contributionPerSeat)
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = Dimens.SpaceM),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(trip.driver.displayName)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        text = trip.driver.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    VerifiedRating(rating = trip.driver.rating)
                }
                SeatsChip(trip)
            }

            if (isPendingSync) {
                PendingSyncChip(modifier = Modifier.padding(top = Dimens.SpaceS))
            }
        }
    }
}

private data class Stop(val title: String, val detail: String?)

private val TimeColumnWidth = 52.dp
private val RailWidth = 12.dp
private val DotRadius = 5.dp

/** Half the line height of Title/S: the dot is centered on the name of the stop. */
private val FirstLineCenter = 10.dp

/**
 * One stop of the route: the time, the rail with its dot (violet for the departure, hollow for
 * the arrival) and the place with its reference. The rail of the departure goes down to the
 * arrival, so the two dots look joined.
 */
@Composable
private fun StopRow(time: String?, stop: Stop, isOrigin: Boolean) {
    val railColor = MaterialTheme.colorScheme.outlineVariant
    val dotColor = MaterialTheme.colorScheme.primary
    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
        Text(
            text = time.orEmpty(),
            style = if (isOrigin) {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = if (isOrigin) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .width(TimeColumnWidth)
                .padding(top = if (isOrigin) 0.dp else 1.dp),
        )
        Box(
            modifier = Modifier
                .width(RailWidth)
                .fillMaxHeight()
                .drawBehind {
                    val center = Offset(size.width / 2, FirstLineCenter.toPx())
                    val railStroke = 2.dp.toPx()
                    if (isOrigin) {
                        drawLine(railColor, center, Offset(center.x, size.height), railStroke)
                        drawCircle(dotColor, DotRadius.toPx(), center)
                    } else {
                        drawLine(railColor, Offset(center.x, 0f), center, railStroke)
                        drawCircle(dotColor, DotRadius.toPx() - 1.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                    }
                },
        )
        Column(
            modifier = Modifier
                .padding(start = 10.dp)
                .padding(bottom = if (isOrigin) Dimens.SpaceM else 0.dp),
        ) {
            Text(
                text = stop.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (stop.detail != null) {
                Text(
                    text = stop.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Price(contributionPerSeat: Int) {
    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = Dimens.SpaceS)) {
        if (contributionPerSeat > 0) {
            Text(
                text = formatMoney(contributionPerSeat),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.trip_card_per_seat),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = stringResource(R.string.trip_card_contribution_free),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** "Verificado UADE" in green with the shield and, if there is one, the ★ with the rating. */
@Composable
fun VerifiedRating(rating: Double?, modifier: Modifier = Modifier) {
    val success = MaterialTheme.extendedColors.success
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_shield_check),
            contentDescription = null,
            tint = success,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = stringResource(R.string.trip_card_verified),
            style = MaterialTheme.typography.labelSmall,
            color = success,
        )
        if (rating != null) {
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
                text = formatRating(rating),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Circle with the initials of "Lucía F." → "LF", in violet over light violet (or white over
 * violet, [filled], as the active Perfil tab). Decorative: the name is next to it.
 */
@Composable
fun InitialsAvatar(
    displayName: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    filled: Boolean = false,
    textStyle: TextStyle? = null,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer),
    ) {
        Text(
            text = initialsOf(displayName),
            style = textStyle
                ?: if (size < 32.dp) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            color = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/** "Lucía F." → "LF", "Nicolás Benitez" → "NB". */
fun initialsOf(displayName: String): String =
    displayName.split(' ', '.')
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }

@Composable
private fun SeatsChip(trip: Trip) {
    when {
        trip.status == TripStatus.ABIERTO && trip.availableSeats > 0 -> StatusChip(
            text = pluralStringResource(R.plurals.trip_card_seats_available, trip.availableSeats, trip.availableSeats),
            tone = StatusTone.SUCCESS,
            iconRes = R.drawable.ic_users,
        )
        trip.status == TripStatus.ABIERTO || trip.status == TripStatus.COMPLETO ->
            StatusChip(text = stringResource(R.string.trip_card_full), tone = StatusTone.WARNING)
        else -> TripStatusChip(trip.status)
    }
}

@Preview(showBackground = true)
@Composable
private fun TripCardPreview() {
    UniRideTheme {
        Column(Modifier.padding(Dimens.SpaceL)) {
            TripCard(trip = PreviewData.trip, onClick = {}, today = PreviewData.trip.schedule.departureDate, campusName = "Sede Monserrat")
            Spacer(Modifier.height(Dimens.SpaceM))
            TripCard(
                trip = PreviewData.fullTrip,
                onClick = {},
                today = PreviewData.fullTrip.schedule.departureDate,
                campusName = "Sede Belgrano",
                isPendingSync = true,
            )
        }
    }
}
