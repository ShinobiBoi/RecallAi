package com.besha.recallai.feature.library.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** How long ago something happened, bucketed the way the Library shows it ("Just now", "Yesterday", "Mon"). */
sealed interface RelativeTime {
    data object JustNow : RelativeTime
    data class MinutesAgo(val minutes: Int) : RelativeTime
    data class HoursAgo(val hours: Int) : RelativeTime
    data object Yesterday : RelativeTime
    data class ThisWeek(val dayOfWeek: DayOfWeek) : RelativeTime
    data class OnDate(val date: LocalDate) : RelativeTime
}

enum class TimeOfDay { MORNING, AFTERNOON, EVENING }
