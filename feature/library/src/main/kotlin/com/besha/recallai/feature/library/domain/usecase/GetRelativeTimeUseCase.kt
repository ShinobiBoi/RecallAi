package com.besha.recallai.feature.library.domain.usecase

import com.besha.recallai.feature.library.domain.RelativeTime
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * Buckets [epochMillis] relative to now in the device's time zone. Calendar days (not 24 h spans)
 * decide "Yesterday" and the weekday. Future times (clock skew between device and server) count as "Just now".
 */
class GetRelativeTimeUseCase @Inject constructor(
    private val clock: Clock,
) {
    operator fun invoke(epochMillis: Long): RelativeTime {
        val now = clock.instant()
        val then = Instant.ofEpochMilli(epochMillis)
        val elapsed = Duration.between(then, now)
        if (elapsed.toMinutes() < 1) return RelativeTime.JustNow

        val zone = clock.zone
        val today = now.atZone(zone).toLocalDate()
        val thenDate = then.atZone(zone).toLocalDate()
        val daysAgo = ChronoUnit.DAYS.between(thenDate, today)
        return when {
            // "40 min ago" reads better than "Yesterday" just after midnight.
            elapsed.toMinutes() < 60 -> RelativeTime.MinutesAgo(elapsed.toMinutes().toInt())
            daysAgo == 0L -> RelativeTime.HoursAgo(elapsed.toHours().toInt())
            daysAgo == 1L -> RelativeTime.Yesterday
            daysAgo in 2..6 -> RelativeTime.ThisWeek(thenDate.dayOfWeek)
            else -> RelativeTime.OnDate(thenDate)
        }
    }
}
