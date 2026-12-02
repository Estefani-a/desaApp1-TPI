package com.example.uniride.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.domain.model.Trip
import com.example.uniride.presentation.common.formatShortDate
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.extendedColors
import java.time.LocalDate
import java.util.Locale

private val TimeColumnWidth = 50.dp
private val DotColumnWidth = 14.dp
private val DotRadius = 6.dp

/**
 * Dark card of the route: the day in the lime chip, the estimated duration (only when the driver
 * loaded the arrival time), and the two stops joined by a rail: lime dot for the departure and a
 * hollow one for the arrival.
 */
@Composable
fun RouteCard(
    trip: Trip,
    campusName: String?,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.extendedColors
    val isFromCampus = !trip.route.goesToCampus
    val campusStop = StopInfo(
        title = campusName ?: trip.campus.value,
        detail = if (isFromCampus) stringResource(R.string.detail_meeting_point_value, trip.route.meetingPoint) else trip.route.meetingPoint,
    )
    val neighborhoodStop = StopInfo(title = trip.route.destinationNeighborhood, detail = trip.route.destinationReference)
    val (origin, destination) = trip.route.originAndDestination(atCampus = campusStop, atNeighborhood = neighborhoodStop)
    val minutes = trip.schedule.estimatedMinutes()

    Surface(
        color = colors.heroSurface,
        contentColor = colors.onHeroSurface,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(color = colors.accent, contentColor = colors.onAccent, shape = MaterialTheme.shapes.small) {
                    Text(
                        text = dayChipLabel(trip.schedule.departureDate, today),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                if (minutes != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_schedule),
                            contentDescription = null,
                            tint = colors.onHeroSurfaceVariant,
                            modifier = Modifier.size(Dimens.IconXs),
                        )
                        Text(
                            text = stringResource(R.string.detail_duration, minutes),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onHeroSurfaceVariant,
                        )
                    }
                }
            }
            Column {
                StopRow(time = formatTime(trip.schedule.departureTime), stop = origin, isOrigin = true)
                StopRow(time = trip.schedule.estimatedArrivalTime?.let(::formatTime), stop = destination, isOrigin = false)
            }
        }
    }
}

private data class StopInfo(val title: String, val detail: String?)

@Composable
private fun dayChipLabel(date: LocalDate, today: LocalDate): String {
    val short = formatShortDate(date)
    val label = when (dayRelation(date, today)) {
        DayRelation.TODAY -> "${stringResource(R.string.common_today)} · $short"
        DayRelation.TOMORROW -> "${stringResource(R.string.common_tomorrow)} · $short"
        DayRelation.OTHER -> short
    }
    return label.uppercase(Locale.forLanguageTag("es-AR"))
}

@Composable
private fun StopRow(time: String?, stop: StopInfo, isOrigin: Boolean) {
    val colors = MaterialTheme.extendedColors
    val railColor = colors.onHeroSurfaceVariant
    val dotColor = if (isOrigin) colors.accent else colors.onHeroSurface
    Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = time.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            color = if (isOrigin) colors.onHeroSurface else colors.onHeroSurfaceVariant,
            modifier = Modifier.width(TimeColumnWidth),
        )
        Box(
            modifier = Modifier
                .width(DotColumnWidth)
                .fillMaxHeight()
                .drawBehind {
                    val center = Offset(size.width / 2, 11.dp.toPx())
                    val rail = 2.dp.toPx()
                    if (isOrigin) {
                        drawLine(railColor, center, Offset(center.x, size.height), rail)
                        drawCircle(dotColor, DotRadius.toPx(), center)
                    } else {
                        drawLine(railColor, Offset(center.x, 0f), center, rail)
                        drawCircle(dotColor, DotRadius.toPx() - 1.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                    }
                },
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isOrigin) 16.dp else 0.dp),
        ) {
            Text(
                text = stop.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onHeroSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (stop.detail != null) {
                Text(
                    text = stop.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onHeroSurfaceVariant,
                )
            }
        }
    }
}

