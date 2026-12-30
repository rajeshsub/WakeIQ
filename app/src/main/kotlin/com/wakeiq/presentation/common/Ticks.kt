package com.wakeiq.presentation.common

import com.wakeiq.domain.alarm.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** The time now, and again each time the minute changes. */
fun TimeSource.everyMinute(): Flow<ZonedDateTime> = ticks(ChronoUnit.MINUTES)

fun TimeSource.everySecond(): Flow<ZonedDateTime> = ticks(ChronoUnit.SECONDS)

private fun TimeSource.ticks(unit: ChronoUnit): Flow<ZonedDateTime> = flow {
    while (true) {
        val now = now()
        emit(now)
        // One millisecond more, so a delay that ends early does not show the old minute again.
        delay(Duration.between(now, now.truncatedTo(unit).plus(1, unit)).toMillis() + 1)
    }
}
