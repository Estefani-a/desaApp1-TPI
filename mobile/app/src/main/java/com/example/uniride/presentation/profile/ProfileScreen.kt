package com.example.uniride.presentation.profile

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.domain.model.Rating
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.ContentStateHost
import com.example.uniride.presentation.common.EmptyState
import com.example.uniride.presentation.common.InitialsAvatar
import com.example.uniride.presentation.common.OfflineBanner
import com.example.uniride.presentation.common.SecondaryButton
import com.example.uniride.presentation.common.formatRating
import com.example.uniride.presentation.common.labelRes
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors

@Composable
fun ProfileRoute(
    onEditProfile: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ProfileEffect.NavigateToEdit -> onEditProfile()
            }
        }
    }

    ProfileScreen(
        state = state,
        onAction = viewModel::onAction,
    )
}

/**
 * D1 Perfil (RF01), as the mockup: the header with the initials, name, career, verified email and
 * rating, then "Cuenta" (phone and mode), "Mi vehículo" and the rows "Editar perfil" (D2) and
 * "Cerrar sesión" (D3, a confirmation dialog). It only reads: the form is D2.
 */
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onAction: (ProfileAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.showLogoutDialog) {
        LogoutDialog(onAction = onAction)
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (state.isOffline) {
            OfflineBanner(lastUpdatedAt = null)
        }

        ContentStateHost(
            state = state.content,
            onRetry = { onAction(ProfileAction.RetryLoad) },
            modifier = Modifier.weight(1f),
            empty = {
                EmptyState(
                    title = stringResource(R.string.profile_empty_title),
                    message = stringResource(R.string.profile_empty_message),
                )
            },
        ) { data ->
            ProfileBody(data = data, isLoggingOut = state.isLoggingOut, onAction = onAction)
        }

        // Without the profile loaded the logout rows are not there, but the user can still leave
        if (state.content is ContentState.Error || state.content is ContentState.Empty) {
            SecondaryButton(
                text = stringResource(R.string.profile_logout_action),
                onClick = { onAction(ProfileAction.RequestLogout) },
                enabled = !state.isLoggingOut,
                iconRes = R.drawable.ic_logout,
                modifier = Modifier.padding(Dimens.ScreenPadding),
            )
        }
    }
}

@Composable
private fun ProfileBody(
    data: ProfileData,
    isLoggingOut: Boolean,
    onAction: (ProfileAction) -> Unit,
) {
    val onEdit = { onAction(ProfileAction.EditProfile) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
    ) {
        ProfileHeader(data = data)

        SectionTitle(
            text = stringResource(R.string.profile_section_account),
            modifier = Modifier.padding(top = Dimens.SpaceS),
        )
        ProfileListItem(
            iconRes = R.drawable.ic_phone,
            title = stringResource(R.string.profile_phone_label),
            subtitle = data.phone,
            onClick = onEdit,
            trailingIconRes = R.drawable.ic_edit,
            trailingDescription = stringResource(R.string.profile_edit_phone_description),
        )
        ProfileListItem(
            iconRes = R.drawable.ic_swap_vertical,
            title = stringResource(R.string.profile_mode_title, stringResource(data.preferredMode.labelRes)),
            subtitle = stringResource(R.string.profile_mode_subtitle),
        )

        SectionTitle(
            text = stringResource(R.string.profile_section_vehicle),
            modifier = Modifier.padding(top = Dimens.SpaceS),
        )
        val vehicle = data.vehicle
        if (vehicle != null) {
            ProfileListItem(
                iconRes = R.drawable.ic_car,
                title = stringResource(R.string.profile_vehicle_summary, vehicle.brand, vehicle.model, vehicle.color),
                subtitle = vehicle.plate,
                onClick = onEdit,
                trailingIconRes = R.drawable.ic_edit,
                trailingDescription = stringResource(R.string.profile_edit_vehicle_description),
            )
        } else {
            ProfileListItem(
                iconRes = R.drawable.ic_car,
                title = stringResource(R.string.profile_vehicle_empty_title),
                subtitle = stringResource(R.string.profile_vehicle_empty_subtitle),
                onClick = onEdit,
                trailingIconRes = R.drawable.ic_edit,
                trailingDescription = stringResource(R.string.profile_edit_vehicle_description),
            )
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(top = Dimens.SpaceS),
        )
        ProfileListItem(
            iconRes = R.drawable.ic_edit,
            title = stringResource(R.string.profile_edit_action),
            onClick = onEdit,
            trailingIconRes = R.drawable.ic_chevron_right,
        )
        ProfileListItem(
            iconRes = R.drawable.ic_logout,
            title = stringResource(R.string.profile_logout_action),
            onClick = { onAction(ProfileAction.RequestLogout) },
            enabled = !isLoggingOut,
        )
    }
}

/** Avatar with the initials, name, career, verified email (shield) and rating, centered. */
@Composable
private fun ProfileHeader(data: ProfileData, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
        modifier = modifier.fillMaxWidth(),
    ) {
        InitialsAvatar(
            displayName = data.fullName,
            size = 72.dp,
            textStyle = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = data.fullName,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = Dimens.SpaceS)
                .semantics { heading() },
        )
        Text(
            text = data.career,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_shield_check),
                contentDescription = stringResource(R.string.profile_verified_email_description),
                tint = MaterialTheme.extendedColors.success,
                modifier = Modifier.size(Dimens.IconSmall),
            )
            Text(
                text = data.email,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        RatingLine(rating = data.rating)
    }
}

@Composable
private fun RatingLine(rating: Rating?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
    ) {
        if (rating != null) {
            Icon(
                painter = painterResource(R.drawable.ic_star),
                contentDescription = stringResource(R.string.profile_rating_description),
                tint = MaterialTheme.extendedColors.rating,
                modifier = Modifier.size(Dimens.IconXs),
            )
            Text(
                text = pluralStringResource(R.plurals.profile_rating, rating.count, formatRating(rating.average), rating.count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = stringResource(R.string.profile_rating_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { heading() },
    )
}

/**
 * Row of the mockup (ListItem): the icon in a circle of 40 dp, title with an optional line of
 * detail and, when it can be touched, an icon at the end (the pencil or the chevron).
 * A row without [onClick] only informs.
 */
@Composable
private fun ProfileListItem(
    @DrawableRes iconRes: Int,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    @DrawableRes trailingIconRes: Int? = null,
    trailingDescription: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .let { base ->
                if (onClick != null) base.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else base
            }
            .padding(vertical = 10.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailingIconRes != null) {
            Icon(
                painter = painterResource(trailingIconRes),
                contentDescription = trailingDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** D3: confirmation before closing the session. Cancel goes back to D1; confirm clears the data and goes to A2. */
@Composable
private fun LogoutDialog(onAction: (ProfileAction) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAction(ProfileAction.DismissLogoutDialog) },
        icon = {
            Icon(
                painter = painterResource(R.drawable.ic_logout),
                contentDescription = null,
            )
        },
        title = { Text(stringResource(R.string.profile_logout_dialog_title)) },
        text = { Text(stringResource(R.string.profile_logout_dialog_message)) },
        dismissButton = {
            TextButton(onClick = { onAction(ProfileAction.DismissLogoutDialog) }) {
                Text(
                    text = stringResource(R.string.profile_logout_cancel),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAction(ProfileAction.ConfirmLogout) }) {
                Text(
                    text = stringResource(R.string.profile_logout_confirm),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}

private val previewData = ProfileData(
    fullName = "Lucía Fernández",
    email = "lfernandez@uade.edu.ar",
    career = "Ingeniería en Informática",
    phone = "11 5555-1234",
    preferredMode = PreferredMode.AMBOS,
    vehicle = Vehicle(brand = "Fiat", model = "Cronos", color = "Blanco", plate = "AE 456 FG"),
    rating = Rating(4.8, 12),
)

@Preview(showBackground = true, heightDp = 760)
@Composable
private fun ProfileScreenPreview() {
    UniRideTheme {
        ProfileScreen(
            state = ProfileUiState(content = ContentState.Success(previewData)),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 760)
@Composable
private fun ProfileScreenNoVehicleOfflinePreview() {
    UniRideTheme {
        ProfileScreen(
            state = ProfileUiState(
                content = ContentState.Success(
                    previewData.copy(preferredMode = PreferredMode.PASAJERO, vehicle = null, rating = null),
                ),
                isOffline = true,
            ),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 760)
@Composable
private fun ProfileScreenLogoutDialogPreview() {
    UniRideTheme {
        ProfileScreen(
            state = ProfileUiState(
                content = ContentState.Success(previewData),
                showLogoutDialog = true,
            ),
            onAction = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenLoadingPreview() {
    UniRideTheme {
        ProfileScreen(
            state = ProfileUiState(content = ContentState.Loading),
            onAction = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenEmptyPreview() {
    UniRideTheme {
        ProfileScreen(
            state = ProfileUiState(content = ContentState.Empty),
            onAction = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenErrorOfflinePreview() {
    UniRideTheme {
        ProfileScreen(
            state = ProfileUiState(
                content = ContentState.Error(R.string.common_error_no_connection),
                isOffline = true,
            ),
            onAction = {},
        )
    }
}
