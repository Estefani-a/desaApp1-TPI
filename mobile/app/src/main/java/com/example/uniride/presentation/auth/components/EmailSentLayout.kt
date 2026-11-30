package com.example.uniride.presentation.auth.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.common.UniRideTopBar
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Shared layout of A5 (Verificá tu correo) and A8 (Recuperar · correo enviado): top bar, the
 * illustration, "Revisá tu correo" with its text, and at the bottom "Abrir app de correo", the
 * "Reenviar enlace (0:59)" with its countdown and a link-style button that goes to the login.
 */
@Composable
fun EmailSentLayout(
    topBarTitle: String,
    message: String,
    resendSecondsLeft: Int,
    isResending: Boolean,
    isOffline: Boolean,
    errorMessage: String?,
    bottomLinkText: String,
    onBack: () -> Unit,
    onOpenMailApp: () -> Unit,
    onResend: () -> Unit,
    onBottomLinkClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            UniRideTopBar(title = topBarTitle, onBack = onBack, windowInsets = WindowInsets(0))
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                    modifier = Modifier.padding(Dimens.ScreenPadding),
                ) {
                    PrimaryButton(text = stringResource(R.string.auth_open_mail_app), onClick = onOpenMailApp)
                    SecondaryButton(
                        text = if (resendSecondsLeft > 0) {
                            stringResource(R.string.auth_resend_link_countdown, formatCountdown(resendSecondsLeft))
                        } else {
                            stringResource(R.string.auth_resend_link)
                        },
                        onClick = onResend,
                        enabled = resendSecondsLeft == 0,
                        isLoading = isResending,
                    )
                    TextButton(
                        onClick = onBottomLinkClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouchTarget),
                    ) {
                        Text(text = bottomLinkText, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            if (isOffline) {
                OfflineBanner(lastUpdatedAt = null)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.SpaceXl, vertical = Dimens.SpaceXl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
            ) {
                MailIllustration(modifier = Modifier.padding(top = Dimens.SpaceXxl))
                Text(
                    text = stringResource(R.string.auth_check_email_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (errorMessage != null) {
                    InlineFeedbackBanner(message = errorMessage, isError = true)
                }
            }
        }
    }
}

/** Illustration of the mockup (200 x 150): the envelope in a soft violet panel. */
@Composable
private fun MailIllustration(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = 200.dp, height = 150.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(24.dp)),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mail_outline),
            // Decorative: the title below says it
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp),
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun EmailSentLayoutPreview() {
    UniRideTheme {
        EmailSentLayout(
            topBarTitle = "Activar cuenta",
            message = "Enviamos un enlace de activación a nbenitez@uade.edu.ar. Tu cuenta queda pendiente hasta que lo abras.",
            resendSecondsLeft = 59,
            isResending = false,
            isOffline = false,
            errorMessage = null,
            bottomLinkText = "Ya la activé, ingresar",
            onBack = {},
            onOpenMailApp = {},
            onResend = {},
            onBottomLinkClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun EmailSentLayoutOfflineErrorPreview() {
    UniRideTheme {
        EmailSentLayout(
            topBarTitle = "Recuperar contraseña",
            message = "Si hay una cuenta asociada a nbenitez@uade.edu.ar, vas a recibir un enlace para crear una nueva contraseña.",
            resendSecondsLeft = 0,
            isResending = false,
            isOffline = true,
            errorMessage = "No hay conexión a internet. Revisá tu red y volvé a intentar.",
            bottomLinkText = "Volver a iniciar sesión",
            onBack = {},
            onOpenMailApp = {},
            onResend = {},
            onBottomLinkClick = {},
        )
    }
}
