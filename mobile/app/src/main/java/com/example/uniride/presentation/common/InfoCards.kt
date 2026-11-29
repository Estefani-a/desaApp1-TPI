package com.example.uniride.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uniride.R
import com.example.uniride.domain.model.Participant
import com.example.uniride.domain.model.TripVehicle
import com.example.uniride.presentation.common.InitialsAvatar
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.StatusTone
import com.example.uniride.presentation.common.formatRating
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.extendedColors

/** White card with the border of the guide, the base of the driver, vehicle and data cards. */
@Composable
fun InfoCard(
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
 * "Verificado" pill. The phone and the call buttons are only in the card of B6 (accepted, RNF07).
 */
@Composable
fun DriverCard(driver: Participant, modifier: Modifier = Modifier) {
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
fun VehicleCard(vehicle: TripVehicle, modifier: Modifier = Modifier) {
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
                    .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.medium),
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
fun PlateBadge(plate: String?, modifier: Modifier = Modifier) {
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

