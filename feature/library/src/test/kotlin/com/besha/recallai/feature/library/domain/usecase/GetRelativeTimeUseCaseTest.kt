package com.besha.recallai.feature.library.domain.usecase

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.besha.recallai.feature.library.domain.RelativeTime
import com.besha.recallai.feature.library.domain.TimeOfDay
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * Break vectors: future timestamps (device/server clock skew), the 59/60-minute edge, midnight,
 * a 23-hour DST day, the 6/7-day edge to a full date, and the hour edges of the greeting.
 */
class GetRelativeTimeUseCaseTest {

    private val zone = ZoneId.of("Europe/Berlin")

    private fun clockAt(dateTime: String): Clock =
        Clock.fixed(LocalDateTime.parse(dateTime).atZone(zone).toInstant(), zone)

    private fun millis(dateTime: String): Long = LocalDateTime.parse(dateTime).atZone(zone).toInstant().toEpochMilli()

    private fun relative(now: String, then: String) = GetRelativeTimeUseCase(clockAt(now))(millis(then))

    @Test
    fun `under a minute and future times are just now`() {
        assertThat(relative(now = "2026-11-24T12:00:00", then = "2026-11-24T11:59:01")).isEqualTo(RelativeTime.JustNow)
        assertThat(relative(now = "2026-11-24T12:00:00", then = "2026-11-24T12:30:00")).isEqualTo(RelativeTime.JustNow)
    }

    @Test
    fun `minutes switch to hours at 60`() {
        assertThat(relative("2026-11-24T12:00:00", "2026-11-24T11:01:00")).isEqualTo(RelativeTime.MinutesAgo(59))
        assertThat(relative("2026-11-24T12:00:00", "2026-11-24T11:00:00")).isEqualTo(RelativeTime.HoursAgo(1))
    }

    @Test
    fun `just after midnight a recent upload is minutes ago, not yesterday`() {
        assertThat(relative("2026-11-24T00:10:00", "2026-11-23T23:50:00")).isEqualTo(RelativeTime.MinutesAgo(20))
        assertThat(relative("2026-11-24T00:10:00", "2026-11-23T22:00:00")).isEqualTo(RelativeTime.Yesterday)
    }

    @Test
    fun `calendar days decide yesterday across a 23-hour DST day`() {
        // Clocks jump 02:00 -> 03:00 on 2026-03-29 in Berlin.
        assertThat(relative("2026-03-30T00:30:00", "2026-03-29T00:45:00")).isEqualTo(RelativeTime.Yesterday)
        assertThat(relative("2026-03-29T23:00:00", "2026-03-29T01:00:00")).isEqualTo(RelativeTime.HoursAgo(21))
    }

    @Test
    fun `two to six days ago show the weekday, seven or more the date`() {
        // 2026-11-24 is a Tuesday.
        assertThat(relative("2026-11-24T12:00:00", "2026-11-22T12:00:00")).isEqualTo(RelativeTime.ThisWeek(DayOfWeek.SUNDAY))
        assertThat(relative("2026-11-24T12:00:00", "2026-11-18T08:00:00")).isEqualTo(RelativeTime.ThisWeek(DayOfWeek.WEDNESDAY))
        assertThat(relative("2026-11-24T12:00:00", "2026-11-17T23:00:00"))
            .isEqualTo(RelativeTime.OnDate(LocalDate.parse("2026-11-17")))
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "04:59, EVENING",
        "05:00, MORNING",
        "11:59, MORNING",
        "12:00, AFTERNOON",
        "16:59, AFTERNOON",
        "17:00, EVENING",
        "00:00, EVENING",
    )
    fun `time of day boundaries`(time: String, expected: TimeOfDay) {
        assertThat(GetTimeOfDayUseCase(clockAt("2026-11-24T$time:00"))()).isEqualTo(expected)
    }
}
