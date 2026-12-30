package com.wakeiq.presentation.alarm

import com.wakeiq.domain.alarm.AfterRing
import com.wakeiq.domain.alarm.Ring
import com.wakeiq.domain.alarm.SessionState
import com.wakeiq.domain.model.Alarm
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class RingScreenStateTest {
    private val alarm = Alarm(id = 4, hour = 6, minute = 0, label = "Work")

    private fun at(hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(2026, 6, 2, hour, minute, 0, 0, ZoneId.of("Australia/Melbourne"))

    private fun ring(start: ZonedDateTime, full: ZonedDateTime, isEarly: Boolean = false) =
        Ring(alarm, at(6, 0).toInstant(), start.toInstant(), full.toInstant(), snoozeMinutes = 9, isEarly = isEarly)

    private fun ringing(ring: Ring, now: ZonedDateTime) =
        RingScreenState.of(SessionState(ring = ring), now) as RingScreenState.Ringing

    @Test
    fun `nothing rings and nothing was stopped, so there is nothing to show`() {
        assertNull(RingScreenState.of(SessionState(), at(6, 0)))
    }

    @Test
    fun `a gentle start tells when it will be full, until it is`() {
        val ring = ring(at(5, 55), at(6, 0))

        val quiet = ringing(ring, at(5, 56))
        assertEquals(at(6, 0), quiet.fullAt)
        assertEquals(0.2f, quiet.progress, 0.001f)
        assertEquals("Work", quiet.name)

        val full = ringing(ring, at(6, 0))
        assertNull(full.fullAt)
        assertEquals(1f, full.progress)
    }

    @Test
    fun `an early ring says so only until the set time`() {
        val ring = ring(at(5, 41), at(5, 46), isEarly = true)

        assertTrue(ringing(ring, at(5, 59)).isEarly)
        assertFalse(ringing(ring, at(6, 0)).isEarly)
    }

    @Test
    fun `a ring without a gentle start is full from the first moment`() {
        assertEquals(1f, ringing(ring(at(6, 0), at(6, 0)), at(6, 0)).progress)
    }

    @Test
    fun `a clock set back does not make the light negative`() {
        val start = Instant.ofEpochSecond(1_000)
        assertEquals(0f, RingScreenState.progress(start, start.plusSeconds(300), start.minusSeconds(60)))
    }

    @Test
    fun `after a snooze it tells when it rings again, and after a stop what comes next`() {
        val snoozed = AfterRing.Snoozed(alarm, 9, at(6, 11).toInstant())
        assertEquals(
            RingScreenState.Snoozed(at(6, 2), 9, alarmId = 4, until = at(6, 11)),
            RingScreenState.of(SessionState(after = snoozed), at(6, 2)),
        )
        assertEquals(
            RingScreenState.Stopped(at(6, 2), 9, next = null),
            RingScreenState.of(SessionState(after = AfterRing.Stopped(alarm, 9, null)), at(6, 2)),
        )
    }

    @Test
    fun `a new ring comes before what is left of the last one`() {
        val session = SessionState(ring = ring(at(6, 0), at(6, 0)), after = AfterRing.Stopped(alarm, 9, null))

        assertTrue(RingScreenState.of(session, at(6, 2)) is RingScreenState.Ringing)
    }
}
