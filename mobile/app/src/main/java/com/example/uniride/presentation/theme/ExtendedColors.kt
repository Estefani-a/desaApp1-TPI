package com.example.uniride.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colors of the guide that have no role in Material 3: the green of what is verified or free
 * ("Verificado UADE", "2 libres"), the amber of the warnings, the lime accent and the star of the
 * rating, and the ink header of the login (dark in both themes). Screens read them with `MaterialTheme.extendedColors`, never with `Color(0x…)`.
 */
@Immutable
data class UniRideExtendedColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val accent: Color,
    val onAccent: Color,
    val rating: Color,
    val heroSurface: Color,
    val onHeroSurface: Color,
    val onHeroSurfaceVariant: Color,
)

internal val LightExtendedColors = UniRideExtendedColors(
    success = Success,
    successContainer = SuccessContainer,
    onSuccessContainer = Success,
    warning = Warning,
    warningContainer = WarningContainer,
    onWarningContainer = OnWarningContainer,
    accent = Accent,
    onAccent = OnAccent,
    rating = Warning,
    heroSurface = Ink,
    onHeroSurface = Card,
    onHeroSurfaceVariant = InkSubtle,
)

internal val DarkExtendedColors = UniRideExtendedColors(
    success = SuccessDark,
    successContainer = SuccessContainerDark,
    onSuccessContainer = OnSuccessContainerDark,
    warning = WarningDark,
    warningContainer = WarningContainerDark,
    onWarningContainer = OnWarningContainerDark,
    accent = Accent,
    onAccent = OnAccent,
    rating = WarningDark,
    heroSurface = SurfaceContainerLowestDark,
    onHeroSurface = InkDark,
    onHeroSurfaceVariant = InkMutedDark,
)

internal val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/** The colors of the guide without a Material role, for the current theme (light or dark). */
val MaterialTheme.extendedColors: UniRideExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtendedColors.current
