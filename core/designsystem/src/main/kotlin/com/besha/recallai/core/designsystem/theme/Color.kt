package com.besha.recallai.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// Tokens from design/tokens.css. Screens never use these directly — go through MaterialTheme / RecallTheme.extendedColors.

// Light
internal val LightAccent = Color(0xFF4A3FC9)
internal val LightOnAccent = Color(0xFFFFFFFF)
internal val LightAccentTonal = Color(0xFFE6E3FB)
internal val LightOnAccentTonal = Color(0xFF2B2491)
internal val LightBackground = Color(0xFFFAF9FD)
internal val LightSurface = Color(0xFFFFFFFF)
internal val LightSurface2 = Color(0xFFF3F1FA)
internal val LightSurface3 = Color(0xFFE7E4F4)
internal val LightLine = Color(0xFFE4E1EF)
internal val LightInk = Color(0xFF17152B)
internal val LightInk2 = Color(0xFF58557A)
internal val LightInk3 = Color(0xFF6B6884)
internal val LightAmber = Color(0xFF7A4A00)
internal val LightAmberContainer = Color(0xFFFDEFCF)
internal val LightGreen = Color(0xFF176638)
internal val LightGreenContainer = Color(0xFFDDF3E5)
internal val LightRed = Color(0xFFA3202C)
internal val LightRedContainer = Color(0xFFFCE4E5)
internal val LightHighlight = Color(0xFFE1DBFF)

// Dark
internal val DarkAccent = Color(0xFFB1AAFF)
internal val DarkOnAccent = Color(0xFF17104F)
internal val DarkAccentTonal = Color(0xFF34308A)
internal val DarkOnAccentTonal = Color(0xFFE2DFFF)
internal val DarkBackground = Color(0xFF12111C)
internal val DarkSurface = Color(0xFF1B1A29)
internal val DarkSurface2 = Color(0xFF242335)
internal val DarkSurface3 = Color(0xFF2E2C44)
internal val DarkLine = Color(0xFF34324D)
internal val DarkInk = Color(0xFFEEEDF8)
internal val DarkInk2 = Color(0xFFB6B3D1)
internal val DarkInk3 = Color(0xFF9F9CBC)
internal val DarkAmber = Color(0xFFF5C46B)
internal val DarkAmberContainer = Color(0xFF3A2B0E)
internal val DarkGreen = Color(0xFF7ED9A0)
internal val DarkGreenContainer = Color(0xFF12301F)
internal val DarkRed = Color(0xFFFF9CA4)
internal val DarkRedContainer = Color(0xFF411920)
internal val DarkHighlight = Color(0xFF3E3994)

/** Splash palette (design/screens/Splash.html). Fixed in light and dark mode. Mirrors res/values/colors.xml. */
object SplashColors {
    val Background = Color(0xFF3B31B8)
    val Content = Color(0xFFFFFFFF)
    val Subtitle = Color(0xFFDAD6FF)
    val LogoShadow = Color(0xFF0A063C)
}
