package com.gradus.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF0B0D10)
private val SurfaceDark = Color(0xFF14181D)
private val SurfaceDark2 = Color(0xFF1C2128)
private val BorderDark = Color(0xFF262D36)
private val TextDark = Color(0xFFF3F5F7)
private val MutedDark = Color(0xFF98A1AB)
private val Volt = Color(0xFFD4FF3A)
private val NavDark = Color(0xFF0F1216)
private val BarIdleDark = Color(0xFF3A424C)
private val AccentTintDark = Color(0x1FD4FF3A)

private val Paper = Color(0xFFF5F6F2)
private val SurfaceLight2 = Color(0xFFECEFE8)
private val BorderLight = Color(0xFFDCE0D8)
private val TextLight = Color(0xFF12151A)
private val MutedLight = Color(0xFF5C6470)
private val Moss = Color(0xFF4F6B00)
private val NavLight = Color(0xFFFFFFFF)
private val BarIdleLight = Color(0xFFC5CABF)
private val AccentTintLight = Color(0x1F4F6B00)

internal data class GradusExtraColors(
    val navBackground: Color,
    val barIdle: Color,
    val accentTint: Color,
)

internal val LocalGradusExtraColors = staticCompositionLocalOf {
    GradusExtraColors(NavDark, BarIdleDark, AccentTintDark)
}

/** Semantic colors from the GRADUS tokens that do not have a Material colorScheme slot. */
object GradusTokens {
    val navBackground: Color
        @Composable get() = LocalGradusExtraColors.current.navBackground

    val barIdle: Color
        @Composable get() = LocalGradusExtraColors.current.barIdle

    val accentTint: Color
        @Composable get() = LocalGradusExtraColors.current.accentTint
}

@Composable
internal fun ProvideGradusExtraColors(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) {
        GradusExtraColors(NavDark, BarIdleDark, AccentTintDark)
    } else {
        GradusExtraColors(NavLight, BarIdleLight, AccentTintLight)
    }
    CompositionLocalProvider(LocalGradusExtraColors provides colors, content = content)
}

internal object GradusColorSchemeValues {
    val darkBackground = Ink
    val darkSurface = SurfaceDark
    val darkSurfaceVariant = SurfaceDark2
    val darkBorder = BorderDark
    val darkText = TextDark
    val darkMuted = MutedDark
    val darkAccent = Volt
    val darkOnAccent = Ink

    val lightBackground = Paper
    val lightSurface = Color.White
    val lightSurfaceVariant = SurfaceLight2
    val lightBorder = BorderLight
    val lightText = TextLight
    val lightMuted = MutedLight
    val lightAccent = Moss
    val lightOnAccent = Paper
}
