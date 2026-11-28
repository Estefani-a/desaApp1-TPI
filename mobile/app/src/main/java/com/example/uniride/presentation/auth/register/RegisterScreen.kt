package com.example.uniride.presentation.auth.register

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.uniride.R
import com.example.uniride.domain.model.PreferredMode
import com.example.uniride.presentation.auth.components.PasswordTextField
import com.example.uniride.presentation.auth.components.onFocusLost
import com.example.uniride.presentation.common.InlineFeedbackBanner
import com.example.uniride.presentation.common.LabeledTextField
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
fun RegisterRoute(
    onBack: () -> Unit,
    onLoginClick: () -> Unit,
    onRegistered: (email: String) -> Unit,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RegisterEffect.NavigateToCheckEmail -> onRegistered(effect.email)
                RegisterEffect.NavigateBack -> onBack()
            }
        }
    }

    // The system back follows the same path as the arrow: A4 returns to A3, A3 to the login
    BackHandler { viewModel.onAction(RegisterAction.Back) }

    RegisterScreen(
        state = state,
        onAction = viewModel::onAction,
        onLoginClick = onLoginClick,
    )
}

/**
 * Sign-up (RF01) in two steps, as the mockup: A3 access data (name, email, password with the live
 * checklist and its repetition) and A4 profile (phone, career, mode, vehicle and terms). Both live
 * in this screen and [RegisterUiState.step] chooses which one is drawn.
 */
@Composable
fun RegisterScreen(
    state: RegisterUiState,
    onAction: (RegisterAction) -> Unit,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            UniRideTopBar(
                title = stringResource(R.string.auth_register_title),
                onBack = { onAction(RegisterAction.Back) },
                windowInsets = WindowInsets(0),
            )
        },
        bottomBar = {
            RegisterBottomBar(state = state, onAction = onAction)
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            StepProgress(step = state.step)
            RegisterNoticeBanner(state = state, onLoginClick = onLoginClick)
            when (state.step) {
                RegisterStep.ACCOUNT -> AccountStep(state = state, onAction = onAction)
                RegisterStep.PROFILE -> ProfileStep(state = state, onAction = onAction)
            }
        }
    }
}

@Composable
private fun StepProgress(step: RegisterStep) {
    val total = RegisterStep.entries.size
    val current = step.ordinal + 1
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        Text(
            text = stringResource(R.string.auth_register_step, current, total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // The text above already says the step: the bar is decorative
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            repeat(total) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(
                            color = if (index < current) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape,
                        ),
                )
            }
        }
    }
}

@Composable
private fun RegisterNoticeBanner(state: RegisterUiState, onLoginClick: () -> Unit) {
    val errorRes = state.generalErrorRes
    when {
        errorRes != null && state.isEmailAlreadyRegistered -> InlineFeedbackBanner(
            message = stringResource(errorRes),
            isError = true,
            actionLabel = stringResource(R.string.auth_register_email_exists_action),
            onAction = onLoginClick,
        )
        errorRes != null -> InlineFeedbackBanner(message = stringResource(errorRes), isError = true)
        // Creating the account needs the server: it is said before trying
        state.isOffline -> InlineFeedbackBanner(
            message = stringResource(R.string.auth_register_no_connection),
            isError = true,
            iconRes = R.drawable.ic_cloud_off,
        )
    }
}

@Composable
private fun AccountStep(state: RegisterUiState, onAction: (RegisterAction) -> Unit) {
    val enabled = !state.isSubmitting
    LabeledTextField(
        value = state.profile.fullName,
        onValueChange = { onAction(RegisterAction.FullNameChanged(it)) },
        label = stringResource(R.string.auth_field_full_name_label),
        error = state.profile.fullNameErrorRes?.let { stringResource(it) },
        enabled = enabled,
        leadingIconRes = R.drawable.ic_person,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next,
        ),
        modifier = Modifier.onFocusLost { onAction(RegisterAction.FullNameFocusLost) },
    )

    LabeledTextField(
        value = state.email,
        onValueChange = { onAction(RegisterAction.EmailChanged(it)) },
        label = stringResource(R.string.auth_login_email_label),
        placeholder = stringResource(R.string.auth_field_email_placeholder),
        supportingText = stringResource(R.string.auth_register_email_hint),
        error = state.emailErrorRes?.let { stringResource(it) },
        enabled = enabled,
        leadingIconRes = R.drawable.ic_mail_outline,
        trailing = if (state.isEmailValid && state.emailErrorRes == null && !state.isEmailAlreadyRegistered) {
            {
                // Decorative: the field already reads as valid without an error
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.extendedColors.success,
                    modifier = Modifier
                        .padding(end = Dimens.SpaceM)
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
        modifier = Modifier.onFocusLost { onAction(RegisterAction.EmailFocusLost) },
    )

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
        PasswordTextField(
            value = state.password,
            onValueChange = { onAction(RegisterAction.PasswordChanged(it)) },
            label = stringResource(R.string.auth_field_password_label),
            placeholder = stringResource(R.string.auth_field_password_placeholder),
            error = state.passwordErrorRes?.let { stringResource(it) },
            enabled = enabled,
            imeAction = ImeAction.Next,
        )
        PasswordChecklist(met = state.metPasswordRequirements)
    }

    PasswordTextField(
        value = state.confirmPassword,
        onValueChange = { onAction(RegisterAction.ConfirmPasswordChanged(it)) },
        label = stringResource(R.string.auth_field_repeat_password_label),
        placeholder = stringResource(R.string.auth_field_password_placeholder),
        error = state.confirmPasswordErrorRes?.let { stringResource(it) },
        enabled = enabled,
        imeAction = ImeAction.Done,
        modifier = Modifier.onFocusLost { onAction(RegisterAction.ConfirmPasswordFocusLost) },
    )
}

/** Live checklist of A3 with the real rules of PasswordPolicy (8 characters, a letter, a number). */
@Composable
private fun PasswordChecklist(met: Set<PasswordRequirement>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        PasswordRequirement.entries.forEach { requirement ->
            val isMet = requirement in met
            val state = stringResource(
                if (isMet) R.string.auth_register_password_rule_met else R.string.auth_register_password_rule_pending,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                modifier = Modifier.semantics(mergeDescendants = true) { stateDescription = state },
            ) {
                Icon(
                    painter = painterResource(if (isMet) R.drawable.ic_check else R.drawable.ic_circle),
                    contentDescription = null,
                    tint = if (isMet) MaterialTheme.extendedColors.success else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(Dimens.IconSmall),
                )
                Text(
                    text = stringResource(requirement.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isMet) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isMet) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val PasswordRequirement.labelRes: Int
    get() = when (this) {
        PasswordRequirement.MIN_LENGTH -> R.string.auth_register_password_rule_length
        PasswordRequirement.LETTER -> R.string.auth_register_password_rule_letter
        PasswordRequirement.DIGIT -> R.string.auth_register_password_rule_digit
    }

@Composable
private fun ProfileStep(state: RegisterUiState, onAction: (RegisterAction) -> Unit) {
    val enabled = !state.isSubmitting
    val profile = state.profile

    LabeledTextField(
        value = profile.phone,
        onValueChange = { onAction(RegisterAction.PhoneChanged(it)) },
        label = stringResource(R.string.auth_field_phone_label),
        placeholder = stringResource(R.string.auth_register_phone_placeholder),
        error = profile.phoneErrorRes?.let { stringResource(it) },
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
        selected = profile.career.ifBlank { null },
        onSelected = { career -> if (career != null) onAction(RegisterAction.CareerChanged(career)) },
        optionLabel = { it },
        placeholder = stringResource(R.string.auth_register_career_placeholder),
        supportingText = stringResource(R.string.auth_register_career_supporting),
        error = profile.careerErrorRes?.let { stringResource(it) },
        enabled = enabled,
    )

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        val modeTitle = stringResource(R.string.auth_register_mode_title)
        Text(
            text = modeTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        SegmentedControl(
            options = PreferredMode.entries,
            selected = profile.preferredMode,
            onSelect = { mode -> if (enabled) onAction(RegisterAction.PreferredModeChanged(mode)) },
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

    if (state.showsVehicle) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            Text(
                text = stringResource(
                    if (state.isVehicleRequired) {
                        R.string.auth_register_vehicle_title
                    } else {
                        R.string.auth_register_vehicle_title_optional
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            VehicleFieldsGrid(
                form = profile,
                enabled = enabled,
                onBrandChange = { onAction(RegisterAction.VehicleBrandChanged(it)) },
                onModelChange = { onAction(RegisterAction.VehicleModelChanged(it)) },
                onColorChange = { onAction(RegisterAction.VehicleColorChanged(it)) },
                onPlateChange = { onAction(RegisterAction.VehiclePlateChanged(it)) },
            )
        }
    }

    TermsCheckbox(
        accepted = state.acceptedTerms,
        errorRes = state.termsErrorRes,
        enabled = enabled,
        onChange = { onAction(RegisterAction.TermsChanged(it)) },
    )
}

@Composable
private fun TermsCheckbox(accepted: Boolean, @StringRes errorRes: Int?, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouchTarget)
                .toggleable(value = accepted, enabled = enabled, role = Role.Checkbox, onValueChange = onChange),
        ) {
            Checkbox(checked = accepted, onCheckedChange = null, enabled = enabled)
            Text(
                text = stringResource(R.string.auth_register_terms),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (errorRes != null) {
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun RegisterBottomBar(state: RegisterUiState, onAction: (RegisterAction) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        when (state.step) {
            RegisterStep.ACCOUNT -> PrimaryButton(
                text = stringResource(R.string.auth_register_continue),
                onClick = { onAction(RegisterAction.Continue) },
                enabled = state.canContinue && !state.isSubmitting,
                modifier = Modifier.padding(Dimens.ScreenPadding),
            )
            RegisterStep.PROFILE -> PrimaryButton(
                text = stringResource(R.string.auth_register_submit),
                onClick = { onAction(RegisterAction.Submit) },
                enabled = state.canSubmit,
                isLoading = state.isSubmitting,
                modifier = Modifier.padding(Dimens.ScreenPadding),
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun RegisterAccountStepPreview() {
    UniRideTheme {
        RegisterScreen(
            state = RegisterUiState(
                email = "nbenitez@uade.edu.ar",
                password = "Secreta",
                profile = ProfileForm(fullName = "Nicolás Benitez"),
            ),
            onAction = {},
            onLoginClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun RegisterAccountStepErrorPreview() {
    UniRideTheme {
        RegisterScreen(
            state = RegisterUiState(
                email = "nbenitez@gmail.com",
                emailErrorRes = R.string.auth_error_email_domain,
                password = "Secreta123",
                confirmPassword = "Secreta124",
                confirmPasswordErrorRes = R.string.auth_error_password_mismatch,
                generalErrorRes = R.string.auth_register_email_exists,
                isEmailAlreadyRegistered = true,
            ),
            onAction = {},
            onLoginClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun RegisterProfileStepPreview() {
    UniRideTheme {
        RegisterScreen(
            state = RegisterUiState(
                step = RegisterStep.PROFILE,
                profile = ProfileForm(
                    phone = "11 5555-1234",
                    career = "Ingeniería en Informática",
                    preferredMode = PreferredMode.AMBOS,
                    hasVehicle = true,
                    vehicleBrand = "Fiat",
                    vehicleModel = "Cronos",
                    vehicleColor = "Blanco",
                    vehiclePlate = "AE 456 FG",
                ),
                acceptedTerms = true,
            ),
            onAction = {},
            onLoginClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun RegisterProfileStepOfflinePreview() {
    UniRideTheme {
        RegisterScreen(
            state = RegisterUiState(
                step = RegisterStep.PROFILE,
                profile = ProfileForm(
                    preferredMode = PreferredMode.CONDUCTOR,
                    hasVehicle = true,
                    vehicleBrandErrorRes = R.string.auth_error_vehicle_brand_blank,
                    vehiclePlateErrorRes = R.string.auth_error_vehicle_plate_blank,
                ),
                isOffline = true,
            ),
            onAction = {},
            onLoginClick = {},
        )
    }
}
