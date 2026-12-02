package com.example.uniride.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** RNF01: every text color of the theme has a contrast of at least 4.5:1 with its background. */
class ThemeContrastTest {

    @Test
    fun `el tema claro cumple el contraste minimo`() = assertContrast(LightColorScheme)

    @Test
    fun `el tema oscuro cumple el contraste minimo`() = assertContrast(DarkColorScheme)

    @Test
    fun `los colores extendidos claros cumplen el contraste minimo`() =
        assertExtendedContrast(LightExtendedColors, LightColorScheme)

    @Test
    fun `los colores extendidos oscuros cumplen el contraste minimo`() =
        assertExtendedContrast(DarkExtendedColors, DarkColorScheme)

    private fun assertExtendedContrast(colors: UniRideExtendedColors, scheme: ColorScheme) {
        val card = scheme.surfaceContainerLowest
        val pairs = mapOf(
            "successContainer" to (colors.onSuccessContainer to colors.successContainer),
            "success sobre tarjeta" to (colors.success to card),
            "warningContainer" to (colors.onWarningContainer to colors.warningContainer),
            "accent" to (colors.onAccent to colors.accent),
        )
        pairs.forEach { (name, pair) ->
            val ratio = contrast(pair.first, pair.second)
            assertTrue("$name tiene contraste $ratio", ratio >= 4.5)
        }
    }

    private fun assertContrast(scheme: ColorScheme) {
        val pairs = mapOf(
            "primary" to (scheme.onPrimary to scheme.primary),
            "primaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
            "secondary" to (scheme.onSecondary to scheme.secondary),
            "secondaryContainer" to (scheme.onSecondaryContainer to scheme.secondaryContainer),
            "tertiary" to (scheme.onTertiary to scheme.tertiary),
            "tertiaryContainer" to (scheme.onTertiaryContainer to scheme.tertiaryContainer),
            "error" to (scheme.onError to scheme.error),
            "errorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
            "surface" to (scheme.onSurface to scheme.surface),
            "surfaceVariant" to (scheme.onSurfaceVariant to scheme.surfaceVariant),
            "onSurfaceVariant sobre surface" to (scheme.onSurfaceVariant to scheme.surface),
            "surfaceContainer" to (scheme.onSurface to scheme.surfaceContainer),
            "surfaceContainerHighest" to (scheme.onSurfaceVariant to scheme.surfaceContainerHighest),
            "inverseSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
            "onBackground sobre background" to (scheme.onBackground to scheme.background),
            "onSurfaceVariant sobre background" to (scheme.onSurfaceVariant to scheme.background),
            "primary sobre surface" to (scheme.primary to scheme.surface),
            "primary sobre background" to (scheme.primary to scheme.background),
            "error sobre surface" to (scheme.error to scheme.surface),
            "error sobre background" to (scheme.error to scheme.background),
            "inversePrimary sobre inverseSurface" to (scheme.inversePrimary to scheme.inverseSurface),
        )
        pairs.forEach { (name, colors) ->
            val ratio = contrast(colors.first, colors.second)
            assertTrue("$name tiene contraste $ratio", ratio >= 4.5)
        }
        // WCAG 1.4.11: the border of the fields is a component boundary, 3:1 is enough
        listOf(scheme.surface, scheme.background).forEach { background ->
            val ratio = contrast(scheme.outline, background)
            assertTrue("outline tiene contraste $ratio", ratio >= 3.0)
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val lighter = maxOf(a.luminance(), b.luminance()) + 0.05
        val darker = minOf(a.luminance(), b.luminance()) + 0.05
        return lighter.toDouble() / darker
    }
}
