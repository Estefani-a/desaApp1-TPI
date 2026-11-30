package com.example.uniride.presentation.push

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.repository.NotificationPromptReason
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Shell-hosted contextual `POST_NOTIFICATIONS` prompt (RNF08, Android 13+).
 *
 * Triggered by domain events (requesting a seat in `TripDetailViewModel` or publishing a trip in
 * `PublishTripViewModel`), never on app launch or login. Declining never blocks any flow, posts
 * refusal feedback to the shell snackbar (CONVENCIONES §7.7), and is persisted at device level.
 */
@Composable
fun NotificationPermissionPrompt(
    viewModel: NotificationPermissionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> viewModel.onAction(NotificationPermissionAction.SystemResult(granted)) },
    )

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                NotificationPermissionEffect.LaunchSystemRequest ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
            }
        }
    }

    val reason = state.pendingReason ?: return
    val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

    if (!needsRuntimePermission) {
        LaunchedEffect(reason) {
            viewModel.onAction(NotificationPermissionAction.AlreadyGrantedOrNotRequired)
        }
        return
    }

    NotificationPermissionDialog(
        rationaleRes = reason.rationaleRes,
        onConfirm = { viewModel.onAction(NotificationPermissionAction.Confirm) },
        onDismiss = { viewModel.onAction(NotificationPermissionAction.Dismiss) },
    )
}

@get:StringRes
private val NotificationPromptReason.rationaleRes: Int
    get() = when (this) {
        NotificationPromptReason.SEAT_REQUESTED -> R.string.push_permission_passenger_rationale
        NotificationPromptReason.TRIP_PUBLISHED -> R.string.push_permission_driver_rationale
    }

@Composable
internal fun NotificationPermissionDialog(
    @StringRes rationaleRes: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.push_permission_title)) },
        text = { Text(stringResource(rationaleRes)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.push_permission_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.push_permission_not_now))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun NotificationPermissionPassengerPreview() {
    UniRideTheme {
        NotificationPermissionDialog(
            rationaleRes = R.string.push_permission_passenger_rationale,
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun NotificationPermissionDriverPreview() {
    UniRideTheme {
        NotificationPermissionDialog(
            rationaleRes = R.string.push_permission_driver_rationale,
            onConfirm = {},
            onDismiss = {},
        )
    }
}
