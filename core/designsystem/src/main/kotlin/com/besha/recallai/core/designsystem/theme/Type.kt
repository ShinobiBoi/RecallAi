package com.besha.recallai.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// TODO(fonts): swap to Inter / Source Serif 4 from res/font once the font files are added.
internal val SansFamily: FontFamily = FontFamily.SansSerif
internal val SerifFamily: FontFamily = FontFamily.Serif

/**
 * Design type scale (design/README.md) mapped onto M3 slots:
 * h1 → headlineMedium, h2 → headlineSmall, h3 → titleMedium, t → bodyLarge,
 * ts → bodyMedium, cap → bodySmall, lbl → labelSmall (use uppercase), button → labelLarge.
 */
val Typography = Typography(
    // Splash wordmark.
    displaySmall = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Bold,
        fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.025).em,
    ),
    headlineMedium = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Bold,
        fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.02).em,
    ),
    headlineSmall = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.01).em,
    ),
    titleLarge = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 22.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.08.em,
    ),
)

/** Serif reading style for AI summaries and passages (design `.sf`). */
val SerifBodyStyle = TextStyle(
    fontFamily = SerifFamily, fontWeight = FontWeight.Normal,
    fontSize = 16.sp, lineHeight = 26.sp,
)

/** Serif style for search snippets (design `.sn`, 15 / 23). */
val SerifSnippetStyle = TextStyle(
    fontFamily = SerifFamily, fontWeight = FontWeight.Normal,
    fontSize = 15.sp, lineHeight = 23.sp,
)
