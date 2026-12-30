package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.RingSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Duration

/** Whole nights, minute by minute. June 1, 2026 is a Monday. Gentle start 5 min, smart wake 30, snooze 9. */
@OptIn(ExperimentalCoroutinesApi::class)
class AlarmTimelineTest {
    private val phone = SimulatedPhone("2026-06-01T22:00:00")
    private val everyDay = DayOfWeek.entries.toSet()

    private fun daily(hour: Int, minute: Int = 0) = Alarm(hour = hour, minute = minute, daysOfWeek = everyDay)

    private fun once(hour: Int, minute: Int = 0) = Alarm(hour = hour, minute = minute)

    private suspend fun stored(id: Long = 1): Alarm = phone.store.getById(id)!!

    private suspend fun next(id: Long = 1): String? =
        RingTimes.next(stored(id), phone.now)?.toLocalDateTime()?.toString()

    @Nested
    inner class `A repeating alarm` {
        @Test
        fun `stopped after its set time rings again the next day`() = runTest {
            phone.book.save(daily(7))
            phone.until("07:02")
            phone.ringer.stop()

            assertNull(phone.ring)
            phone.until("06:54")
            assertNull(phone.ring)
            phone.until("07:01")
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `stopped during the gentle start stays quiet at its set time`() = runTest {
            phone.book.save(daily(7))
            phone.until("06:57")
            assertNotNull(phone.ring)
            phone.ringer.stop()

            phone.until("06:54")
            assertNull(phone.ring, "it must not come back the same morning")
            assertEquals("2026-06-03T07:00", next())
        }

        @Test
        fun `rings every morning for two weeks, stopped early or late`() = runTest {
            phone.book.save(daily(7))
            repeat(14) { day ->
                phone.until("06:54")
                assertNull(phone.ring, "day $day")
                phone.until(if (day % 2 == 0) "06:56" else "07:03")
                assertEquals("07:00", phone.ringsFor, "day $day")
                phone.ringer.stop()
            }
        }

        @Test
        fun `rings only on its days`() = runTest {
            phone.book.save(daily(7).copy(daysOfWeek = setOf(DayOfWeek.THURSDAY)))
            phone.pass(Duration.ofDays(2))
            assertNull(phone.ring)
            phone.until("07:00")
            assertEquals(DayOfWeek.THURSDAY, phone.now.dayOfWeek)
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `just after midnight, stopped before midnight, comes back the next week`() = runTest {
            phone.book.save(daily(0, 2).copy(daysOfWeek = setOf(DayOfWeek.TUESDAY), useSmartWake = false))
            phone.until("23:58")
            phone.ringer.stop()
            assertEquals("2026-06-09T00:02", next())
        }

        @Test
        fun `missed by a few minutes during a restart rings at once, and the next day too`() = runTest {
            phone.book.save(daily(7))
            phone.until("06:50")
            phone.offFor(Duration.ofMinutes(13))
            phone.book.armAll()
            phone.pass(Duration.ofMinutes(1))
            assertEquals("07:00", phone.ringsFor)
            assertEquals(phone.ring!!.startedAt, phone.ring!!.fullAt, "it is late, so not gently")
            phone.ringer.stop()
            phone.until("06:56")
            assertEquals("2026-06-03T07:00", phone.ring!!.target.atZone(phone.now.zone).toLocalDateTime().toString())
        }

        @Test
        fun `made or turned on just after its time waits for the next day`() = runTest {
            phone.until("07:05")
            phone.book.save(daily(7))
            phone.book.save(daily(7, 1).copy(isEnabled = false))
            phone.book.setEnabled(2, true)
            phone.book.armAll()
            phone.pass(Duration.ofMinutes(5))
            assertNull(phone.ring)
        }

        @Test
        fun `set less than its gentle start ahead is full at its set time`() = runTest {
            phone.until("06:57")
            phone.book.save(daily(7))
            phone.until("07:00")
            assertEquals(phone.now.toInstant(), phone.ring!!.fullAt)
        }

        @Test
        fun `left alone, is already set for the next day while it rings`() = runTest {
            phone.book.save(daily(7).copy(useSmartWake = false))
            phone.until("06:56")
            assertEquals(listOf("2026-06-03T06:55"), phone.ringTriggers())
        }
    }

    @Nested
    inner class `A one-time alarm` {
        @Test
        fun `rings once and turns itself off`() = runTest {
            phone.book.save(once(7))
            phone.until("07:01")
            assertEquals("07:00", phone.ringsFor)
            phone.ringer.stop()
            assertFalse(stored().isOn)
            phone.pass(Duration.ofDays(2))
            assertNull(phone.ring)
        }

        @Test
        fun `stays on while its snooze runs, and the switch can end it`() = runTest {
            phone.book.save(once(7))
            phone.until("07:01")
            phone.ringer.snooze()
            assertTrue(stored().isOn)
            phone.book.setEnabled(1, false)
            phone.pass(Duration.ofDays(2))
            assertNull(phone.ring)
        }

        @Test
        fun `turned on again before its set time rings that day`() = runTest {
            phone.book.save(once(7))
            phone.until("06:56")
            phone.ringer.stop()
            phone.book.setEnabled(1, true)
            phone.until("07:00")
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `less than 90 minutes away rings at its time, full from the start`() = runTest {
            phone.book.save(once(22, 50))
            phone.until("22:49")
            assertNull(phone.ring)
            phone.until("22:50")
            assertEquals(phone.ring!!.startedAt, phone.ring!!.fullAt)
        }

        @Test
        fun `whose day passed while the phone was off is turned off, not rung a day late`() = runTest {
            phone.book.save(once(7))
            phone.offFor(Duration.ofHours(12))
            phone.book.armAll()
            assertFalse(stored().isOn)
            phone.pass(Duration.ofDays(2))
            assertNull(phone.ring)
        }

        @Test
        fun `missed by a few minutes during a restart rings at once`() = runTest {
            phone.book.save(once(7))
            phone.until("06:50")
            phone.offFor(Duration.ofMinutes(14))
            phone.book.armAll()
            phone.pass(Duration.ofMinutes(1))
            assertEquals("07:00", phone.ringsFor)
            phone.ringer.stop()
            phone.book.armAll()
            phone.pass(Duration.ofDays(2))
            assertNull(phone.ring)
        }
    }

    @Nested
    inner class `A nap rule` {
        @Test
        fun `never touches a repeating alarm`() = runTest {
            phone.book.save(daily(22, 40))
            phone.until("22:36")
            assertTrue(phone.ring!!.fullAt > phone.ring!!.startedAt, "it keeps its gentle start")
            phone.ringer.stop()
            phone.until("22:10")
            assertEquals(1, phone.ringer.state.value.watches.size, "and its smart wake the next night")
        }
    }

    @Nested
    inner class Snooze {
        @Test
        fun `brings the same alarm back after the set minutes`() = runTest {
            phone.book.save(daily(7).copy(label = "Work"))
            phone.until("07:01")
            phone.ringer.snooze()
            assertNull(phone.ring)
            phone.until("07:09")
            assertNull(phone.ring)
            phone.until("07:10")
            assertEquals("Work", phone.ring!!.alarm.label)
            phone.ringer.stop()
            assertEquals("2026-06-03T07:00", next())
        }

        @Test
        fun `survives a restart of the phone`() = runTest {
            phone.book.save(daily(7))
            phone.until("07:01")
            phone.ringer.snooze()
            phone.offFor(Duration.ofMinutes(3))
            phone.book.armAll()
            phone.until("07:10")
            assertNotNull(phone.ring)
        }

        @Test
        fun `that ended while the phone was off a long time is dropped`() = runTest {
            phone.book.save(daily(7))
            phone.until("07:01")
            phone.ringer.snooze()
            phone.offFor(Duration.ofHours(3))
            phone.book.armAll()
            assertNull(stored().snoozedUntil)
            phone.pass(Duration.ofMinutes(1))
            assertNull(phone.ring)
        }

        @Test
        fun `can be ended`() = runTest {
            phone.book.save(daily(7))
            phone.until("07:01")
            phone.ringer.snooze()
            phone.ringer.stopSnooze(1)
            assertTrue(phone.ringer.state.value.after is AfterRing.Stopped)
            phone.until("06:54")
            assertNull(phone.ring)
        }

        @Test
        fun `takes back a wrong stop`() = runTest {
            phone.book.save(once(7))
            phone.until("07:01")
            phone.ringer.stop()
            phone.ringer.ringAgainLater()
            assertTrue(phone.ringer.state.value.after is AfterRing.Snoozed)
            phone.until("07:10")
            assertNotNull(phone.ring)
        }

        @Test
        fun `comes back even if it could not be saved`() = runTest {
            phone.book.save(daily(7))
            phone.until("07:01")
            phone.store.isFull = true
            phone.ringer.snooze()
            phone.until("07:10")
            assertNotNull(phone.ring)
        }

        @Test
        fun `of a one-time alarm goes on when only its name is changed`() = runTest {
            phone.book.save(once(7))
            phone.until("07:01")
            phone.ringer.snooze()
            // The form always saves an alarm as on.
            phone.book.save(stored().copy(label = "Work", isEnabled = true))
            phone.until("07:10")
            assertEquals("Work", phone.ring!!.alarm.label)
            phone.ringer.stop()
            assertFalse(stored().isOn)
        }

        @Test
        fun `keeps its length for a ring that began before the setting changed`() = runTest {
            phone.book.save(daily(7))
            phone.until("07:01")
            phone.settings.value = RingSettings(snoozeMinutes = 20)
            phone.ringer.snooze()
            assertEquals(9, (phone.ringer.state.value.after as AfterRing.Snoozed).snoozeMinutes)
        }
    }

    @Nested
    inner class `Two alarms` {
        @Test
        fun `at the same time ring once, and both are set for the next day`() = runTest {
            phone.book.save(daily(7))
            phone.book.save(daily(7))
            phone.until("06:57")
            phone.ringer.stop()
            phone.until("06:54")
            assertNull(phone.ring)
            assertEquals(listOf("2026-06-03T07:00", "2026-06-03T07:00"), listOf(next(1), next(2)))
        }

        @Test
        fun `a few minutes apart each ring when the first is stopped in between`() = runTest {
            phone.book.save(daily(7).copy(label = "First"))
            phone.book.save(daily(7, 4).copy(label = "Second"))
            phone.until("07:01")
            assertEquals("First", phone.ring!!.alarm.label)
            phone.ringer.stop()
            phone.until("07:04")
            assertEquals("Second", phone.ring!!.alarm.label)
        }

        @Test
        fun `a second one joins the ring that is still going, at full sound`() = runTest {
            phone.settings.value = RingSettings(gentleStartMinutes = 15, smartWindowMinutes = 0)
            phone.book.save(daily(7, 10).copy(label = "First"))
            phone.book.save(daily(7).copy(label = "Second", isEnabled = false))
            phone.until("06:58")
            assertEquals("First", phone.ring!!.alarm.label)
            phone.book.setEnabled(2, true)
            phone.until("07:00")
            assertEquals("First", phone.ring!!.alarm.label)
            assertEquals(phone.now.toInstant(), phone.ring!!.fullAt)
            phone.ringer.snooze()
            assertEquals("2026-06-03T07:00", next(2))
            phone.until("07:09")
            assertEquals("First", phone.ring!!.alarm.label, "the snooze belongs to the alarm that was shown")
        }

        @Test
        fun `a snooze that ends while another rings joins it`() = runTest {
            phone.book.save(daily(7))
            phone.book.save(daily(7, 10))
            phone.until("07:01")
            phone.ringer.snooze()
            phone.until("07:11")
            assertEquals("07:10", phone.ringsFor)
            phone.ringer.stop()
            assertNull(stored(1).snoozedUntil)
            phone.until("06:54")
            assertNull(phone.ring)
        }
    }

    @Nested
    inner class `Smart wake` {
        @Test
        fun `rings on movement, once, and not again at the set time`() = runTest {
            phone.book.save(daily(7))
            phone.until("06:30")
            assertEquals(1, phone.ringer.state.value.watches.size)
            phone.until("06:41")
            phone.ringer.onMotion()
            assertTrue(phone.ring!!.isEarly)
            phone.ringer.stop()
            phone.until("06:29")
            assertNull(phone.ring)
            assertTrue(phone.ringer.state.value.isIdle)
        }

        @Test
        fun `is not left half done when the watch ends with the first sound`() = runTest {
            phone.book.save(daily(7))
            phone.until("06:41")
            // The service stops watching as soon as something rings.
            val watch = launch { phone.ringer.onMotion() }
            launch { phone.ringer.state.first { it.ring != null }.also { watch.cancel() } }
            testScheduler.advanceUntilIdle()
            assertTrue(watch.isCancelled)
            phone.ringer.stop()
            phone.until("06:29")
            assertNull(phone.ring)
            assertEquals("2026-06-02T07:00", stored().lastRingAt!!.atZone(phone.now.zone).toLocalDateTime().toString())
        }

        @Test
        fun `without movement rings at the gentle start`() = runTest {
            phone.book.save(daily(7))
            phone.until("06:55")
            assertFalse(phone.ring!!.isEarly)
            assertTrue(phone.ringer.state.value.watches.isEmpty())
        }

        @Test
        fun `wakes for the alarm that is due first`() = runTest {
            phone.book.save(daily(7, 10))
            phone.book.save(daily(7))
            phone.until("06:45")
            phone.ringer.onMotion()
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `off for an alarm never watches`() = runTest {
            phone.book.save(daily(7).copy(useSmartWake = false))
            phone.until("06:54")
            assertTrue(phone.ringer.state.value.isIdle)
        }

        @Test
        fun `ends when the alarm is turned off, deleted or changed`() = runTest {
            phone.book.save(daily(7))
            phone.until("06:35")
            phone.book.setEnabled(1, false)
            assertTrue(phone.ringer.state.value.isIdle)
            phone.ringer.onMotion()
            assertNull(phone.ring)
        }
    }

    @Nested
    inner class Changes {
        @Test
        fun `a new time leaves nothing of the old one`() = runTest {
            phone.book.save(daily(7))
            phone.book.save(stored().copy(hour = 9))
            phone.until("08:29")
            assertTrue(phone.ringer.state.value.isIdle)
            phone.until("09:00")
            assertEquals("09:00", phone.ringsFor)
        }

        @Test
        fun `a new name does not ring it again the same morning`() = runTest {
            phone.book.save(daily(7))
            phone.until("06:57")
            phone.ringer.stop()
            phone.book.save(stored().copy(label = "Work"))
            phone.until("06:54")
            assertNull(phone.ring)
        }

        @Test
        fun `a new time later the same morning rings that morning`() = runTest {
            phone.book.save(daily(7))
            phone.until("06:57")
            phone.ringer.stop()
            phone.book.save(stored().copy(minute = 30))
            phone.until("07:30")
            assertEquals("07:30", phone.ringsFor)
        }

        @Test
        fun `a deleted alarm stays silent and comes back whole`() = runTest {
            phone.book.save(daily(7).copy(label = "Work"))
            val before = stored()
            val deleted = phone.book.delete(1)!!
            assertTrue(phone.pending.isEmpty())
            phone.book.restore(deleted)
            assertEquals(before, stored())
            phone.until("07:00")
            assertEquals("Work", phone.ring!!.alarm.label)
        }

        @Test
        fun `a new setting reaches alarms that are already set`() = runTest {
            phone.book.save(daily(7).copy(useSmartWake = false))
            phone.settings.value = RingSettings(gentleStartMinutes = 15)
            phone.book.armAll()
            phone.until("06:45")
            assertEquals(Duration.ofMinutes(15), Duration.between(phone.ring!!.startedAt, phone.ring!!.fullAt))
        }

        @Test
        fun `a trigger from before a change does nothing`() = runTest {
            phone.book.save(daily(7).copy(useSmartWake = false))
            val old = phone.pending.single()
            phone.book.save(stored().copy(hour = 9))
            phone.ringer.onTrigger(old)
            assertNull(phone.ring)
            assertEquals(listOf("2026-06-02T08:55"), phone.ringTriggers())
        }
    }

    @Nested
    inner class `The phone` {
        @Test
        fun `loses every trigger in a restart and gets them back`() = runTest {
            phone.book.save(daily(7))
            phone.offFor(Duration.ofHours(1))
            assertTrue(phone.pending.isEmpty())
            phone.book.armAll()
            phone.until("07:00")
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `set to another time zone rings at the clock time there`() = runTest {
            phone.book.save(daily(7))
            phone.travelTo("Australia/Perth")
            phone.book.armAll()
            phone.until("06:54")
            assertNull(phone.ring)
            phone.until("07:00")
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `whose clock was wrong and is put back does not stay silent`() = runTest {
            phone.setClock("2030-01-01T06:00:00")
            phone.book.save(daily(7))
            phone.until("07:01")
            phone.ringer.stop()
            phone.setClock("2026-06-01T22:00:00")
            phone.book.armAll()
            phone.until("07:00")
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `whose clock jumps a day ahead does not ring for the day it skipped`() = runTest {
            phone.book.save(daily(7).copy(useSmartWake = false))
            phone.setClock("2026-06-02T22:00:00")
            phone.pass(Duration.ZERO)
            assertNull(phone.ring)
            phone.until("07:00")
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `that ends the app while it rings starts the ring again`() = runTest {
            phone.book.save(daily(7).copy(useSmartWake = false))
            val trigger = phone.pending.single()
            phone.until("06:56")
            phone.restartApp()
            phone.book.armAll()
            phone.ringer.onTrigger(trigger, isRepeat = true)
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `that ends the app long after the set time rings on, at full sound`() = runTest {
            phone.book.save(daily(7).copy(useSmartWake = false))
            val trigger = phone.pending.single()
            phone.until("07:40")
            phone.restartApp()
            phone.ringer.onTrigger(trigger, isRepeat = true)
            assertEquals("07:00", phone.ringsFor)
            assertEquals(phone.ring!!.startedAt, phone.ring!!.fullAt)
        }

        @Test
        fun `that is full still sets every alarm`() = runTest {
            phone.book.save(once(6))
            phone.book.save(daily(7))
            phone.offFor(Duration.ofHours(8) + Duration.ofMinutes(30))
            phone.store.isFull = true
            phone.book.armAll()
            phone.until("07:00")
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `that could not read an alarm once sets its next day after the stop`() = runTest {
            phone.book.save(daily(7))
            phone.store.isBroken = true
            phone.until("07:01")
            phone.store.isBroken = false
            phone.ringer.stop()
            phone.until("06:56")
            assertEquals("07:00", phone.ringsFor)
        }

        @Test
        fun `rings with the standard sound when the alarms cannot be read`() = runTest {
            phone.book.save(daily(7).copy(label = "Work", useSmartWake = false))
            phone.store.isBroken = true
            phone.until("06:56")
            assertEquals(BundledSound.BIRDS_LIGHT_RAIN, phone.ring!!.alarm.soundConfig.bundledSound)
            phone.ringer.snooze()
            phone.store.isBroken = false
            assertEquals("Work", stored().label, "the real alarm is not overwritten")
            phone.ringer.clearAfter()
            assertNull(phone.ringer.state.value.after)
        }
    }

    @Test
    fun `after a stop the next ring is the first of all alarms`() = runTest {
        phone.book.save(daily(7))
        phone.book.save(daily(9))
        phone.until("07:01")
        phone.ringer.stop()
        val after = phone.ringer.state.value.after as AfterRing.Stopped
        assertEquals("2026-06-02T09:00", after.next!!.toLocalDateTime().toString())
    }

    @Test
    fun `after a stop with nothing else set there is no next ring`() = runTest {
        phone.book.save(once(7))
        phone.until("07:01")
        phone.ringer.stop()
        assertNull((phone.ringer.state.value.after as AfterRing.Stopped).next)
    }
}
