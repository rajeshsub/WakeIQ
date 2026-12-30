package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.RingSettings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Naps, triggers and what the list says about the next ring. */
class RingRulesTest {
    private fun at(hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(2026, 6, 26, hour, minute, 0, 0, ZoneId.of("UTC"))

    private val settings = RingSettings(gentleStartMinutes = 5, smartWindowMinutes = 30)
    private val alarm = Alarm(id = 4, hour = 7, minute = 0, daysOfWeek = DayOfWeek.entries.toSet())

    private fun triggers(alarm: Alarm, now: ZonedDateTime, settings: RingSettings = this.settings) =
        RingTimes.triggers(alarm, at(7, 0), settings, now).associate {
            it.kind to
                it.fireAt.atZone(now.zone).toLocalTime().toString()
        }

    @Test
    fun `less than 90 minutes away is a nap, also across midnight`() {
        assertTrue(RingTimes.isNap(13, 29, at(12, 0)))
        assertFalse(RingTimes.isNap(13, 30, at(12, 0)))
        assertFalse(RingTimes.isNap(11, 0, at(12, 0)), "that is tomorrow")
        assertTrue(RingTimes.isNap(0, 20, at(23, 50)))
    }

    @Test
    fun `an alarm watches first and then starts gently`() {
        assertEquals(mapOf(TriggerKind.WATCH to "06:30", TriggerKind.RING to "06:55"), triggers(alarm, at(1, 0)))
    }

    @Test
    fun `without smart wake, or as a nap, there is nothing to watch for`() {
        assertEquals(mapOf(TriggerKind.RING to "06:55"), triggers(alarm.copy(useSmartWake = false), at(1, 0)))
        assertEquals(mapOf(TriggerKind.RING to "07:00"), triggers(alarm.copy(isNap = true), at(6, 0)))
    }

    @Test
    fun `a window no longer than the gentle start is not used`() {
        assertEquals(mapOf(TriggerKind.RING to "06:45"), triggers(alarm, at(1, 0), RingSettings(15, 15)))
    }

    @Test
    fun `starts that are already past are left out`() {
        assertEquals(mapOf(TriggerKind.RING to "06:55"), triggers(alarm, at(6, 40)))
        assertEquals(mapOf(TriggerKind.RING to "07:00"), triggers(alarm, at(6, 58)))
    }

    @Test
    fun `the coming ring tells when it starts quietly and from when it watches`() {
        val coming = ComingRing.of(alarm, settings, at(1, 0)) as ComingRing.Gentle
        assertEquals(listOf(at(7, 0), at(6, 55), at(6, 30)), listOf(coming.at, coming.quietFrom, coming.watchFrom))
    }

    @Test
    fun `too close for a gentle start, it says nothing about one`() {
        val coming = ComingRing.of(alarm, settings, at(6, 58)) as ComingRing.Gentle
        assertNull(coming.quietFrom)
        assertNull(coming.watchFrom)
    }

    @Test
    fun `a snooze comes before the next set time`() {
        val snoozed = alarm.copy(lastRingAt = at(7, 0).toInstant(), snoozedUntil = at(7, 9).toInstant())
        assertEquals(ComingRing.AfterSnooze(at(7, 9)), ComingRing.of(snoozed, settings, at(7, 1)))
    }

    @Test
    fun `the first of several alarms counts, and one being watched says so`() {
        val alarms =
            listOf(alarm.copy(id = 1, hour = 9), alarm.copy(id = 2), alarm.copy(id = 3, hour = 6, isEnabled = false))
        val coming = ComingRing.first(alarms, settings, at(6, 40), watched = setOf(2)) as ComingRing.Gentle
        assertEquals(at(7, 0), coming.at)
        assertTrue(coming.isWatched)
        assertNull(ComingRing.first(alarms.map { it.copy(isEnabled = false) }, settings, at(6, 40)))
    }

    @Test
    fun `a nap rings at once`() {
        val nap = Alarm(hour = 7, minute = 0, isNap = true, onceOn = at(7, 0).toLocalDate())
        assertEquals(ComingRing.AtOnce(at(7, 0)), ComingRing.of(nap, settings, at(6, 10)))
    }

    @Test
    fun `a trigger counts only for a set time the alarm still has`() {
        val target: Instant = at(7, 0).toInstant()
        assertTrue(RingTimes.isWaitingFor(alarm, target, at(6, 55)))
        assertFalse(RingTimes.isWaitingFor(alarm.copy(isEnabled = false), target, at(6, 55)))
        assertFalse(RingTimes.isWaitingFor(alarm.copy(minute = 1), target, at(6, 55)))
        assertFalse(RingTimes.isWaitingFor(alarm.copy(daysOfWeek = setOf(DayOfWeek.MONDAY)), target, at(6, 55)))
        assertFalse(RingTimes.isWaitingFor(alarm.copy(lastRingAt = target), target, at(6, 55)))
        assertFalse(
            RingTimes.isWaitingFor(
                Alarm(hour = 7, minute = 0, onceOn = at(7, 0).toLocalDate().plusDays(1)),
                target,
                at(6, 55),
            ),
        )
    }
}
