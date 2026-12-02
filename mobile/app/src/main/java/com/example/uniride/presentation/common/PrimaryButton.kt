package com.example.uniride.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.presentation.theme.ButtonShape
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Main action of a screen, at the bottom and full width (RNF01: in the lower half, at least
 * 48 dp). As in the guide: violet, 52 dp high, with corners of 14 dp (not a pill). While
 * [isLoading] it shows a spinner and ignores taps, so a form is not sent twice.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = ButtonShape,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.ControlHeight),
    ) {
        ButtonContent(text = text, isLoading = isLoading)
    }
}

/**
 * Second action next to or below the [PrimaryButton] ("Cancelar", "Reintentar"): the same shape
 * and height, outlined, with the text in ink.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    @DrawableRes iconRes: Int? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = ButtonShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.ControlHeight),
    ) {
        ButtonContent(text = text, isLoading = isLoading, iconRes = iconRes)
    }
}

@Composable
private fun ButtonContent(text: String, isLoading: Boolean, @DrawableRes iconRes: Int? = null) {
    if (isLoading) {
        CircularProgressIndicator(
            modifier = Modifier.size(Dimens.IconMedium),
            color = LocalContentColor.current,
            strokeWidth = 2.dp,
        )
    } else if (iconRes != null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The text already says the action: the icon is decorative
            Icon(painter = painterResource(iconRes), contentDescription = null, modifier = Modifier.size(Dimens.IconMedium))
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Preview(showBackground = true)
@Composable
private fun PrimaryButtonPreview() {
    UniRideTheme {
        Column(
            modifier = Modifier.padding(Dimens.SpaceL),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        ) {
            PrimaryButton(text = "Solicitar asiento", onClick = {})
            PrimaryButton(text = "Solicitar asiento", onClick = {}, isLoading = true)
            SecondaryButton(text = "Cancelar", onClick = {})
        }
    }
}
