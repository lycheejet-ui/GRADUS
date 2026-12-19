package com.gradus.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = GradusColorSchemeValues.darkAccent,
    onPrimary = GradusColorSchemeValues.darkOnAccent,
    primaryContainer = GradusColorSchemeValues.darkAccentContainer,
    onPrimaryContainer = GradusColorSchemeValues.darkAccent,
    secondary = GradusColorSchemeValues.darkAccent,
    onSecondary = GradusColorSchemeValues.darkOnAccent,
    secondaryContainer = GradusColorSchemeValues.darkAccentContainer,
    onSecondaryContainer = GradusColorSchemeValues.darkAccent,
    tertiary = GradusColorSchemeValues.darkAccent,
    onTertiary = GradusColorSchemeValues.darkOnAccent,
    tertiaryContainer = GradusColorSchemeValues.darkSurface2,
    onTertiaryContainer = GradusColorSchemeValues.darkText,
    background = GradusColorSchemeValues.darkBackground,
    onBackground = GradusColorSchemeValues.darkText,
    surface = GradusColorSchemeValues.darkSurface,
    onSurface = GradusColorSchemeValues.darkText,
    surfaceVariant = GradusColorSchemeValues.darkSurface2,
    onSurfaceVariant = GradusColorSchemeValues.darkMuted,
    surfaceDim = GradusColorSchemeValues.darkBackground,
    surfaceBright = GradusColorSchemeValues.darkSurface2,
    surfaceContainerLowest = GradusColorSchemeValues.darkBackground,
    surfaceContainerLow = GradusColorSchemeValues.darkSurface,
    surfaceContainer = GradusColorSchemeValues.darkSurface,
    surfaceContainerHigh = GradusColorSchemeValues.darkSurface2,
    surfaceContainerHighest = GradusColorSchemeValues.darkSurface3,
    inverseSurface = GradusColorSchemeValues.lightSurface,
    inverseOnSurface = GradusColorSchemeValues.lightText,
    inversePrimary = GradusColorSchemeValues.lightAccent,
    surfaceTint = GradusColorSchemeValues.darkAccent,
    outline = GradusColorSchemeValues.darkBorder,
    outlineVariant = GradusColorSchemeValues.darkBorder,
    error = GradusColorSchemeValues.darkDanger,
    onError = GradusColorSchemeValues.darkBackground,
)

private val LightColors = lightColorScheme(
    primary = GradusColorSchemeValues.lightAccent,
    onPrimary = GradusColorSchemeValues.lightOnAccent,
    primaryContainer = GradusColorSchemeValues.lightAccentContainer,
    onPrimaryContainer = GradusColorSchemeValues.lightAccent,
    secondary = GradusColorSchemeValues.lightAccent,
    onSecondary = GradusColorSchemeValues.lightOnAccent,
    secondaryContainer = GradusColorSchemeValues.lightAccentContainer,
    onSecondaryContainer = GradusColorSchemeValues.lightAccent,
    tertiary = GradusColorSchemeValues.lightAccent,
    onTertiary = GradusColorSchemeValues.lightOnAccent,
    tertiaryContainer = GradusColorSchemeValues.lightSurface2,
    onTertiaryContainer = GradusColorSchemeValues.lightText,
    background = GradusColorSchemeValues.lightBackground,
    onBackground = GradusColorSchemeValues.lightText,
    surface = GradusColorSchemeValues.lightSurface,
    onSurface = GradusColorSchemeValues.lightText,
    surfaceVariant = GradusColorSchemeValues.lightSurface2,
    onSurfaceVariant = GradusColorSchemeValues.lightMuted,
    surfaceDim = GradusColorSchemeValues.lightSurface2,
    surfaceBright = GradusColorSchemeValues.lightSurface,
    surfaceContainerLowest = GradusColorSchemeValues.lightBackground,
    surfaceContainerLow = GradusColorSchemeValues.lightSurface,
    surfaceContainer = GradusColorSchemeValues.lightSurface,
    surfaceContainerHigh = GradusColorSchemeValues.lightSurface2,
    surfaceContainerHighest = GradusColorSchemeValues.lightSurface3,
    inverseSurface = GradusColorSchemeValues.darkSurface,
    inverseOnSurface = GradusColorSchemeValues.darkText,
    inversePrimary = GradusColorSchemeValues.darkAccent,
    surfaceTint = GradusColorSchemeValues.lightAccent,
    outline = GradusColorSchemeValues.lightBorder,
    outlineVariant = GradusColorSchemeValues.lightBorder,
    error = GradusColorSchemeValues.lightDanger,
    onError = Color.White,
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
