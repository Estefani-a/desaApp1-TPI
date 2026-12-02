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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.presentation.auth.components.EmailSentLayout
import com.example.uniride.presentation.auth.components.rememberOpenEmailApp
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.LabeledTextField
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.UniRideTopBar
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

@Composable
fun ForgotPasswordRoute(
    onBack: () -> Unit,
    onBackToLogin: () -> Unit,
    viewModel: ForgotPasswordViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val openEmailApp = rememberOpenEmailApp()
    val snackbar = LocalAppSnackbar.current
    val resentMessage = stringResource(R.string.auth_resend_link_sent)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ForgotPasswordEffect.LinkResent -> snackbar?.show(resentMessage)
            }
        }
    }

    ForgotPasswordScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpenMailApp = openEmailApp,
        onBackToLogin = onBackToLogin,
    )
}

/**
 * A7 Recuperar contraseña and A8 Correo enviado (RF01). Requests a password reset email without
 * disclosing account existence: A8 says "si hay una cuenta asociada".
 */
@Composable
fun ForgotPasswordScreen(
    state: ForgotPasswordUiState,
    onAction: (ForgotPasswordAction) -> Unit,
    onBack: () -> Unit,
    onOpenMailApp: () -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isSent) {
        EmailSentLayout(
            topBarTitle = stringResource(R.string.auth_forgot_password_title),
            message = stringResource(R.string.auth_forgot_password_sent_message, state.email.trim()),
            resendSecondsLeft = state.resendSecondsLeft,
            isResending = state.isResending,
            isOffline = state.isOffline,
            errorMessage = state.generalErrorRes?.let { stringResource(it) },
            bottomLinkText = stringResource(R.string.auth_forgot_password_back_login),
            onBack = onBack,
            onOpenMailApp = onOpenMailApp,
            onResend = { onAction(ForgotPasswordAction.Resend) },
            onBottomLinkClick = onBackToLogin,
            modifier = modifier,
        )
    } else {
        RequestForm(state = state, onAction = onAction, onBack = onBack, modifier = modifier)
    }
}

@Composable
private fun RequestForm(
    state: ForgotPasswordUiState,
    onAction: (ForgotPasswordAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            UniRideTopBar(
                title = stringResource(R.string.auth_forgot_password_title),
                onBack = onBack,
                windowInsets = WindowInsets(0),
            )
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PrimaryButton(
                    text = stringResource(R.string.auth_forgot_password_submit),
                    onClick = { onAction(ForgotPasswordAction.Submit) },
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
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                    Text(
                        text = stringResource(R.string.auth_forgot_password_heading),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.auth_forgot_password_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                state.generalErrorRes?.let { errorRes ->
                    InlineFeedbackBanner(message = stringResource(errorRes), isError = true)
                }

                LabeledTextField(
                    value = state.email,
                    onValueChange = { onAction(ForgotPasswordAction.EmailChanged(it)) },
                    label = stringResource(R.string.auth_login_email_label),
                    placeholder = stringResource(R.string.auth_field_email_placeholder),
                    error = state.emailErrorRes?.let { stringResource(it) },
                    enabled = !state.isSubmitting,
                    leadingIconRes = R.drawable.ic_mail_outline,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                        autoCorrectEnabled = false,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onAction(ForgotPasswordAction.Submit) },
                    ),
                )
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ForgotPasswordScreenPreview() {
    UniRideTheme {
        ForgotPasswordScreen(
            state = ForgotPasswordUiState(email = "nbenitez@uade.edu.ar"),
            onAction = {},
            onBack = {},
            onOpenMailApp = {},
            onBackToLogin = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ForgotPasswordErrorOfflinePreview() {
    UniRideTheme {
        ForgotPasswordScreen(
            state = ForgotPasswordUiState(
                email = "nbenitez@gmail.com",
                emailErrorRes = R.string.auth_error_email_domain,
                isOffline = true,
            ),
            onAction = {},
            onBack = {},
            onOpenMailApp = {},
            onBackToLogin = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ForgotPasswordSentPreview() {
    UniRideTheme {
        ForgotPasswordScreen(
            state = ForgotPasswordUiState(
                email = "nbenitez@uade.edu.ar",
                isSent = true,
                resendSecondsLeft = 59,
            ),
            onAction = {},
            onBack = {},
            onOpenMailApp = {},
            onBackToLogin = {},
        )
    }
}
