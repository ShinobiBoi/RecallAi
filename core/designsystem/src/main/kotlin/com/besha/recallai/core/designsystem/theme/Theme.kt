package com.besha.recallai.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    primaryContainer = LightAccentTonal,
    onPrimaryContainer = LightOnAccentTonal,
    secondary = LightAccent,
    onSecondary = LightOnAccent,
    secondaryContainer = LightAccentTonal,
    onSecondaryContainer = LightOnAccentTonal,
    background = LightBackground,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurface2,
    onSurfaceVariant = LightInk2,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface2,
    surfaceContainerHigh = LightSurface2,
    surfaceContainerHighest = LightSurface3,
    outline = LightInk3,
    outlineVariant = LightLine,
    error = LightRed,
    onError = LightOnAccent,
    errorContainer = LightRedContainer,
    onErrorContainer = LightRed,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    primaryContainer = DarkAccentTonal,
    onPrimaryContainer = DarkOnAccentTonal,
    secondary = DarkAccent,
    onSecondary = DarkOnAccent,
    secondaryContainer = DarkAccentTonal,
    onSecondaryContainer = DarkOnAccentTonal,
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurface2,
    onSurfaceVariant = DarkInk2,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface2,
    surfaceContainerHigh = DarkSurface2,
    surfaceContainerHighest = DarkSurface3,
    outline = DarkInk3,
    outlineVariant = DarkLine,
    error = DarkRed,
    onError = DarkOnAccent,
    errorContainer = DarkRedContainer,
    onErrorContainer = DarkRed,
)

/** Recall theme built from design/tokens.css. Dynamic color is intentionally off. */
@Composable
fun RecallTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalExtendedColors provides if (darkTheme) DarkExtendedColors else LightExtendedColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content,
        )
    }
}

object RecallTheme {
    val extendedColors: ExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current
}
