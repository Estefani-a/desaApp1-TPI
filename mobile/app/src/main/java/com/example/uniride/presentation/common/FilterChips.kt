package com.example.uniride.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.FieldShape
import com.example.uniride.presentation.theme.PillShape
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Filter chip of the guide (B1): a pill with a violet border and text and an arrow down, that
 * opens the options of the filter. With a value chosen ([selected]) it is filled in light violet.
 *
 * @param selectedDescription what TalkBack says when a value is chosen ("Filtro activo")
 */
@Composable
fun FilterDropdownChip(
    label: String,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedDescription: String? = null,
) {
    Surface(
        onClick = onClick,
        shape = PillShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        // A clickable Surface already keeps a touch target of 48 dp
        modifier = modifier
            .semantics {
                role = Role.DropdownList
                if (selected && selectedDescription != null) stateDescription = selectedDescription
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = Dimens.SpaceS, bottom = Dimens.SpaceS),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
            Icon(
                painter = painterResource(R.drawable.ic_chevron_down),
                contentDescription = null,
                modifier = Modifier
                    .size(Dimens.IconSmall)
                    .rotate(if (expanded) 180f else 0f),
            )
        }
    }
}

/**
 * Square button with the sliders that sits before the filter chips (B1). Without [onClick] it is
 * only the visual start of the row and TalkBack skips it.
 */
@Composable
fun FiltersButton(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_sliders),
                contentDescription = if (onClick != null) contentDescription else null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = FieldShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
            modifier = modifier,
            content = content,
        )
    } else {
        Surface(
            shape = FieldShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
            modifier = modifier,
            content = content,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FilterChipsPreview() {
    UniRideTheme {
        Row(
            modifier = Modifier.padding(Dimens.SpaceL),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FiltersButton(contentDescription = "Filtros", onClick = {})
            FilterDropdownChip(label = "Sede Monserrat", selected = true, expanded = false, onClick = {})
            FilterDropdownChip(label = "Turno", selected = false, expanded = false, onClick = {})
        }
    }
}
