package com.example.uniride.presentation.auth.activate

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors

@Composable
fun ActivateAccountRoute(
    onActivated: () -> Unit,
    onGoToLogin: () -> Unit,
    viewModel: ActivateAccountViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ActivateAccountEffect.NavigateToMain -> onActivated()
            }
        }
    }

    ActivateAccountScreen(
        state = state,
        onAction = viewModel::onAction,
        onGoToLogin = onGoToLogin,
    )
}

/**
 * A6 Cuenta activada (RF01). Consumes the email deep link token: while it validates it shows a
 * spinner, then the big check with "Ingresar" and, if the link expired, the same layout with
 * "El enlace venció".
 */
@Composable
fun ActivateAccountScreen(
    state: ActivateAccountUiState,
    onAction: (ActivateAccountAction) -> Unit,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = state.content
    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            when (content) {
                ContentState.Loading, ContentState.Empty -> Unit
                is ContentState.Success -> BottomBar {
                    PrimaryButton(
                        text = stringResource(R.string.auth_activate_enter),
                        onClick = { onAction(ActivateAccountAction.Enter) },
                    )
                }
                is ContentState.Error -> BottomBar {
                    if (content.canRetry) {
                        PrimaryButton(
                            text = stringResource(R.string.common_retry),
                            onClick = { onAction(ActivateAccountAction.Retry) },
                        )
                        SecondaryButton(
                            text = stringResource(R.string.auth_activate_go_login),
                            onClick = onGoToLogin,
                        )
                    } else {
                        PrimaryButton(
                            text = stringResource(R.string.auth_activate_go_login),
                            onClick = onGoToLogin,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = Dimens.SpaceXl),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (content) {
                ContentState.Loading, ContentState.Empty -> {
                    CircularProgressIndicator()
                    Text(
                        text = stringResource(R.string.auth_activate_loading),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                is ContentState.Success -> ResultMessage(
                    iconRes = R.drawable.ic_check,
                    iconTint = MaterialTheme.extendedColors.success,
                    circleColor = MaterialTheme.extendedColors.successContainer,
                    titleRes = R.string.auth_activate_success_title,
                    messageRes = R.string.auth_activate_success,
                )
                is ContentState.Error -> ResultMessage(
                    iconRes = R.drawable.ic_error_outline,
                    iconTint = MaterialTheme.colorScheme.error,
                    circleColor = MaterialTheme.colorScheme.errorContainer,
                    titleRes = if (content.canRetry) {
                        R.string.auth_activate_failed_title
                    } else {
                        R.string.auth_activate_expired_title
                    },
                    messageRes = content.messageRes,
                )
            }
        }
    }
}

/** Big icon in a 96 dp circle, title and text, centered (A6). */
@Composable
private fun ResultMessage(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    circleColor: Color,
    @StringRes titleRes: Int,
    @StringRes messageRes: Int,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(96.dp)
            .background(circleColor, CircleShape),
    ) {
        Icon(
            painter = painterResource(iconRes),
            // Decorative: the title says it
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(Dimens.IconLarge),
        )
    }
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        text = stringResource(messageRes),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun BottomBar(content: @Composable () -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            modifier = Modifier.padding(Dimens.ScreenPadding),
        ) {
            content()
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ActivateAccountLoadingPreview() {
    UniRideTheme {
        ActivateAccountScreen(
            state = ActivateAccountUiState(content = ContentState.Loading),
            onAction = {},
            onGoToLogin = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ActivateAccountSuccessPreview() {
    UniRideTheme {
        ActivateAccountScreen(
            state = ActivateAccountUiState(content = ContentState.Success(Unit)),
            onAction = {},
            onGoToLogin = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ActivateAccountExpiredPreview() {
    UniRideTheme {
        ActivateAccountScreen(
            state = ActivateAccountUiState(
                content = ContentState.Error(
                    messageRes = R.string.auth_activate_invalid_token,
                    canRetry = false,
                ),
            ),
            onAction = {},
            onGoToLogin = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ActivateAccountNoConnectionPreview() {
    UniRideTheme {
        ActivateAccountScreen(
            state = ActivateAccountUiState(
                content = ContentState.Error(
                    messageRes = R.string.common_error_no_connection,
                    canRetry = true,
                ),
            ),
            onAction = {},
            onGoToLogin = {},
        )
    }
}
