package com.example.uniride.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.FieldShape
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Inline message of the forms and screens, as the info box of B3 in the guide: light violet with
 * the info icon, or red with the error icon. TalkBack reads it as a polite live region.
 *
 * @param title optional bold first line, as the notices of A2c and A2d
 * @param iconRes icon that replaces the default one (info or error), for example the mail of A2d
 * @param actionLabel text of an optional action under the message ("Reenviar enlace", "Reintentar")
 */
@Composable
fun InlineFeedbackBanner(
    message: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    @DrawableRes iconRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val containerColor = if (isError) colors.errorContainer else colors.primaryContainer
    val contentColor = if (isError) colors.onErrorContainer else colors.onSurface
    val iconColor = if (isError) colors.error else colors.primary

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = FieldShape,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = Dimens.SpaceM),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // The message says it all: the icon is decorative
            Icon(
                painter = painterResource(
                    iconRes ?: if (isError) R.drawable.ic_error_outline else R.drawable.ic_info,
                ),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (title != null) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall)
                }
                Text(text = message, style = MaterialTheme.typography.bodyMedium)
                if (actionLabel != null && onAction != null) {
                    TextButton(
                        onClick = onAction,
                        enabled = actionEnabled,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun InlineFeedbackBannerErrorPreview() {
    UniRideTheme {
        InlineFeedbackBanner(message = "Correo o contraseña incorrectos.", isError = true)
    }
}

@Preview(showBackground = true)
@Composable
private fun InlineFeedbackBannerSuccessPreview() {
    UniRideTheme {
        InlineFeedbackBanner(message = "Perfil actualizado correctamente.", isError = false)
    }
}
