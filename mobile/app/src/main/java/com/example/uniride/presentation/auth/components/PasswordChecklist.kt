package com.example.uniride.presentation.auth.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.domain.validation.PasswordPolicy
import com.example.uniride.domain.validation.PasswordValidationError
import com.example.uniride.domain.validation.PasswordValidationResult
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors

/**
 * One line of the live checklist of A3 and A9. The rules are the ones of [PasswordPolicy] (the
 * backend asks for the same), not the "una mayúscula" of the mockup.
 */
enum class PasswordRequirement(
    val violatedBy: PasswordValidationError,
    @param:StringRes val labelRes: Int,
) {
    MIN_LENGTH(PasswordValidationError.TOO_SHORT, R.string.auth_register_password_rule_length),
    LETTER(PasswordValidationError.MISSING_LETTER, R.string.auth_register_password_rule_letter),
    DIGIT(PasswordValidationError.MISSING_DIGIT, R.string.auth_register_password_rule_digit),
}

/** Requirements of [password] that are met right now: none while it is blank. */
fun metPasswordRequirements(password: String): Set<PasswordRequirement> {
    val errors = when (val result = PasswordPolicy.validate(password)) {
        PasswordValidationResult.Valid -> emptySet()
        is PasswordValidationResult.Invalid -> result.errors
    }
    if (PasswordValidationError.BLANK in errors) return emptySet()
    return PasswordRequirement.entries.filterNot { it.violatedBy in errors }.toSet()
}

/** Live checklist under the password field (A3 and A9): green check when met, empty circle if not. */
@Composable
fun PasswordChecklist(met: Set<PasswordRequirement>, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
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

@Preview(showBackground = true)
@Composable
private fun PasswordChecklistPreview() {
    UniRideTheme {
        PasswordChecklist(met = setOf(PasswordRequirement.MIN_LENGTH, PasswordRequirement.LETTER))
    }
}
