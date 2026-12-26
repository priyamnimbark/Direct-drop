package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalDirectDropColors = staticCompositionLocalOf { DarkDirectDropColors }
val LocalReducedMotion = staticCompositionLocalOf { false }

object DirectDropTheme {
    val colors: DirectDropColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDirectDropColors.current

    val isReducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current
}

private val LightColorScheme = lightColorScheme(
    primary = LightDirectDropColors.accent,
    onPrimary = LightDirectDropColors.onAccent,
    primaryContainer = LightDirectDropColors.accentSubtleBackground,
    onPrimaryContainer = LightDirectDropColors.accentText,
    background = LightDirectDropColors.background,
    onBackground = LightDirectDropColors.textPrimary,
    surface = LightDirectDropColors.surface,
    onSurface = LightDirectDropColors.textPrimary,
    surfaceVariant = LightDirectDropColors.surfaceElevated,
    onSurfaceVariant = LightDirectDropColors.textSecondary,
    outline = LightDirectDropColors.border,
    error = LightDirectDropColors.danger,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkDirectDropColors.accent,
    onPrimary = DarkDirectDropColors.onAccent,
    primaryContainer = DarkDirectDropColors.accentSubtleBackground,
    onPrimaryContainer = DarkDirectDropColors.accentText,
    background = DarkDirectDropColors.background,
    onBackground = DarkDirectDropColors.textPrimary,
    surface = DarkDirectDropColors.surface,
    onSurface = DarkDirectDropColors.textPrimary,
    surfaceVariant = DarkDirectDropColors.surfaceElevated,
    onSurfaceVariant = DarkDirectDropColors.textSecondary,
    outline = DarkDirectDropColors.border,
    error = DarkDirectDropColors.danger,
    onError = Color(0xFF1F090B)
)

@Composable
fun DirectDropTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val dropColors = if (darkTheme) DarkDirectDropColors else LightDirectDropColors
    val m3Colors = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(
        LocalDirectDropColors provides dropColors,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = m3Colors,
            typography = Typography,
            content = content
        )
    }
}
