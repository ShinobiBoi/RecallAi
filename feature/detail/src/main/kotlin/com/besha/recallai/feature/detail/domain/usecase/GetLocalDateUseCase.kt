package com.besha.recallai.feature.detail.domain.usecase

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/** The calendar day of [epochMillis] in the device's time zone ("Added 20 Nov 2026" on the Details tab). */
internal class GetLocalDateUseCase @Inject constructor(
    private val clock: Clock,
) {
    operator fun invoke(epochMillis: Long): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(clock.zone).toLocalDate()
}
