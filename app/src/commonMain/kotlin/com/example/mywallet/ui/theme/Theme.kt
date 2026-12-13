package com.example.mywallet.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0F172A),
    secondary = Color(0xFF505868),
    surfaceVariant = Color(0xFFF1F5F9),
    outline = Color(0xFFE2E8F0),
    outlineVariant = Color(0xFFE2E8F0),
    onPrimary = Color.White,
    background = Color.White,
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    onBackground = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF64748B),
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF0F172A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    tertiary = Color(0xFF0F172A),
    tertiaryContainer = Color(0xFFF1F5F9),
    onTertiaryContainer = Color(0xFF0F172A),
    surfaceTint = Color.Transparent
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFF5F6F8),
    onPrimary = Color(0xFF0B0D10),
    secondary = Color(0xFF8A909E),
    background = Color(0xFF0B0D10),
    onBackground = Color(0xFFF5F6F8),
    surface = Color(0xFF15181E),
    onSurface = Color(0xFFF5F6F8),
    surfaceVariant = Color(0xFF15181E),
    onSurfaceVariant = Color(0xFF8A909E),
    surfaceContainerLowest = Color(0xFF0B0D10),
    surfaceContainerLow = Color(0xFF15181E),
    surfaceContainer = Color(0xFF15181E),
    surfaceContainerHigh = Color(0xFF15181E),
    surfaceContainerHighest = Color(0xFF15181E),
    secondaryContainer = Color(0xFF15181E),
    onSecondaryContainer = Color(0xFFF5F6F8),
    outline = Color.White.copy(alpha = 0.08f),
    outlineVariant = Color.White.copy(alpha = 0.08f),
    surfaceTint = Color.Transparent
)

@Composable
fun MyWalletTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
