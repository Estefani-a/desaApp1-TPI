package com.example.uniride.presentation.auth.login

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.presentation.auth.components.PasswordTextField
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.LabeledTextField
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.UniRideLogo
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors

@Composable
fun LoginRoute(
    onForgotPasswordClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onResendActivationClick: (email: String) -> Unit,
    onLoginSuccess: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                LoginEffect.NavigateToMain -> onLoginSuccess()
            }
        }
    }

    LightStatusBarIcons()

    LoginScreen(
        state = state,
        onAction = viewModel::onAction,
        onForgotPasswordClick = onForgotPasswordClick,
        onRegisterClick = onRegisterClick,
        onResendActivationClick = { onResendActivationClick(state.email.trim()) },
    )
}

/** The header of A2 is ink: while the login is shown, the icons of the status bar are white. */
@Composable
private fun LightStatusBarIcons() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val previous = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = previous }
    }
}

/**
 * A2 Login (RF01), as the high fidelity guide: the ink header with the logo and the headline, and
 * the white sheet with the form. Covers A2b (errors per field, button disabled), A2c (wrong
 * credentials, the password is cleared), A2d (account pending, "Reenviar enlace") and no
 * connection.
 */
@Composable
fun LoginScreen(
    state: LoginUiState,
    onAction: (LoginAction) -> Unit,
    onForgotPasswordClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onResendActivationClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = MaterialTheme.extendedColors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extended.heroSurface),
    ) {
        // Decoración/Login: violet circle and dotted route, behind the header
        Image(
            painter = painterResource(R.drawable.bg_login_decoration),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(modifier = Modifier.fillMaxSize()) {
            LoginHero(modifier = Modifier.statusBarsPadding())
            LoginSheet(
                state = state,
                onAction = onAction,
                onForgotPasswordClick = onForgotPasswordClick,
                onRegisterClick = onRegisterClick,
                onResendActivationClick = onResendActivationClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LoginHero(modifier: Modifier = Modifier) {
    val extended = MaterialTheme.extendedColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = Dimens.SpaceXl, end = Dimens.SpaceXl, top = 40.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        UniRideLogo(wordmarkColor = extended.onHeroSurface)
        Spacer(modifier = Modifier.height(Dimens.SpaceL))
        Text(
            text = stringResource(R.string.auth_headline),
            style = MaterialTheme.typography.headlineLarge,
            color = extended.onHeroSurface,
        )
        Text(
            text = stringResource(R.string.auth_login_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = extended.onHeroSurfaceVariant,
        )
    }
}

@Composable
private fun LoginSheet(
    state: LoginUiState,
    onAction: (LoginAction) -> Unit,
    onForgotPasswordClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onResendActivationClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetShape = MaterialTheme.shapes.extraLarge.copy(
        bottomStart = CornerSize(0.dp),
        bottomEnd = CornerSize(0.dp),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, sheetShape)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(start = Dimens.SpaceXl, end = Dimens.SpaceXl, top = 28.dp, bottom = Dimens.SpaceXl),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            Text(
                text = stringResource(R.string.auth_login_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.auth_login_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LoginNoticeBanner(
            notice = state.notice,
            isOffline = state.isOffline,
            email = state.email.trim(),
            isSubmitting = state.isSubmitting,
            onRetry = { onAction(LoginAction.Submit) },
            onResendActivationClick = onResendActivationClick,
        )

        EmailField(state = state, onAction = onAction)

        PasswordField(state = state, onAction = onAction)

        TextButton(
            onClick = onForgotPasswordClick,
            enabled = !state.isSubmitting,
            modifier = Modifier
                .align(Alignment.End)
                .heightIn(min = Dimens.MinTouchTarget),
        ) {
            Text(
                text = stringResource(R.string.auth_login_forgot_password),
                style = MaterialTheme.typography.labelMedium,
            )
        }

        PrimaryButton(
            text = stringResource(R.string.auth_login_submit),
            onClick = { onAction(LoginAction.Submit) },
            enabled = state.canSubmit,
            isLoading = state.isSubmitting,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.auth_login_no_account),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = onRegisterClick,
                enabled = !state.isSubmitting,
                contentPadding = PaddingValues(horizontal = Dimens.SpaceXs),
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
            ) {
                Text(
                    text = stringResource(R.string.auth_login_register),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun PasswordField(state: LoginUiState, onAction: (LoginAction) -> Unit) {
    PasswordTextField(
        value = state.password,
        onValueChange = { onAction(LoginAction.PasswordChanged(it)) },
        label = stringResource(R.string.auth_field_password_label),
        placeholder = stringResource(R.string.auth_field_password_placeholder),
        error = state.passwordErrorRes?.let { stringResource(it) },
        enabled = !state.isSubmitting,
        imeAction = ImeAction.Done,
        keyboardActions = KeyboardActions(onDone = { if (state.canSubmit) onAction(LoginAction.Submit) }),
        modifier = Modifier.onFocusLost { onAction(LoginAction.PasswordFocusLost) },
    )
}

@Composable
private fun EmailField(state: LoginUiState, onAction: (LoginAction) -> Unit) {
    LabeledTextField(
        value = state.email,
        onValueChange = { onAction(LoginAction.EmailChanged(it)) },
        label = stringResource(R.string.auth_login_email_label),
        placeholder = stringResource(R.string.auth_field_email_placeholder),
        error = state.emailErrorRes?.let { stringResource(it) },
        validMessage = if (state.isEmailVerified) stringResource(R.string.auth_login_email_verified) else null,
        enabled = !state.isSubmitting,
        leadingIconRes = R.drawable.ic_mail_outline,
        trailing = if (state.isEmailVerified) {
            {
                // The line below says the domain was verified: the check is decorative
                Icon(
                    painter = painterResource(R.drawable.ic_check_circle),
                    contentDescription = null,
                    tint = MaterialTheme.extendedColors.success,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(20.dp),
                )
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            autoCorrectEnabled = false,
        ),
        modifier = Modifier.onFocusLost { onAction(LoginAction.EmailFocusLost) },
    )
}

/**
 * Calls [onLost] when the field loses the focus while the user is on the screen (A2b: validation on
 * leaving each field). It ignores the first composition, which is unfocused, and the loss caused by
 * leaving the screen (for example "¿Olvidaste tu contraseña?" from an empty password): then the
 * destination is no longer resumed.
 */
@Composable
private fun Modifier.onFocusLost(onLost: () -> Unit): Modifier {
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

@Composable
private fun LoginNoticeBanner(
    notice: LoginNotice?,
    isOffline: Boolean,
    email: String,
    isSubmitting: Boolean,
    onRetry: () -> Unit,
    onResendActivationClick: () -> Unit,
) {
    when (notice) {
        LoginNotice.InvalidCredentials -> InlineFeedbackBanner(
            title = stringResource(R.string.auth_login_invalid_credentials_title),
            message = stringResource(R.string.auth_login_invalid_credentials),
            isError = true,
        )
        LoginNotice.NotActivated -> InlineFeedbackBanner(
            title = stringResource(R.string.auth_login_not_activated_title),
            message = stringResource(R.string.auth_login_not_activated, email),
            isError = false,
            iconRes = R.drawable.ic_mail_outline,
            actionLabel = stringResource(R.string.auth_login_resend_activation),
            onAction = onResendActivationClick,
            actionEnabled = !isSubmitting,
        )
        LoginNotice.NoConnection -> InlineFeedbackBanner(
            message = stringResource(R.string.auth_login_no_connection),
            isError = true,
            iconRes = R.drawable.ic_cloud_off,
            actionLabel = stringResource(R.string.common_retry),
            onAction = onRetry,
            actionEnabled = !isSubmitting,
        )
        is LoginNotice.Failed -> InlineFeedbackBanner(
            message = stringResource(notice.messageRes),
            isError = true,
        )
        // Without network the first login cannot work: it is said before trying
        null -> if (isOffline) {
            InlineFeedbackBanner(
                message = stringResource(R.string.auth_login_no_connection),
                isError = true,
                iconRes = R.drawable.ic_cloud_off,
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginScreenPreview() {
    UniRideTheme {
        LoginScreen(
            state = LoginUiState(email = "nbenitez@uade.edu.ar", password = "Secreta123", isEmailVerified = true),
            onAction = {},
            onForgotPasswordClick = {},
            onRegisterClick = {},
            onResendActivationClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginScreenValidationErrorPreview() {
    UniRideTheme {
        LoginScreen(
            state = LoginUiState(
                email = "nbenitez@gmail.com",
                emailErrorRes = R.string.auth_error_email_domain,
                passwordErrorRes = R.string.auth_error_password_blank,
            ),
            onAction = {},
            onForgotPasswordClick = {},
            onRegisterClick = {},
            onResendActivationClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginScreenInvalidCredentialsPreview() {
    UniRideTheme {
        LoginScreen(
            state = LoginUiState(
                email = "nbenitez@uade.edu.ar",
                isEmailVerified = true,
                notice = LoginNotice.InvalidCredentials,
            ),
            onAction = {},
            onForgotPasswordClick = {},
            onRegisterClick = {},
            onResendActivationClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginScreenNotActivatedPreview() {
    UniRideTheme {
        LoginScreen(
            state = LoginUiState(
                email = "nbenitez@uade.edu.ar",
                password = "Secreta123",
                isEmailVerified = true,
                notice = LoginNotice.NotActivated,
            ),
            onAction = {},
            onForgotPasswordClick = {},
            onRegisterClick = {},
            onResendActivationClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginScreenOfflinePreview() {
    UniRideTheme {
        LoginScreen(
            state = LoginUiState(email = "nbenitez@uade.edu.ar", notice = LoginNotice.NoConnection, isOffline = true),
            onAction = {},
            onForgotPasswordClick = {},
            onRegisterClick = {},
            onResendActivationClick = {},
        )
    }
}
