package com.nero.apkbuilder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val NeroDarkColorScheme = darkColorScheme(
    primary = NeroNeonBlue,
    onPrimary = NeroBlack,
    secondary = NeroPurple,
    onSecondary = NeroBlack,
    tertiary = NeroPurpleDeep,
    background = NeroBlack,
    onBackground = NeroTextPrimary,
    surface = NeroSurface,
    onSurface = NeroTextPrimary,
    surfaceVariant = NeroSurfaceElevated,
    onSurfaceVariant = NeroTextSecondary,
    error = NeroError,
    onError = NeroBlack,
    outline = NeroBorder
)

private val Color0 = androidx.compose.ui.graphics.Color(0xFFFFFFFF)

// NERO is a dark-first neon product; the "light" scheme is a softer variant of the same
// palette rather than a full light theme, since the brand identity is built around deep black.
private val NeroLightColorScheme = lightColorScheme(
    primary = NeroPurpleDeep,
    onPrimary = Color0,
    secondary = NeroNeonBlue,
    background = NeroSurfaceElevated,
    onBackground = NeroBlack,
    surface = NeroSurface,
    onSurface = NeroTextPrimary,
    error = NeroError
)

@Composable
fun NeroApkBuilderTheme(
    useDarkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (useDarkTheme) NeroDarkColorScheme else NeroLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = NeroTypography,
        content = content
    )
}
