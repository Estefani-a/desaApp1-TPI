package com.example.uniride.presentation.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ContentStateHost
import com.example.uniride.presentation.common.EmptyState
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.LabeledTextField
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.ProfileForm
import com.example.uniride.presentation.common.SegmentedControl
import com.example.uniride.presentation.common.SelectorField
import com.example.uniride.presentation.common.UniRideTopBar
import com.example.uniride.presentation.common.VehicleFieldsGrid
import com.example.uniride.presentation.common.labelRes
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors

@Composable
fun EditProfileRoute(
    onBack: () -> Unit,
    viewModel: EditProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = LocalAppSnackbar.current
    val savedMessage = stringResource(R.string.profile_saved_snackbar)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                EditProfileEffect.Saved -> {
                    // The snackbar lives in the shell, so it outlasts this screen
                    snackbar?.show(savedMessage)
                    onBack()
                }
                EditProfileEffect.NavigateBack -> onBack()
            }
        }
    }

    BackHandler { viewModel.onAction(EditProfileAction.Back) }

    EditProfileScreen(state = state, onAction = viewModel::onAction)
}

/**
 * D2 Editar perfil y vehículo (RF01), with the same fields as A4: name, email (shown, not
 * editable), phone, career, mode with the segmented control and the vehicle (required for the
 * driver, optional for both). "Guardar cambios" goes at the bottom.
 */
@Composable
fun EditProfileScreen(
    state: EditProfileUiState,
    onAction: (EditProfileAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val data = (state.content as? ContentState.Success)?.data

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            UniRideTopBar(
                title = stringResource(R.string.profile_edit_title),
                onBack = { onAction(EditProfileAction.Back) },
                windowInsets = WindowInsets(0),
            )
        },
        bottomBar = {
            if (data != null) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrimaryButton(
                        text = stringResource(R.string.profile_save_action),
                        onClick = { onAction(EditProfileAction.Save) },
                        isLoading = state.isSaving,
                        modifier = Modifier.padding(Dimens.ScreenPadding),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            if (state.isOffline) {
                OfflineBanner(
                    lastUpdatedAt = null,
                    message = stringResource(R.string.profile_edit_offline_message),
                )
            }
            ContentStateHost(
                state = state.content,
                modifier = Modifier.weight(1f),
                empty = {
                    EmptyState(
                        title = stringResource(R.string.profile_empty_title),
                        message = stringResource(R.string.profile_empty_message),
                    )
                },
            ) { formData ->
                EditProfileForm(data = formData, state = state, onAction = onAction)
            }
        }
    }
}

@Composable
private fun EditProfileForm(
    data: EditProfileData,
    state: EditProfileUiState,
    onAction: (EditProfileAction) -> Unit,
) {
    val enabled = !state.isSaving
    val form = data.form

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
    ) {
        state.errorMessageRes?.let { messageRes ->
            InlineFeedbackBanner(message = stringResource(messageRes), isError = true)
        }

        LabeledTextField(
            value = form.fullName,
            onValueChange = { onAction(EditProfileAction.FullNameChanged(it)) },
            label = stringResource(R.string.auth_field_full_name_label),
            error = form.fullNameErrorRes?.let { stringResource(it) },
            enabled = enabled,
            leadingIconRes = R.drawable.ic_person,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        )

        // The email identifies the UADE account: shown disabled, never sent
        LabeledTextField(
            value = data.email,
            onValueChange = {},
            label = stringResource(R.string.auth_login_email_label),
            enabled = false,
            leadingIconRes = R.drawable.ic_mail_outline,
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_shield_check),
                    contentDescription = stringResource(R.string.profile_verified_email_description),
                    tint = MaterialTheme.extendedColors.success,
                    modifier = Modifier
                        .padding(end = Dimens.SpaceM)
                        .size(20.dp),
                )
            },
        )

        LabeledTextField(
            value = form.phone,
            onValueChange = { onAction(EditProfileAction.PhoneChanged(it)) },
            label = stringResource(R.string.auth_field_phone_label),
            placeholder = stringResource(R.string.auth_register_phone_placeholder),
            error = form.phoneErrorRes?.let { stringResource(it) },
            enabled = enabled,
            leadingIconRes = R.drawable.ic_phone,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
            ),
        )

        SelectorField(
            label = stringResource(R.string.auth_field_career_label),
            options = stringArrayResource(R.array.auth_register_careers).toList(),
            selected = form.career.ifBlank { null },
            onSelected = { career -> if (career != null) onAction(EditProfileAction.CareerChanged(career)) },
            optionLabel = { it },
            placeholder = stringResource(R.string.auth_register_career_placeholder),
            error = form.careerErrorRes?.let { stringResource(it) },
            enabled = enabled,
        )

        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            val modeTitle = stringResource(R.string.profile_edit_mode_title)
            Text(
                text = modeTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SegmentedControl(
                options = PreferredMode.entries,
                selected = form.preferredMode,
                onSelect = { mode -> if (enabled) onAction(EditProfileAction.PreferredModeChanged(mode)) },
                optionLabel = { stringResource(it.labelRes) },
                description = modeTitle,
                showSelectedCheck = true,
            )
            Text(
                text = stringResource(R.string.auth_register_mode_supporting),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (data.form.showsVehicle) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
                Text(
                    text = stringResource(
                        if (data.form.isVehicleRequired) {
                            R.string.profile_edit_vehicle_title
                        } else {
                            R.string.profile_edit_vehicle_title_optional
                        },
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                VehicleFieldsGrid(
                    form = form,
                    enabled = enabled,
                    onBrandChange = { onAction(EditProfileAction.VehicleBrandChanged(it)) },
                    onModelChange = { onAction(EditProfileAction.VehicleModelChanged(it)) },
                    onColorChange = { onAction(EditProfileAction.VehicleColorChanged(it)) },
                    onPlateChange = { onAction(EditProfileAction.VehiclePlateChanged(it)) },
                )
            }
        }
    }
}

private val previewData = EditProfileData(
    email = "lfernandez@uade.edu.ar",
    form = ProfileForm(
        fullName = "Lucía Fernández",
        career = "Ingeniería en Informática",
        phone = "11 5555-1234",
        preferredMode = PreferredMode.AMBOS,
        hasVehicle = true,
        vehicleBrand = "Fiat",
        vehicleModel = "Cronos",
        vehicleColor = "Blanco",
        vehiclePlate = "AE 456 FG",
    ),
)

@Preview(showBackground = true, heightDp = 860)
@Composable
private fun EditProfileScreenPreview() {
    UniRideTheme {
        EditProfileScreen(
            state = EditProfileUiState(content = ContentState.Success(previewData)),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 860)
@Composable
private fun EditProfileScreenErrorsOfflinePreview() {
    UniRideTheme {
        EditProfileScreen(
            state = EditProfileUiState(
                content = ContentState.Success(
                    EditProfileData(
                        email = "mgomez@uade.edu.ar",
                        form = ProfileForm(
                            fullName = "Martín Gómez",
                            phone = "abc",
                            phoneErrorRes = R.string.auth_error_phone_invalid,
                            careerErrorRes = R.string.auth_error_career_blank,
                            preferredMode = PreferredMode.CONDUCTOR,
                            hasVehicle = true,
                            vehicleBrandErrorRes = R.string.auth_error_vehicle_brand_blank,
                            vehiclePlateErrorRes = R.string.auth_error_vehicle_plate_blank,
                        ),
                    ),
                ),
                errorMessageRes = R.string.common_error_no_connection,
                isOffline = true,
            ),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 860)
@Composable
private fun EditProfileScreenPassengerPreview() {
    UniRideTheme {
        EditProfileScreen(
            state = EditProfileUiState(
                content = ContentState.Success(
                    previewData.copy(form = previewData.form.copy(preferredMode = PreferredMode.PASAJERO)),
                ),
                isSaving = true,
            ),
            onAction = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EditProfileScreenLoadingPreview() {
    UniRideTheme {
        EditProfileScreen(state = EditProfileUiState(content = ContentState.Loading), onAction = {})
    }
}
