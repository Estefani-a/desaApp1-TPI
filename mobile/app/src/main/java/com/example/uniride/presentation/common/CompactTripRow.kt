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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.usecase.trip.MyTripsEntry
import com.example.uniride.presentation.common.PendingSyncChip
import com.example.uniride.presentation.common.ReservationStatusChip
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.TripStatusChip
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.common.tone
import com.example.uniride.presentation.theme.Dimens
import java.time.LocalDate

/** One trip: "Hoy · 22:15", "Sede Monserrat → Caballito" (with the seats, for the driver) and the state. */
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            modifier = Modifier.padding(Dimens.SpaceL),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.my_trips_when, dateLabel(trip.schedule.departureDate, today), time),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = route,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            EntryStatus(entry)
        }
    }
}

/** What is not synced yet says so first; then the trip if it was cancelled, or the reservation. */
@Composable
private fun EntryStatus(entry: MyTripsEntry) {
    val reservationStatus = entry.reservationStatus
    when {
        entry.isPendingSync -> PendingSyncChip(textRes = R.string.common_pending_sync_short)
        reservationStatus == null || entry.trip.status == TripStatus.CANCELADO || entry.trip.status == TripStatus.FINALIZADO ->
            TripStatusChip(entry.trip.status)
        // B10 says "Confirmado" for an accepted reservation, like B5; the driver's panel keeps "Aceptada"
        reservationStatus == ReservationStatus.ACEPTADA ->
            StatusChip(text = stringResource(R.string.my_trips_passenger_confirmed), tone = reservationStatus.tone)
        else -> ReservationStatusChip(reservationStatus)
    }
}
