package com.example.uniride.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.domain.usecase.trip.MyTripsEntry
import com.example.uniride.presentation.common.PendingSyncChip
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.StatusTone
import com.example.uniride.presentation.common.TripStatusChip
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.common.tone
import com.example.uniride.presentation.theme.Dimens
import java.time.LocalDate

/** One trip: "Hoy · 22:15", "Sede Monserrat → Caballito" (with the seats, for the driver) and its chips. */
@Composable
fun CompactTripRow(entry: MyTripsEntry, campusName: String?, today: LocalDate, onClick: () -> Unit) {
    val trip = entry.trip
    val time = formatTime(trip.schedule.departureTime)
    val campus = campusName ?: trip.campus.value
    val (from, to) = trip.route.originAndDestination(atCampus = campus, atNeighborhood = trip.route.destinationNeighborhood)
    val route = if (entry.reservationStatus == null) {
        stringResource(R.string.my_trips_route_with_seats, from, to, trip.totalSeats - trip.availableSeats, trip.totalSeats)
    } else {
        stringResource(R.string.my_trips_route, from, to)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = stringResource(R.string.my_trips_open_description, time), onClick = onClick),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
            modifier = Modifier.padding(Dimens.SpaceL),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            ) {
                Text(
                    text = stringResource(R.string.my_trips_when, dateLabel(trip.schedule.departureDate, today), time),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                EntryStatus(entry)
            }
            // Under the chips, so the whole route is read
            Text(
                text = route,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The chips of the row, one over the other so the route keeps its width. First the stage: for the
 * passenger the same chip as Inicio and Mi viaje; for the driver "N solicitudes" when some wait
 * for the answer, otherwise the state of the trip. Under it "Sin sincronizar" while the change is
 * only on the phone, the same pair Inicio and Mi viaje show.
 */
@Composable
private fun EntryStatus(entry: MyTripsEntry) {
    val stage = entry.stage
    val chipRes = stage?.chipRes
    val tone = stage?.chipTone
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
        when {
            chipRes != null && tone != null -> StatusChip(text = stringResource(chipRes), tone = tone)
            entry.pendingRequests > 0 -> StatusChip(
                text = pluralStringResource(R.plurals.my_trips_requests, entry.pendingRequests, entry.pendingRequests),
                tone = StatusTone.WARNING,
            )
            else -> TripStatusChip(entry.trip.status)
        }
        if (entry.isPendingSync) PendingSyncChip(textRes = R.string.common_pending_sync_short)
    }
}
