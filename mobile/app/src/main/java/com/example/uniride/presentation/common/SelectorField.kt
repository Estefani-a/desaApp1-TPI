package com.example.uniride.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.uniride.R
import com.example.uniride.domain.model.Shift
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Field to choose one value of a closed list: campus, shift, direction… (CONVENCIONES §7.4).
 *
 * @param anyLabel when not `null`, the list starts with this option, which selects `null` (for
 * filters: "Todas las sedes"). Forms that require a value leave it `null`.
 * @param placeholder gray text while nothing is chosen (only when [anyLabel] is `null`)
 * @param supportingText gray help line under the field, as "La ven tus compañeros de viaje" (A4)
 * @param optionLabel text of each option; it is composable so it can read strings.xml
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SelectorField(
    label: String,
    options: List<T>,
    selected: T?,
    onSelected: (T?) -> Unit,
    optionLabel: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    anyLabel: String? = null,
    error: String? = null,
    supportingText: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    @DrawableRes leadingIconRes: Int? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = when {
        selected != null -> optionLabel(selected)
        anyLabel != null -> anyLabel
        else -> placeholder.orEmpty()
    }
    val showsPlaceholder = selected == null && anyLabel == null

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {
                role = Role.DropdownList
                if (error != null) error(error)
            },
        ) {
            FieldLabel(label)
            FieldFrame(
                isFocused = expanded,
                isError = error != null,
                enabled = enabled,
                leadingIconRes = leadingIconRes,
                trailing = {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_down),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(end = Dimens.SpaceM)
                            .size(20.dp)
                            .rotate(if (expanded) 180f else 0f),
                    )
                },
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
            ) {
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = when {
                        showsPlaceholder -> MaterialTheme.colorScheme.outline
                        enabled -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            FieldSupportingLine(error = error, validMessage = null, supportingText = supportingText)
        }
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (anyLabel != null) {
                DropdownMenuItem(
                    text = { Text(anyLabel) },
                    onClick = {
                        onSelected(null)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SelectorFieldPreview() {
    UniRideTheme {
        SelectorField(
            label = "Turno",
            options = Shift.entries,
            selected = Shift.NOCHE,
            onSelected = {},
            optionLabel = { stringResource(it.labelRes) },
            anyLabel = stringResource(R.string.common_any),
        )
    }
}
