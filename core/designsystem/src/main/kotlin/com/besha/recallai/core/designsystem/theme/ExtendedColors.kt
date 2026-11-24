package com.besha.recallai.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Design colours that have no Material 3 role (document status + search highlight). */
@Immutable
data class ExtendedColors(
    val processing: Color,
    val processingContainer: Color,
    val ready: Color,
    val readyContainer: Color,
    val highlight: Color,
    /** Soft card shadow tint (design `--sh`). */
    val shadow: Color,
)

internal val LightExtendedColors = ExtendedColors(
    processing = LightAmber,
    processingContainer = LightAmberContainer,
    ready = LightGreen,
    readyContainer = LightGreenContainer,
    highlight = LightHighlight,
    shadow = LightInk.copy(alpha = 0.18f),
)

internal val DarkExtendedColors = ExtendedColors(
    processing = DarkAmber,
    processingContainer = DarkAmberContainer,
    ready = DarkGreen,
    readyContainer = DarkGreenContainer,
    highlight = DarkHighlight,
    shadow = Color.Black.copy(alpha = 0.6f),
)

internal val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
