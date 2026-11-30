package com.example.uniride.presentation.auth.components

import androidx.annotation.StringRes
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.uniride.R
import com.example.uniride.domain.validation.EmailValidationError
import com.example.uniride.domain.validation.PasswordValidationError
import com.example.uniride.presentation.common.LabeledTextField

@StringRes
fun EmailValidationError.messageRes(): Int = when (this) {
    EmailValidationError.BLANK -> R.string.auth_error_email_blank
    EmailValidationError.INVALID_FORMAT -> R.string.auth_error_email_format
    EmailValidationError.INVALID_DOMAIN -> R.string.auth_error_email_domain
}

@StringRes
fun PasswordValidationError.messageRes(): Int = when (this) {
    PasswordValidationError.BLANK -> R.string.auth_error_password_blank
    PasswordValidationError.TOO_SHORT -> R.string.auth_error_password_short
    PasswordValidationError.TOO_LONG -> R.string.auth_error_password_long
    PasswordValidationError.MISSING_LETTER -> R.string.auth_error_password_letter
    PasswordValidationError.MISSING_DIGIT -> R.string.auth_error_password_digit
}

/**
 * Password field of the guide (A2): the lock on the left and the eye that shows or hides the
 * password on the right, with its contentDescription (RF01, RNF01).
 */
@Composable
fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    supportingText: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var visible by rememberSaveable { mutableStateOf(false) }

    LabeledTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        error = error,
        supportingText = supportingText,
        placeholder = placeholder,
        enabled = enabled,
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = keyboardActions,
        leadingIconRes = R.drawable.ic_lock,
        trailing = {
            IconButton(onClick = { visible = !visible }, enabled = enabled) {
                Icon(
                    painter = painterResource(
                        if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                    ),
                    contentDescription = stringResource(
                        if (visible) R.string.auth_password_hide else R.string.auth_password_show,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        modifier = modifier,
    )
}

/**
 * Calls [onLost] when the field loses the focus while the user is on the screen (A2b and A3: validation on
 * leaving each field). It ignores the first composition, which is unfocused, and the loss caused by
 * leaving the screen (for example "¿Olvidaste tu contraseña?" from an empty password): then the
 * destination is no longer resumed.
 */
@Composable
internal fun Modifier.onFocusLost(onLost: () -> Unit): Modifier {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var hadFocus by remember { mutableStateOf(false) }
    return onFocusChanged { focus ->
        if (focus.isFocused) {
            hadFocus = true
        } else if (hadFocus) {
            hadFocus = false
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) onLost()
        }
    }
}
