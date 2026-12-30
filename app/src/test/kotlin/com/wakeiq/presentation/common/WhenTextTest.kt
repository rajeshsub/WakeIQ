package com.wakeiq.presentation.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WhenTextTest {
    private val monday = LocalDate.of(2026, 6, 1)
    private val melbourne = ZoneId.of("Australia/Melbourne")

    private fun at(day: Int, hour: Int, minute: Int, second: Int = 0, month: Int = 6) =
        ZonedDateTime.of(2026, month, day, hour, minute, second, 0, melbourne)

    // The same day next week must carry its date, or "Monday" would mean today.
    @ParameterizedTest
    @CsvSource("0, TODAY", "1, TOMORROW", "2, THIS_WEEK", "6, THIS_WEEK", "7, LATER", "300, LATER")
    fun `days are named by how near they are`(days: Long, expected: DayDistance) {
        assertEquals(expected, DayDistance.of(monday.plusDays(days), monday))
    }

    @Test
    fun `the time left counts from the minute the clock shows`() {
        assertEquals(TimeLeft(0, 8, 20), TimeLeft.between(at(1, 21, 40, second = 59), at(2, 6, 0)))
        assertEquals(TimeLeft(0, 0, 1), TimeLeft.between(at(1, 21, 40, second = 59), at(1, 21, 41)))
        assertEquals(TimeLeft(3, 0, 0), TimeLeft.between(at(1, 6, 0), at(4, 6, 0)))
    }

    @Test
    fun `the time left is never less than nothing`() {
        assertEquals(TimeLeft(0, 0, 0), TimeLeft.between(at(1, 6, 1), at(1, 6, 0)))
    }

    @Test
    fun `the night the clocks go forward is an hour shorter`() {
        assertEquals(TimeLeft(0, 7, 0), TimeLeft.between(at(3, 22, 0, month = 10), at(4, 6, 0, month = 10)))
    }
}
