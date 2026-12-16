package com.paliganj.kidcodestudio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val KidDarkColorScheme = darkColorScheme(
    primary = Color(0xFF673AB7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF512DA8),
    onPrimaryContainer = Color(0xFFD1C4E9),
    secondary = Color(0xFF00B0FF),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF0091EA),
    onSecondaryContainer = Color(0xFFE0F7FA),
    tertiary = Color(0xFF00E676),
    onTertiary = Color.Black,
    background = Color(0xFF121212),
    onBackground = Color(0xFFEEEEEE),
    surface = Color(0xFF1E1E2E),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2B2B3D),
    onSurfaceVariant = Color(0xFFCCCCCC)
)

private val KidLightColorScheme = lightColorScheme(
    primary = Color(0xFF6200EE),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE7F6),
    onPrimaryContainer = Color(0xFF311B92),
    secondary = Color(0xFF0288D1),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F7FA),
    onSecondaryContainer = Color(0xFF006064),
    tertiary = Color(0xFF2E7D32),
    onTertiary = Color.White,
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44464F)
)

@Composable
fun KidCodeStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KidDarkColorScheme else KidLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
