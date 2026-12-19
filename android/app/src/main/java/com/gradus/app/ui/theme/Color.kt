package com.gradus.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// GRADUS v2 ("琥珀 + 递增柱") semantic palette
private val DarkBg = Color(0xFF151312)
private val DarkSurface = Color(0xFF1D1B1A)
private val DarkSurface2 = Color(0xFF2A2725)
private val DarkSurface3 = Color(0xFF3A3633)
private val DarkLine = Color(0xFF2F2B28)
private val DarkText = Color(0xFFEBE2DA)
private val DarkTextMuted = Color(0xFFA8A29B)
private val DarkAccent = Color(0xFFFCBA58)
private val DarkOnAccent = Color(0xFF2B1A00)
private val DarkAccentContainer = Color(0xFF46361E)
private val DarkAccentDim = Color(0xFF6B5128)
private val DarkDanger = Color(0xFFFFB4A9)
private val DarkIconLightPart = Color(0xFFD2CAC2)

private val LightBg = Color(0xFFFFF8F3)
private val LightSurface = Color(0xFFF7EDE3)
private val LightSurface2 = Color(0xFFEBDFD3)
private val LightSurface3 = Color(0xFFDCD0C3)
private val LightLine = Color(0xFFE4D8CB)
private val LightText = Color(0xFF1F1B16)
private val LightTextMuted = Color(0xFF5F574E)
private val LightAccent = Color(0xFF825500)
private val LightOnAccent = Color(0xFFFFFFFF)
private val LightAccentContainer = Color(0xFFFFDDB1)
private val LightAccentDim = Color(0xFFE3BD82)
private val LightDanger = Color(0xFFBA1A1A)
private val LightIconLightPart = Color(0xFF1F1B16)

internal data class GradusExtraColors(
    val navBackground: Color,
    val barIdle: Color,
    val accentTint: Color,
    val accentDim: Color,
    val surface2: Color,
    val iconLightPart: Color,
)

internal val LocalGradusExtraColors = staticCompositionLocalOf {
    GradusExtraColors(DarkSurface, DarkSurface3, DarkAccentContainer, DarkAccentDim, DarkSurface2, DarkIconLightPart)
}

/** Semantic colors from the GRADUS v2 tokens that do not have a Material colorScheme slot. */
object GradusTokens {
    val navBackground: Color
        @Composable get() = LocalGradusExtraColors.current.navBackground

    val barIdle: Color
        @Composable get() = LocalGradusExtraColors.current.barIdle

    val accentTint: Color
        @Composable get() = LocalGradusExtraColors.current.accentTint

    val accentDim: Color
        @Composable get() = LocalGradusExtraColors.current.accentDim

    val surface2: Color
        @Composable get() = LocalGradusExtraColors.current.surface2

    val iconLightPart: Color
        @Composable get() = LocalGradusExtraColors.current.iconLightPart
}

@Composable
internal fun ProvideGradusExtraColors(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) {
        GradusExtraColors(DarkSurface, DarkSurface3, DarkAccentContainer, DarkAccentDim, DarkSurface2, DarkIconLightPart)
    } else {
        GradusExtraColors(LightSurface, LightSurface3, LightAccentContainer, LightAccentDim, LightSurface2, LightIconLightPart)
    }
    CompositionLocalProvider(LocalGradusExtraColors provides colors, content = content)
}

internal object GradusColorSchemeValues {
    val darkBackground = DarkBg
    val darkSurface = DarkSurface
    val darkSurface2 = DarkSurface2
    val darkSurface3 = DarkSurface3
    val darkBorder = DarkLine
    val darkText = DarkText
    val darkMuted = DarkTextMuted
    val darkAccent = DarkAccent
    val darkOnAccent = DarkOnAccent
    val darkAccentContainer = DarkAccentContainer
    val darkDanger = DarkDanger

    val lightBackground = LightBg
    val lightSurface = LightSurface
    val lightSurface2 = LightSurface2
    val lightSurface3 = LightSurface3
    val lightBorder = LightLine
    val lightText = LightText
    val lightMuted = LightTextMuted
    val lightAccent = LightAccent
    val lightOnAccent = LightOnAccent
    val lightAccentContainer = LightAccentContainer
    val lightDanger = LightDanger
}
