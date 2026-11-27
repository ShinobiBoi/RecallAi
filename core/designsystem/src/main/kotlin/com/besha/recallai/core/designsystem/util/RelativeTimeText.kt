package com.besha.recallai.core.designsystem.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.besha.recallai.core.designsystem.R
import com.besha.recallai.core.model.RelativeTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** "Just now", "12 min ago", "Yesterday", "Mon", or a medium date. Shared by Library and Detail. */
@Composable
fun relativeTimeText(time: RelativeTime): String = when (time) {
    RelativeTime.JustNow -> stringResource(R.string.time_just_now)
    is RelativeTime.MinutesAgo -> pluralStringResource(R.plurals.time_minutes_ago, time.minutes, time.minutes)
    is RelativeTime.HoursAgo -> pluralStringResource(R.plurals.time_hours_ago, time.hours, time.hours)
    RelativeTime.Yesterday -> stringResource(R.string.time_yesterday)
    is RelativeTime.ThisWeek -> time.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    is RelativeTime.OnDate -> time.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}
