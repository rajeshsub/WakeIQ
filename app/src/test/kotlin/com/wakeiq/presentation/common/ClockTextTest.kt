package com.wakeiq.presentation.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalTime
import java.util.Locale

class ClockTextTest {
    private val twelve = ClockText(is24Hour = false, Locale.US)
    private val full = ClockText(is24Hour = true, Locale.UK)

    @Test
    fun `a 12-hour clock tells the half of the day`() {
        assertEquals("6:05", twelve.digits(LocalTime.of(18, 5)))
        assertEquals("PM", twelve.half(LocalTime.of(18, 5)))
        assertEquals("12:00\u00A0AM", twelve.full(LocalTime.MIDNIGHT))
        assertEquals("12:00\u00A0PM", twelve.full(LocalTime.NOON))
    }

    @Test
    fun `a 24-hour clock has no halves`() {
        assertEquals("", full.half(LocalTime.of(6, 5)))
        assertEquals("06:05", full.full(LocalTime.of(6, 5)))
        assertEquals("18:05", full.full(LocalTime.of(18, 5)))
    }
}
