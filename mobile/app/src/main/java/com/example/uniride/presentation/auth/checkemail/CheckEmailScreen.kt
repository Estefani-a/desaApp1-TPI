package com.example.uniride.presentation.auth.checkemail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.presentation.auth.components.EmailSentLayout
import com.example.uniride.presentation.auth.components.rememberOpenEmailApp
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.theme.UniRideTheme

@Composable
fun CheckEmailRoute(
    onBack: () -> Unit,
    onGoToLogin: () -> Unit,
    viewModel: CheckEmailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val openEmailApp = rememberOpenEmailApp()
    val snackbar = LocalAppSnackbar.current
    val resentMessage = stringResource(R.string.auth_resend_link_sent)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                CheckEmailEffect.LinkResent -> snackbar?.show(resentMessage)
            }
        }
    }

    CheckEmailScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpenMailApp = openEmailApp,
        onGoToLogin = onGoToLogin,
    )
}

/** A5 Verificá tu correo (RF01). Instructs the student to open the activation link and allows resending it. */
@Composable
fun CheckEmailScreen(
    state: CheckEmailUiState,
    onAction: (CheckEmailAction) -> Unit,
    onBack: () -> Unit,
    onOpenMailApp: () -> Unit,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmailSentLayout(
        topBarTitle = stringResource(R.string.auth_activate_title),
        message = if (state.email.isNotBlank()) {
            stringResource(R.string.auth_check_email_message_with_address, state.email)
        } else {
            stringResource(R.string.auth_check_email_message)
        },
        resendSecondsLeft = state.resendSecondsLeft,
        isResending = state.isResending,
        isOffline = state.isOffline,
        errorMessage = state.errorMessageRes?.let { stringResource(it) },
        bottomLinkText = stringResource(R.string.auth_check_email_go_login),
        onBack = onBack,
        onOpenMailApp = onOpenMailApp,
        onResend = { onAction(CheckEmailAction.ResendActivation) },
        onBottomLinkClick = onGoToLogin,
        modifier = modifier,
    )
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun CheckEmailScreenPreview() {
    UniRideTheme {
        CheckEmailScreen(
            state = CheckEmailUiState(email = "nbenitez@uade.edu.ar", resendSecondsLeft = 59),
            onAction = {},
            onBack = {},
            onOpenMailApp = {},
            onGoToLogin = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun CheckEmailScreenResendEnabledPreview() {
    UniRideTheme {
        CheckEmailScreen(
            state = CheckEmailUiState(email = "nbenitez@uade.edu.ar"),
            onAction = {},
            onBack = {},
            onOpenMailApp = {},
            onGoToLogin = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun CheckEmailScreenOfflineErrorPreview() {
    UniRideTheme {
        CheckEmailScreen(
            state = CheckEmailUiState(
                email = "nbenitez@uade.edu.ar",
                errorMessageRes = R.string.common_error_no_connection,
                isOffline = true,
            ),
            onAction = {},
            onBack = {},
            onOpenMailApp = {},
            onGoToLogin = {},
        )
    }
}
