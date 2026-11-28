package com.example.uniride.presentation.common

import com.example.uniride.R
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.FieldShape
import com.example.uniride.presentation.theme.PillShape
import com.example.uniride.presentation.theme.UniRideTheme

/** Look of a [SegmentedControl]: full width (the direction of B1) or compact pill (the mode). */
enum class SegmentedStyle { FULL_WIDTH, COMPACT }

/**
 * Segmented control of the guide (B1): a light container with a border and the chosen option
 * in ink with white text. Used for Pasajero / Conductor and Vuelta a casa / Ida a la sede.
 * Each option is a radio button for TalkBack, at least 48 dp high.
 *
 * @param description what the group chooses, read by TalkBack ("Modo de uso")
 * @param showSelectedCheck draws a check before the chosen option, as the mode of A4
 */
@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    optionLabel: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    style: SegmentedStyle = SegmentedStyle.FULL_WIDTH,
    description: String? = null,
    showSelectedCheck: Boolean = false,
) {
    val outerShape: Shape = if (style == SegmentedStyle.COMPACT) PillShape else FieldShape
    val innerShape: Shape = if (style == SegmentedStyle.COMPACT) PillShape else MaterialTheme.shapes.small
    Surface(
        shape = outerShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .then(if (style == SegmentedStyle.FULL_WIDTH) Modifier.fillMaxWidth() else Modifier)
            .semantics { if (description != null) contentDescription = description },
    ) {
        Row(modifier = Modifier.selectableGroup().padding(Dimens.SpaceXs)) {
            options.forEach { option ->
                val isSelected = option == selected
                Surface(
                    shape = innerShape,
                    color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .then(if (style == SegmentedStyle.FULL_WIDTH) Modifier.weight(1f) else Modifier)
                        .heightIn(min = if (style == SegmentedStyle.FULL_WIDTH) 44.dp else 40.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(option) },
                        ),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = if (style == SegmentedStyle.COMPACT) 14.dp else Dimens.SpaceS),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // The radio role already says it is selected: the check is decorative
                            if (showSelectedCheck && isSelected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(Dimens.IconSmall),
                                )
                            }
                            Text(
                                text = optionLabel(option),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SegmentedControlPreview() {
    UniRideTheme {
        Column(Modifier.padding(Dimens.SpaceL)) {
            SegmentedControl(
                options = listOf("Pasajero", "Conductor"),
                selected = "Pasajero",
                onSelect = {},
                optionLabel = { it },
                style = SegmentedStyle.COMPACT,
            )
            Box(Modifier.width(Dimens.SpaceL).heightIn(min = Dimens.SpaceL))
            SegmentedControl(
                options = listOf("Vuelta a casa", "Ida a la sede"),
                selected = "Vuelta a casa",
                onSelect = {},
                optionLabel = { it },
            )
        }
    }
}
