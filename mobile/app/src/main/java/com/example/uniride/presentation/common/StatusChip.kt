package com.example.uniride.presentation.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.PillShape
import com.example.uniride.presentation.theme.UniRideExtendedColors
import com.example.uniride.presentation.theme.extendedColors
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Meaning of a [StatusChip]. Each tone is a pair of colors of the theme. [POSITIVE] is the ink of
 * what is confirmed; [SUCCESS] the green of the guide for what is free or verified ("2 libres").
 */
enum class StatusTone { NEUTRAL, INFO, POSITIVE, SUCCESS, WARNING, NEGATIVE }

/**
 * Pill with a state, as in the guide: "2 libres" (green with the people icon), "Confirmado",
 * "Pendiente", "Pendiente de sincronizar"… With [outlined] it only has a border; with [dashed]
 * the border is dashed, the mark of the guide for what is not synced yet. It is not clickable.
 * The meaning is always in the [text], never only in the color (RNF01).
 */
@Composable
fun StatusChip(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    outlined: Boolean = false,
    dashed: Boolean = false,
) {
    val (container, content) = MaterialTheme.colorScheme.colorsFor(tone, MaterialTheme.extendedColors)
    val lineColor = if (outlined || dashed) MaterialTheme.colorScheme.onSurfaceVariant else content
    Surface(
        color = if (outlined || dashed) MaterialTheme.colorScheme.surfaceContainerLowest else container,
        contentColor = if (outlined || dashed) MaterialTheme.colorScheme.onSurface else content,
        shape = PillShape,
        border = if (outlined && !dashed) BorderStroke(1.dp, lineColor) else null,
        modifier = modifier.then(if (dashed) Modifier.dashedPillBorder(lineColor) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = Dimens.SpaceXs),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconXs),
                )
            }
            Text(text = text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

// Drawn over the content: the Surface paints its background on top of anything drawn behind it
private fun Modifier.dashedPillBorder(color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = 1.5.dp.toPx()
    val radius = size.height / 2
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}

@Composable
fun TripStatusChip(status: TripStatus, modifier: Modifier = Modifier) {
    StatusChip(text = stringResource(status.labelRes), tone = status.tone, modifier = modifier)
}

@Composable
fun ReservationStatusChip(status: ReservationStatus, modifier: Modifier = Modifier) {
    StatusChip(text = stringResource(status.labelRes), tone = status.tone, modifier = modifier)
}

/** "Pendiente de sincronizar" (or the short [textRes]): the change is saved on the phone and goes out with connection. */
@Composable
fun PendingSyncChip(
    modifier: Modifier = Modifier,
    @StringRes textRes: Int = R.string.common_pending_sync,
) {
    StatusChip(
        text = stringResource(textRes),
        tone = StatusTone.NEUTRAL,
        iconRes = R.drawable.ic_schedule,
        dashed = true,
        modifier = modifier,
    )
}

private fun ColorScheme.colorsFor(tone: StatusTone, extended: UniRideExtendedColors): Pair<Color, Color> = when (tone) {
    StatusTone.NEUTRAL -> surfaceContainerHighest to onSurfaceVariant
    StatusTone.INFO -> secondaryContainer to onSecondaryContainer
    // The guide marks what is confirmed with the dark ink, like the selected options
    StatusTone.POSITIVE -> secondary to onSecondary
    StatusTone.SUCCESS -> extended.successContainer to extended.onSuccessContainer
    StatusTone.WARNING -> extended.warningContainer to extended.onWarningContainer
    StatusTone.NEGATIVE -> errorContainer to onErrorContainer
}

@Preview(showBackground = true)
@Composable
private fun StatusChipPreview() {
    UniRideTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            TripStatusChip(TripStatus.ABIERTO)
            ReservationStatusChip(ReservationStatus.PENDIENTE)
            PendingSyncChip()
            StatusChip(text = "2 libres", tone = StatusTone.SUCCESS, iconRes = R.drawable.ic_users)
        }
    }
}
