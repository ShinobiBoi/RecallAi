package com.besha.recallai.feature.library.domain.usecase

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.besha.recallai.feature.library.domain.TimeOfDay
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/* Break vectors: the hour edges of the greeting, including midnight. */
class GetTimeOfDayUseCaseTest {

    private val zone = ZoneId.of("Europe/Berlin")

    private fun clockAt(dateTime: String): Clock =
        Clock.fixed(LocalDateTime.parse(dateTime).atZone(zone).toInstant(), zone)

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
