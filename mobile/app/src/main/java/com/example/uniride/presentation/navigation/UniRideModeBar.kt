package com.example.uniride.presentation.navigation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.uniride.R
import com.example.uniride.domain.model.AppMode
import com.example.uniride.presentation.common.CircleIconButton
import com.example.uniride.presentation.common.SegmentedControl
import com.example.uniride.presentation.common.SegmentedStyle
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Top bar of Inicio and Mis viajes (B1, B10, C1, C9): the Pasajero | Conductor selector on the
 * left and the bell on the right. The selector only appears when the profile can switch
 * ([availableModes] has more than one). The bell does not open anything: the inbox (D4) is out of
 * scope, so it is drawn with its description but without an action.
 */
@Composable
fun UniRideModeBar(
    appMode: AppMode,
    availableModes: Set<AppMode>,
    onModeChange: (AppMode) -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets = WindowInsets.statusBars,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(windowInsets)
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
    ) {
        if (availableModes.size > 1) {
            SegmentedControl(
                options = AppMode.entries.filter { it in availableModes },
                selected = appMode,
                onSelect = onModeChange,
                optionLabel = { stringResource(it.labelRes) },
                style = SegmentedStyle.COMPACT,
                description = stringResource(R.string.nav_mode_selector_description),
            )
        }
        Spacer(Modifier.weight(1f))
        CircleIconButton(
            iconRes = R.drawable.ic_bell,
            contentDescription = stringResource(R.string.nav_notifications),
        )
    }
}

private val AppMode.labelRes: Int
    get() = when (this) {
        AppMode.PASAJERO -> R.string.nav_mode_passenger
        AppMode.CONDUCTOR -> R.string.nav_mode_driver
    }

@Preview(showBackground = true)
@Composable
private fun UniRideModeBarPreview() {
    UniRideTheme {
        UniRideModeBar(
            appMode = AppMode.PASAJERO,
            availableModes = AppMode.entries.toSet(),
            onModeChange = {},
            windowInsets = WindowInsets(0),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UniRideModeBarPassengerOnlyPreview() {
    UniRideTheme {
        UniRideModeBar(
            appMode = AppMode.PASAJERO,
            availableModes = setOf(AppMode.PASAJERO),
            onModeChange = {},
            windowInsets = WindowInsets(0),
        )
    }
}
