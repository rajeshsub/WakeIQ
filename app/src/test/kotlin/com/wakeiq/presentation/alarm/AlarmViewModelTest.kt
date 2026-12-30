package com.wakeiq.presentation.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.presentation.ScreenTest
import com.wakeiq.presentation.now
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek

class AlarmViewModelTest : ScreenTest() {
    private val screen by lazy { AlarmViewModel(phone.ringer, phone.time).kept() }

    private suspend fun ringAtSix() {
        phone.book.save(Alarm(hour = 6, minute = 0, daysOfWeek = DayOfWeek.entries.toSet()))
        phone.until("06:00")
    }

    @Test
    fun `snooze, then stop the snooze`() = showing({ screen.state }) {
        ringAtSix()
        screen.snooze()
        val snoozed = screen.state.now as RingScreenState.Snoozed
        assertEquals("06:09", snoozed.until.toLocalTime().toString())

        screen.stopSnooze(snoozed.alarmId)

        assertTrue(screen.state.value is RingScreenState.Stopped)
        assertNull(phone.store.getById(snoozed.alarmId)?.snoozedUntil)
    }

    @Test
    fun `stop, think again, and it rings once more`() = showing({ screen.state }) {
        ringAtSix()
        screen.stop()
        assertEquals(
            "2026-06-03T06:00",
            (screen.state.now as RingScreenState.Stopped).next?.toLocalDateTime().toString(),
        )

        screen.ringAgainLater()

        assertTrue(screen.state.value is RingScreenState.Snoozed)
        phone.until("06:09")
        assertEquals("06:09", phone.ringsFor)
    }

    @Test
    fun `closing leaves nothing to show`() = showing({ screen.state }) {
        ringAtSix()
        screen.stop()
        screen.close()

        assertNull(screen.state.value)
    }
}
