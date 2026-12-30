package com.wakeiq.presentation

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WarmScreenTest {

    @Test
    fun `inactive when disabled regardless of hour`() {
        (0..23).forEach { hour -> assertFalse(WarmScreen.isActive(enabled = false, hour = hour)) }
    }

    @Test
    fun `active in the evening when enabled`() {
        assertTrue(WarmScreen.isActive(enabled = true, hour = WarmScreen.ON_HOUR))
        assertTrue(WarmScreen.isActive(enabled = true, hour = 23))
    }

    @Test
    fun `active in the early morning when enabled`() {
        assertTrue(WarmScreen.isActive(enabled = true, hour = 0))
        assertTrue(WarmScreen.isActive(enabled = true, hour = WarmScreen.OFF_HOUR - 1))
    }

    @Test
    fun `inactive during the day when enabled`() {
        (WarmScreen.OFF_HOUR until WarmScreen.ON_HOUR).forEach { hour ->
            assertFalse(WarmScreen.isActive(enabled = true, hour = hour), "hour $hour is daytime")
        }
    }

    @Test
    fun `band boundaries are off at OFF_HOUR and on at ON_HOUR`() {
        assertFalse(WarmScreen.isActive(enabled = true, hour = WarmScreen.OFF_HOUR), "06:00 is daytime")
        assertTrue(WarmScreen.isActive(enabled = true, hour = WarmScreen.ON_HOUR), "18:00 is evening")
    }
}
