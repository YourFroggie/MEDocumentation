package com.example.medocumentation.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = BrandPrimaryContainer,
    onPrimaryContainer = BrandTextDark,
    secondary = BrandSecondary,
    onSecondary = Color.White,
    secondaryContainer = BrandSecondaryContainer,
    onSecondaryContainer = BrandTextDark,
    background = BrandBackgroundLight,
    onBackground = BrandTextDark,
    surface = BrandSurfaceLight,
    onSurface = BrandTextDark,
    error = DangerRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = BrandPrimaryDark,
    onPrimary = Color(0xFF1A1838),
    primaryContainer = BrandPrimaryContainerDark,
    onPrimaryContainer = Color.White,
    secondary = BrandPrimaryDark,
    background = BrandBackgroundDark,
    onBackground = Color(0xFFECEAF8),
    surface = BrandSurfaceDark,
    onSurface = Color(0xFFECEAF8),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A)
)

@Composable
fun MEDocumentationTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}