package com.example.uniride.presentation.detail

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uniride.R
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripVehicle
import com.example.uniride.presentation.common.InitialsAvatar
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.StatusTone
import com.example.uniride.presentation.common.formatMoney
import com.example.uniride.presentation.common.formatRating
import com.example.uniride.presentation.common.formatShortDate
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors
import java.time.LocalDate
import java.util.Locale

/*
 * Pieces of B3 Detalle del viaje as in the high fidelity guide: the dark card of the route, the
 * cards of the driver and of the vehicle (with the plate hidden, RNF07) and the two data cards.
 */

private val TimeColumnWidth = 50.dp
private val DotColumnWidth = 14.dp
private val DotRadius = 6.dp

/**
 * Dark card of the route: the day in the lime chip, the estimated duration (only when the driver
 * loaded the arrival time), and the two stops joined by a rail: lime dot for the departure and a
 * hollow one for the arrival.
 */
@Composable
internal fun RouteCard(
    trip: Trip,
    campusName: String?,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.extendedColors
    val isFromCampus = trip.route.direction != Direction.IDA
    val campusStop = StopInfo(
        title = campusName ?: trip.campus.value,
        detail = if (isFromCampus) stringResource(R.string.detail_meeting_point_value, trip.route.meetingPoint) else trip.route.meetingPoint,
    )
    val neighborhoodStop = StopInfo(title = trip.route.destinationNeighborhood, detail = trip.route.destinationReference)
    val (origin, destination) = if (isFromCampus) campusStop to neighborhoodStop else neighborhoodStop to campusStop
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

/** White card with the border of the guide, the base of the driver, vehicle and data cards. */
@Composable
private fun InfoCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

/**
 * The driver: initials, name, role, the ★ with the rating when there is one and the green
 * "Verificado" pill. The phone only appears when the server sent it (accepted reservation, RNF07).
 */
@Composable
internal fun DriverCard(driver: Participant, modifier: Modifier = Modifier) {
    InfoCard(modifier) {
        Row(
            modifier = Modifier.padding(Dimens.SpaceL),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InitialsAvatar(displayName = driver.displayName, size = 48.dp)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = driver.displayName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = stringResource(R.string.detail_driver_role),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (driver.rating != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_star),
                                contentDescription = stringResource(R.string.trip_card_rating_description),
                                tint = MaterialTheme.extendedColors.rating,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(text = formatRating(driver.rating), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    driver.phone?.let { phone ->
                        Text(
                            text = stringResource(R.string.detail_phone_value, phone),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StatusChip(
                    text = stringResource(R.string.detail_verified),
                    tone = StatusTone.SUCCESS,
                    iconRes = R.drawable.ic_shield_check,
                )
            }
        }
    }
}

/** The car and, on the right, the plate: hidden as "•• ••• ••" until the reservation is accepted. */
@Composable
internal fun VehicleCard(vehicle: TripVehicle, modifier: Modifier = Modifier) {
    InfoCard(modifier) {
        Row(
            modifier = Modifier.padding(Dimens.SpaceL),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_car),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = vehicle.model, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = vehicle.color,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (vehicle.plate == null) {
                    Text(
                        text = stringResource(R.string.detail_plate_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
            PlateBadge(plate = vehicle.plate)
        }
    }
}

/** Argentine plate: a band with the country over the characters; `null` draws it hidden. */
@Composable
internal fun PlateBadge(plate: String?, modifier: Modifier = Modifier) {
    val isHidden = plate == null
    val line = if (isHidden) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
    val hiddenDescription = stringResource(R.string.detail_plate_hidden_description)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(96.dp)
            .height(40.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.extraSmall)
            .drawBehind {
                drawRoundRect(
                    color = line,
                    cornerRadius = CornerRadius(6.dp.toPx()),
                    style = Stroke(1.5.dp.toPx()),
                )
            }
            .then(if (isHidden) Modifier.clearAndSetSemantics { contentDescription = hiddenDescription } else Modifier),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(line),
        ) {
            Text(
                text = stringResource(R.string.detail_plate_country),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp, lineHeight = 8.sp, letterSpacing = 0.sp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            )
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
            Text(
                text = if (plate == null) stringResource(R.string.detail_plate_hidden) else formatPlate(plate),
                style = MaterialTheme.typography.titleSmall,
                color = line,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/** One of the two data cards: icon, small label and a big value with its unit ("2" "de 3"). */
@Composable
internal fun StatCard(
    @DrawableRes iconRes: Int,
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = value, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Price on the left of the bottom bar: "$2.500" and "por asiento". */
@Composable
internal fun PriceBlock(contributionPerSeat: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        if (contributionPerSeat > 0) {
            Text(
                text = formatMoney(contributionPerSeat),
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.trip_card_per_seat),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = stringResource(R.string.trip_card_contribution_free),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TripDetailComponentsPreview() {
    UniRideTheme {
        Column(
            modifier = Modifier.padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RouteCard(trip = PreviewData.trip, campusName = "Sede Monserrat", today = PreviewData.trip.schedule.departureDate)
            DriverCard(driver = PreviewData.trip.driver)
            VehicleCard(vehicle = PreviewData.trip.vehicle)
            VehicleCard(vehicle = PreviewData.trip.vehicle.copy(plate = "AB123CD"))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(R.drawable.ic_users, "Plazas libres", "2", "de 3", Modifier.weight(1f))
                StatCard(R.drawable.ic_wallet, "Aporte sugerido", "$2.500", "c/u", Modifier.weight(1f))
            }
        }
    }
}
