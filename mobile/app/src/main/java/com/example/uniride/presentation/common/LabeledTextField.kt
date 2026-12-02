package com.example.uniride.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.FieldShape
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors

/**
 * Text field of the guide: the label above the field (Label/M), a field of 52 dp with an optional
 * icon on each side and corners of 12 dp (violet border with focus), and below it a line of help
 * or validation with its icon (CONVENCIONES §7.1: the UiState has one `xxxError` per field).
 *
 * The bottom line shows, in this order: the [error] (red), the [validMessage] (green shield, as
 * "Dominio @uade.edu.ar verificado") or the [supportingText] (gray).
 *
 * @param trailing action or icon on the right (show the password, a check…). An actionable one
 * brings its own `contentDescription`.
 */
@Composable
fun LabeledTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    supportingText: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    @DrawableRes leadingIconRes: Int? = null,
    trailing: (@Composable () -> Unit)? = null,
    validMessage: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val textColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (error != null) error(error) },
        // The label and the help line are inside the decoration, so TalkBack reads them with the field
        decorationBox = { innerTextField ->
            Column {
                FieldLabel(label)
                FieldFrame(
                    isFocused = isFocused,
                    isError = error != null,
                    enabled = enabled,
                    leadingIconRes = leadingIconRes,
                    trailing = trailing,
                    multiLine = !singleLine,
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                        innerTextField()
                    }
                }
                FieldSupportingLine(error = error, validMessage = validMessage, supportingText = supportingText)
            }
        },
    )
}

/** Label of a field of the guide, above the field. */
@Composable
internal fun FieldLabel(label: String, modifier: Modifier = Modifier) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(bottom = 6.dp),
    )
}

/**
 * Box of a field of the guide: white, 52 dp high, corners of 12 dp, the border violet with focus
 * and red with an error. Shared by [LabeledTextField] and [SelectorField].
 */
@Composable
internal fun FieldFrame(
    isFocused: Boolean,
    isError: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIconRes: Int? = null,
    trailing: (@Composable () -> Unit)? = null,
    multiLine: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val borderColor = when {
        isError -> colors.error
        isFocused -> colors.primary
        else -> colors.outlineVariant
    }
    Row(
        verticalAlignment = if (multiLine) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.ControlHeight)
            .clip(FieldShape)
            .background(if (enabled) colors.surfaceContainerLowest else colors.surfaceContainer)
            .border(if (isFocused || isError) 1.5.dp else 1.dp, borderColor, FieldShape)
            .padding(
                start = if (leadingIconRes != null) 14.dp else Dimens.SpaceL,
                end = if (trailing != null) Dimens.SpaceXs else Dimens.SpaceL,
                top = if (multiLine) 14.dp else 0.dp,
                bottom = if (multiLine) 14.dp else 0.dp,
            ),
    ) {
        if (leadingIconRes != null) {
            // The label already says what the field is: the icon is decorative
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        content()
        if (trailing != null) trailing()
    }
}

/** Line under a field: error, validation or help, each with its color and icon. */
@Composable
internal fun FieldSupportingLine(error: String?, validMessage: String?, supportingText: String?) {
    val (text, iconRes, color) = when {
        error != null -> Triple(error, R.drawable.ic_error_outline, MaterialTheme.colorScheme.error)
        validMessage != null -> Triple(validMessage, R.drawable.ic_shield_check, MaterialTheme.extendedColors.success)
        supportingText != null -> Triple(supportingText, null, MaterialTheme.colorScheme.onSurfaceVariant)
        else -> return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
        modifier = Modifier.padding(top = 6.dp),
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(Dimens.IconXs),
            )
        }
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Preview(showBackground = true)
@Composable
private fun LabeledTextFieldPreview() {
    UniRideTheme {
        Column(
            modifier = Modifier.padding(Dimens.SpaceL),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            LabeledTextField(
                value = "nbenitez@uade.edu.ar",
                onValueChange = {},
                label = "Email institucional",
                leadingIconRes = R.drawable.ic_mail_outline,
                validMessage = "Dominio @uade.edu.ar verificado",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            LabeledTextField(
                value = "lfernandez@gmail.com",
                onValueChange = {},
                label = "Correo institucional",
                leadingIconRes = R.drawable.ic_mail_outline,
                error = "Usá tu correo @uade.edu.ar",
            )
            LabeledTextField(
                value = "",
                onValueChange = {},
                label = "Teléfono",
                placeholder = "11 5555-1234",
                supportingText = "Solo lo ve quien viaje con vos",
            )
        }
    }
}
