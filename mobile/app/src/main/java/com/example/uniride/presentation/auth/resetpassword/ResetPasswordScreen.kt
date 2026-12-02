package com.example.uniride.presentation.auth.resetpassword

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.presentation.auth.components.PasswordChecklist
import com.example.uniride.presentation.auth.components.PasswordTextField
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.UniRideTopBar
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

@Composable
fun ResetPasswordRoute(
    onGoToLogin: () -> Unit,
    onRequestNewLink: () -> Unit,
    viewModel: ResetPasswordViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = LocalAppSnackbar.current
    val updatedMessage = stringResource(R.string.auth_reset_password_updated)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ResetPasswordEffect.PasswordUpdated -> {
                    // The snackbar lives in the shell, so it stays on screen over the login
                    snackbar?.show(updatedMessage)
                    onGoToLogin()
                }
            }
        }
    }

    ResetPasswordScreen(
        state = state,
        onAction = viewModel::onAction,
        onClose = onGoToLogin,
        onRequestNewLink = onRequestNewLink,
    )
}

/** A9 Nueva contraseña (RF01). Sets a new password using the deep link reset token. */
@Composable
fun ResetPasswordScreen(
    state: ResetPasswordUiState,
    onAction: (ResetPasswordAction) -> Unit,
    onClose: () -> Unit,
    onRequestNewLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            UniRideTopBar(
                title = stringResource(R.string.auth_reset_password_title),
                onBack = onClose,
                navigationIconRes = R.drawable.ic_close,
                navigationDescription = stringResource(R.string.common_close),
                windowInsets = WindowInsets(0),
            )
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PrimaryButton(
                    text = stringResource(R.string.auth_reset_password_submit),
                    onClick = { onAction(ResetPasswordAction.Submit) },
                    isLoading = state.isSubmitting,
                    modifier = Modifier.padding(Dimens.ScreenPadding),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            if (state.isOffline) {
                OfflineBanner(lastUpdatedAt = null)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
            ) {
                Text(
                    text = stringResource(R.string.auth_reset_password_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                state.generalErrorRes?.let { errorRes ->
                    if (state.isLinkInvalid) {
                        InlineFeedbackBanner(
                            message = stringResource(errorRes),
                            isError = true,
                            actionLabel = stringResource(R.string.auth_reset_password_request_new),
                            onAction = onRequestNewLink,
                        )
                    } else {
                        InlineFeedbackBanner(message = stringResource(errorRes), isError = true)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
                    PasswordTextField(
                        value = state.newPassword,
                        onValueChange = { onAction(ResetPasswordAction.NewPasswordChanged(it)) },
                        label = stringResource(R.string.auth_field_new_password_label),
                        placeholder = stringResource(R.string.auth_field_password_placeholder),
                        error = state.passwordErrorRes?.let { stringResource(it) },
                        enabled = !state.isSubmitting,
                        imeAction = ImeAction.Next,
                    )
                    PasswordChecklist(met = state.metPasswordRequirements)
                }

                PasswordTextField(
                    value = state.confirmPassword,
                    onValueChange = { onAction(ResetPasswordAction.ConfirmPasswordChanged(it)) },
                    label = stringResource(R.string.auth_field_repeat_password_label),
                    placeholder = stringResource(R.string.auth_field_password_placeholder),
                    error = state.confirmPasswordErrorRes?.let { stringResource(it) },
                    enabled = !state.isSubmitting,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = { onAction(ResetPasswordAction.Submit) },
                    ),
                )
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ResetPasswordScreenPreview() {
    UniRideTheme {
        ResetPasswordScreen(
            state = ResetPasswordUiState(newPassword = "NuevaClave1", confirmPassword = "NuevaClave1"),
            onAction = {},
            onClose = {},
            onRequestNewLink = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ResetPasswordEmptyPreview() {
    UniRideTheme {
        ResetPasswordScreen(
            state = ResetPasswordUiState(newPassword = "abc"),
            onAction = {},
            onClose = {},
            onRequestNewLink = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ResetPasswordInvalidLinkOfflinePreview() {
    UniRideTheme {
        ResetPasswordScreen(
            state = ResetPasswordUiState(
                generalErrorRes = R.string.auth_reset_password_invalid_token,
                isLinkInvalid = true,
                isOffline = true,
            ),
            onAction = {},
            onClose = {},
            onRequestNewLink = {},
        )
    }
}
