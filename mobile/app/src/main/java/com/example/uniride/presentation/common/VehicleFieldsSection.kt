package com.example.uniride.presentation.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.example.uniride.R
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/** Optional vehicle form section with the "Tengo vehículo propio" switch, used by Profile (D2) (RF01). */
@Composable
fun VehicleFieldsSection(
    form: ProfileForm,
    enabled: Boolean,
    onToggleHasVehicle: (Boolean) -> Unit,
    onBrandChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onPlateChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Dimens.SpaceM),
            ) {
                Text(
                    text = stringResource(R.string.auth_vehicle_section_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.auth_vehicle_section_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = form.hasVehicle,
                onCheckedChange = onToggleHasVehicle,
                enabled = enabled,
            )
        }

        if (form.hasVehicle) {
            VehicleFieldsGrid(
                form = form,
                enabled = enabled,
                onBrandChange = onBrandChange,
                onModelChange = onModelChange,
                onColorChange = onColorChange,
                onPlateChange = onPlateChange,
            )
        } else {
            VehicleRequiredError(form)
        }
    }
}

/**
 * The four fields of the vehicle in two columns, as A4: Marca / Modelo and Color / Patente.
 * Shared by Register (A4) and Profile (D2). Shows the "vehicle required" error above them.
 */
@Composable
fun VehicleFieldsGrid(
    form: ProfileForm,
    enabled: Boolean,
    onBrandChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onPlateChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        VehicleRequiredError(form)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            VehicleTextField(
                value = form.vehicleBrand,
                onValueChange = onBrandChange,
                label = stringResource(R.string.auth_field_vehicle_brand_label),
                error = form.vehicleBrandErrorRes,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            VehicleTextField(
                value = form.vehicleModel,
                onValueChange = onModelChange,
                label = stringResource(R.string.auth_field_vehicle_model_label),
                error = form.vehicleModelErrorRes,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            VehicleTextField(
                value = form.vehicleColor,
                onValueChange = onColorChange,
                label = stringResource(R.string.auth_field_vehicle_color_label),
                error = form.vehicleColorErrorRes,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            VehicleTextField(
                value = form.vehiclePlate,
                onValueChange = onPlateChange,
                label = stringResource(R.string.auth_field_vehicle_plate_label),
                error = form.vehiclePlateErrorRes,
                enabled = enabled,
                isPlate = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun VehicleRequiredError(form: ProfileForm) {
    form.vehicleRequiredErrorRes?.let { errorRes ->
        Text(
            text = stringResource(errorRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun VehicleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    @StringRes error: Int?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    isPlate: Boolean = false,
) {
    LabeledTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        error = error?.let { stringResource(it) },
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            capitalization = if (isPlate) KeyboardCapitalization.Characters else KeyboardCapitalization.Words,
            imeAction = if (isPlate) ImeAction.Done else ImeAction.Next,
            autoCorrectEnabled = !isPlate,
        ),
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun VehicleFieldsSectionPreview() {
    UniRideTheme {
        VehicleFieldsSection(
            form = ProfileForm(
                hasVehicle = true,
                vehicleBrand = "Volkswagen",
                vehicleModel = "Gol Trend",
                vehicleColor = "Gris",
                vehiclePlate = "AB123CD",
            ),
            enabled = true,
            onToggleHasVehicle = {},
            onBrandChange = {},
            onModelChange = {},
            onColorChange = {},
            onPlateChange = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VehicleFieldsGridErrorPreview() {
    UniRideTheme {
        VehicleFieldsGrid(
            form = ProfileForm(
                vehicleBrand = "Fiat",
                vehiclePlateErrorRes = R.string.auth_error_vehicle_plate_invalid,
            ),
            enabled = true,
            onBrandChange = {},
            onModelChange = {},
            onColorChange = {},
            onPlateChange = {},
        )
    }
}
