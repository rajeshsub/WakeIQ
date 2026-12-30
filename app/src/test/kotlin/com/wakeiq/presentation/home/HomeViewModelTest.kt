package com.wakeiq.presentation.home

import com.wakeiq.data.audio.SoundLibrary
import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.domain.alarm.ComingRing
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.SoundConfig
import com.wakeiq.domain.model.SoundType
import com.wakeiq.presentation.ScreenTest
import com.wakeiq.update.UpdateState
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek

class HomeViewModelTest : ScreenTest() {
    private val sounds = mockk<SoundLibrary> {
        coEvery { isAvailable(any()) } returns true
        coEvery { nameOf(any()) } returns "morning-raga.mp3"
    }
    private val home by lazy {
        HomeViewModel(phone.book, phone.ringer, prefs, permissions, sounds, updates, phone.time).kept()
    }
    private val ready get() = home.uiState.value as HomeUiState.Ready
    private val everyDay = DayOfWeek.entries.toSet()
    private val opened = mutableListOf<Long>()

    private suspend fun save(alarm: Alarm) = phone.book.save(alarm)

    @Test
    fun `the first start brings two alarms that are off`() = showing({ home.uiState }) {
        assertEquals(listOf(6, 7), ready.alarms.map { it.hour })
        assertTrue(ready.alarms.none { it.isOn })
        assertNull(ready.coming)
    }

    @Test
    fun `the first alarms do not come back once deleted`() = showing({ home.uiState }) {
        ready.alarms.forEach { home.delete(it.id) }
        val again = HomeViewModel(phone.book, phone.ringer, prefs, permissions, sounds, updates, phone.time).kept()

        keepLooking(again.uiState)
        assertEquals(emptyList<Alarm>(), (again.uiState.value as HomeUiState.Ready).alarms)
    }

    @Test
    fun `someone who has alarms already gets no more`() {
        showing({ phone.book.alarms }) {
            save(Alarm(hour = 8, minute = 15))
            keepLooking(home.uiState)
            assertEquals(listOf(8), ready.alarms.map { it.hour })
        }
    }

    @Test
    fun `it tells the next ring of all alarms`() = showing({ home.uiState }) {
        save(Alarm(hour = 9, minute = 0, daysOfWeek = everyDay))
        save(Alarm(hour = 6, minute = 30, daysOfWeek = everyDay))

        val coming = ready.coming as ComingRing.Gentle
        assertEquals("2026-06-02T06:30", coming.at.toLocalDateTime().toString())
        assertEquals("06:25", coming.quietFrom?.toLocalTime().toString())
        assertEquals("06:00", coming.watchFrom?.toLocalTime().toString())
    }

    @Test
    fun `turning on asks for permissions once and then only reminds`() = showing({ home.uiState }) {
        permissions.missing = listOf(PhonePermission.NOTIFICATIONS)
        val alarm = ready.alarms.first()

        home.turn(alarm, true) { opened += it }
        assertEquals(listOf(alarm.id), opened)
        assertEquals(Need.Allow(PhonePermission.NOTIFICATIONS), ready.need)

        home.turn(alarm, false) { opened += it }
        home.turn(alarm, true) { opened += it }
        assertEquals(1, opened.size)
    }

    @Test
    fun `nothing is asked when nothing is missing`() = showing({ home.uiState }) {
        home.turn(ready.alarms.first(), true) { opened += it }

        assertTrue(opened.isEmpty())
        assertNull(ready.need)
    }

    @Test
    fun `background use alone is no reason to worry on the list`() = showing({ home.uiState }) {
        permissions.missing = listOf(PhonePermission.BACKGROUND)
        save(Alarm(hour = 6, minute = 30, daysOfWeek = everyDay))
        home.look()

        assertNull(ready.need)
    }

    @Test
    fun `a missing permission matters only while an alarm is on`() = showing({ home.uiState }) {
        permissions.missing = listOf(PhonePermission.EXACT_ALARMS)
        home.look()

        assertNull(ready.need)
    }

    @Test
    fun `an own sound that is gone comes after permissions and before updates`() = showing({ home.uiState }) {
        coEvery { sounds.isAvailable(match { it.type == SoundType.CUSTOM }) } returns false
        updates.state.value = UpdateState(UpdateState.Phase.NEEDS_PRESS, "0.2.1")
        val own = SoundConfig(type = SoundType.CUSTOM, customUri = "file:///sounds/1/morning-raga.mp3")
        val alarm = save(Alarm(hour = 6, minute = 30, daysOfWeek = everyDay, soundConfig = own))
        assertEquals(Need.ChooseSound(alarm, "morning-raga.mp3"), ready.need)

        permissions.missing = listOf(PhonePermission.FULL_SCREEN)
        home.look()
        assertEquals(Need.Allow(PhonePermission.FULL_SCREEN), ready.need)

        permissions.missing = emptyList()
        home.look()
        home.turn(alarm, false) {}
        assertEquals(Need.Update(updates.state.value), ready.need)
    }

    @Test
    fun `the update card does what it says`() = showing({ home.uiState }) {
        updates.state.value = UpdateState(UpdateState.Phase.NEEDS_ALLOWING, "0.2.1")
        home.update()
        assertEquals("allow", updates.pressed)

        updates.state.value = UpdateState(UpdateState.Phase.NEEDS_PRESS, "0.2.1")
        home.update()
        assertEquals("install", updates.pressed)
    }

    @Test
    fun `a deleted alarm comes back as it was, and rings`() = showing({ home.uiState }) {
        val alarm = save(Alarm(hour = 6, minute = 30, daysOfWeek = everyDay, label = "Work"))
        home.delete(alarm.id)
        // A swipe can tell twice.
        home.delete(alarm.id)
        assertEquals(alarm, home.deleted.value)
        assertTrue(ready.alarms.none { it.id == alarm.id })

        home.undoDelete()
        home.undoDelete()

        assertEquals(1, ready.alarms.count { it == alarm })
        assertNull(home.deleted.value)
        phone.until("06:31")
        assertEquals("06:30", phone.ringsFor)
    }

    @Test
    fun `only the alarm that was offered is forgotten`() = showing({ home.uiState }) {
        val first = save(Alarm(hour = 5, minute = 0))
        val second = save(Alarm(hour = 5, minute = 30))
        home.delete(first.id)
        home.delete(second.id)

        home.forgetDeleted(first)
        assertEquals(second, home.deleted.value)
        home.forgetDeleted(second)
        assertNull(home.deleted.value)
    }

    @Test
    fun `a snooze is told and can be stopped from the list`() = showing({ home.uiState }) {
        val alarm = save(Alarm(hour = 6, minute = 30, daysOfWeek = everyDay))
        phone.until("06:31")
        phone.ringer.snooze()
        assertTrue(ready.alarms.single { it.id == alarm.id }.snoozedUntil != null)

        home.stopSnooze(alarm)

        phone.until("07:00")
        assertNull(phone.ring)
    }

    @Test
    fun `alarms that cannot be read are said to be unreadable`() {
        phone.store.isBroken = true
        showing({ home.uiState }) { assertEquals(HomeUiState.Unreadable, home.uiState.value) }
    }
}
