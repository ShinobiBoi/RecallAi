package com.besha.recallai.feature.library.domain.usecase

import com.besha.recallai.feature.library.domain.TimeOfDay
import java.time.Clock
import java.time.LocalTime
import javax.inject.Inject

/** Morning 05:00–11:59, afternoon 12:00–16:59, evening otherwise (device time zone). */
class GetTimeOfDayUseCase @Inject constructor(
    private val clock: Clock,
) {
    operator fun invoke(): TimeOfDay {
        val hour = LocalTime.now(clock).hour
        return when (hour) {
            in 5..11 -> TimeOfDay.MORNING
            in 12..16 -> TimeOfDay.AFTERNOON
            else -> TimeOfDay.EVENING
        }
    }
}
