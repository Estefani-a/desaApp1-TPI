package com.example.uniride.presentation.detail

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.common.DriverCard
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.common.RouteCard
import com.example.uniride.presentation.common.VehicleCard
import com.example.uniride.presentation.common.formatMoney
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/*
 * Pieces of B3 Detalle del viaje as in the high fidelity guide: the dark card of the route, the
 * cards of the driver and of the vehicle (with the plate hidden, RNF07) and the two data cards.
 */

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
