package com.gradus.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = GradusColorSchemeValues.darkAccent,
    onPrimary = GradusColorSchemeValues.darkOnAccent,
    primaryContainer = GradusColorSchemeValues.darkSurfaceVariant,
    onPrimaryContainer = GradusColorSchemeValues.darkAccent,
    secondary = GradusColorSchemeValues.darkAccent,
    onSecondary = GradusColorSchemeValues.darkOnAccent,
    secondaryContainer = GradusColorSchemeValues.darkSurfaceVariant,
    onSecondaryContainer = GradusColorSchemeValues.darkText,
    tertiary = GradusColorSchemeValues.darkAccent,
    onTertiary = GradusColorSchemeValues.darkOnAccent,
    tertiaryContainer = GradusColorSchemeValues.darkSurfaceVariant,
    onTertiaryContainer = GradusColorSchemeValues.darkText,
    background = GradusColorSchemeValues.darkBackground,
    onBackground = GradusColorSchemeValues.darkText,
    surface = GradusColorSchemeValues.darkSurface,
    onSurface = GradusColorSchemeValues.darkText,
    surfaceVariant = GradusColorSchemeValues.darkSurfaceVariant,
    onSurfaceVariant = GradusColorSchemeValues.darkMuted,
    surfaceDim = GradusColorSchemeValues.darkBackground,
    surfaceBright = GradusColorSchemeValues.darkSurfaceVariant,
    surfaceContainerLowest = GradusColorSchemeValues.darkBackground,
    surfaceContainerLow = GradusColorSchemeValues.darkSurface,
    surfaceContainer = GradusColorSchemeValues.darkSurface,
    surfaceContainerHigh = GradusColorSchemeValues.darkSurfaceVariant,
    surfaceContainerHighest = GradusColorSchemeValues.darkSurfaceVariant,
    inverseSurface = GradusColorSchemeValues.lightSurface,
    inverseOnSurface = GradusColorSchemeValues.lightText,
    inversePrimary = GradusColorSchemeValues.lightAccent,
    surfaceTint = GradusColorSchemeValues.darkAccent,
    outline = GradusColorSchemeValues.darkBorder,
    outlineVariant = GradusColorSchemeValues.darkBorder,
    error = androidx.compose.ui.graphics.Color(0xFFFF6B6B),
    onError = GradusColorSchemeValues.darkBackground,
)

private val LightColors = lightColorScheme(
    primary = GradusColorSchemeValues.lightAccent,
    onPrimary = GradusColorSchemeValues.lightOnAccent,
    primaryContainer = GradusColorSchemeValues.lightSurfaceVariant,
    onPrimaryContainer = GradusColorSchemeValues.lightAccent,
    secondary = GradusColorSchemeValues.lightAccent,
    onSecondary = GradusColorSchemeValues.lightOnAccent,
    secondaryContainer = GradusColorSchemeValues.lightSurfaceVariant,
    onSecondaryContainer = GradusColorSchemeValues.lightText,
    tertiary = GradusColorSchemeValues.lightAccent,
    onTertiary = GradusColorSchemeValues.lightOnAccent,
    tertiaryContainer = GradusColorSchemeValues.lightSurfaceVariant,
    onTertiaryContainer = GradusColorSchemeValues.lightText,
    background = GradusColorSchemeValues.lightBackground,
    onBackground = GradusColorSchemeValues.lightText,
    surface = GradusColorSchemeValues.lightSurface,
    onSurface = GradusColorSchemeValues.lightText,
    surfaceVariant = GradusColorSchemeValues.lightSurfaceVariant,
    onSurfaceVariant = GradusColorSchemeValues.lightMuted,
    surfaceDim = GradusColorSchemeValues.lightSurfaceVariant,
    surfaceBright = GradusColorSchemeValues.lightSurface,
    surfaceContainerLowest = GradusColorSchemeValues.lightSurface,
    surfaceContainerLow = GradusColorSchemeValues.lightSurface,
    surfaceContainer = GradusColorSchemeValues.lightSurface,
    surfaceContainerHigh = GradusColorSchemeValues.lightSurfaceVariant,
    surfaceContainerHighest = GradusColorSchemeValues.lightSurfaceVariant,
    inverseSurface = GradusColorSchemeValues.darkSurface,
    inverseOnSurface = GradusColorSchemeValues.darkText,
    inversePrimary = GradusColorSchemeValues.darkAccent,
    surfaceTint = GradusColorSchemeValues.lightAccent,
    outline = GradusColorSchemeValues.lightBorder,
    outlineVariant = GradusColorSchemeValues.lightBorder,
    error = androidx.compose.ui.graphics.Color(0xFFB3261E),
    onError = GradusColorSchemeValues.lightSurface,
)

@Composable
fun GradusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    ProvideGradusExtraColors(darkTheme = darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = GradusTypography,
            content = content,
        )
    }
}
