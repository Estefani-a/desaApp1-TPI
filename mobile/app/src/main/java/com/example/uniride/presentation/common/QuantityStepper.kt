package com.example.uniride.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.FieldShape
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Stepper "− 3 +" of the guide (C2, seats): the label above, and a field of 52 dp with a round
 * button on each side (48 dp to touch) and the value in the middle. The minus button is disabled
 * at [min] and the plus button at [max], so the value never leaves the range.
 *
 * @param decreaseDescription what the minus button does for TalkBack ("Menos lugares")
 * @param increaseDescription what the plus button does for TalkBack ("Más lugares")
 */
@Composable
fun QuantityStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        FieldLabel(label)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.ControlHeight)
                .clip(FieldShape)
                .background(if (enabled) colors.surfaceContainerLowest else colors.surfaceContainer)
                .border(1.dp, if (error != null) colors.error else colors.outlineVariant, FieldShape),
        ) {
            StepperButton(
                iconRes = R.drawable.ic_minus,
                description = decreaseDescription,
                enabled = enabled && value > min,
                onClick = { onValueChange((value - 1).coerceIn(min, max)) },
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "$label: $value" },
            )
            StepperButton(
                iconRes = R.drawable.ic_plus,
                description = increaseDescription,
                enabled = enabled && value < max,
                onClick = { onValueChange((value + 1).coerceIn(min, max)) },
            )
        }
        FieldSupportingLine(error = error, validMessage = null, supportingText = null)
    }
}

@Composable
private fun StepperButton(
    @DrawableRes iconRes: Int,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    // The touch target is 48 dp; the round shape is drawn inside it
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(Dimens.MinTouchTarget)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun QuantityStepperPreview() {
    UniRideTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            modifier = Modifier.padding(Dimens.SpaceL),
        ) {
            QuantityStepper("Lugares (1 a 4)", 3, 1, 4, {}, "Menos lugares", "Más lugares", Modifier.weight(1f))
            QuantityStepper("Lugares (1 a 4)", 4, 1, 4, {}, "Menos lugares", "Más lugares", Modifier.weight(1f))
        }
    }
}
