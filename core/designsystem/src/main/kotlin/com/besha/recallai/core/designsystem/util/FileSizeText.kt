package com.besha.recallai.core.designsystem.util

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** "6.2 MB", in the device's locale and units. */
@Composable
fun fileSizeText(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes.coerceAtLeast(0))
