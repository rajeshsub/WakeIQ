package com.wakeiq.presentation.settings

import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.MotionSensitivity
import com.wakeiq.domain.model.RingSettings
import com.wakeiq.presentation.FakeUpdates
import com.wakeiq.presentation.ScreenTest
import com.wakeiq.update.UpdateState
import kotlinx.coroutines.flow.first
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek

class SettingsViewModelTest : ScreenTest() {
    private val screen by lazy { SettingsViewModel(prefs, phone.book, permissions, updates).kept() }
    private val shown get() = screen.uiState.value

    @Test
    fun `each setting is kept and shown`() = showing({ screen.uiState }) {
        screen.setGentleStart(10)
        screen.setSmartWindow(20)
        screen.setSensitivity(MotionSensitivity.LOW)
        screen.setSnooze(5)
        screen.setWarmScreen(false)
        screen.setUpdatesByThemselves(false)

        assertEquals(RingSettings(10, 20, MotionSensitivity.LOW, 5), shown.ring)
        assertFalse(shown.isScreenWarm)
        assertFalse(shown.updatesByThemselves)
    }

    @Test
    fun `a change counts for alarms that are already set`() = showing({ screen.uiState }) {
        phone.book.save(Alarm(hour = 7, minute = 0, daysOfWeek = DayOfWeek.entries.toSet()))
        assertEquals(listOf("2026-06-02T06:55"), phone.ringTriggers())

        screen.setGentleStart(10)

        assertEquals(listOf("2026-06-02T06:50"), phone.ringTriggers())
    }

    @Test
    fun `it looks again for missing permissions`() = showing({ screen.uiState }) {
        assertFalse(shown.needsPermissions)
        permissions.missing = listOf(PhonePermission.BACKGROUND)
        screen.look()
        assertTrue(shown.needsPermissions)
    }

    @Test
    fun `the update button does what it says`() = showing({ screen.uiState }) {
        fun pressAt(phase: UpdateState.Phase): String {
            updates.state.value = UpdateState(phase, "0.2.1")
            screen.update()
            return updates.pressed
        }
        assertEquals("check", pressAt(UpdateState.Phase.NOT_CHECKED))
        assertEquals("check", pressAt(UpdateState.Phase.UP_TO_DATE))
        assertEquals("check", pressAt(UpdateState.Phase.REFUSED))
        assertEquals("install", pressAt(UpdateState.Phase.WAITING))
        assertEquals("allow", pressAt(UpdateState.Phase.NEEDS_ALLOWING))
        assertEquals("install", pressAt(UpdateState.Phase.NEEDS_PRESS))
    }

    @Test
    fun `a build that cannot update itself says nothing about updates`() {
        val foss = SettingsViewModel(prefs, phone.book, permissions, FakeUpdates(canUpdate = false))
        assertNull(foss.uiState.value.update)
        showing({ foss.uiState }) { assertNull(foss.uiState.first().update) }
    }

    @Test
    fun `steps end where the choices end`() {
        assertEquals(Step(1, null, 2), SettingsUiState(RingSettings(gentleStartMinutes = 1)).gentleStart)
        assertEquals(Step(30, 29, null), SettingsUiState(RingSettings(snoozeMinutes = 30)).snooze)
    }

    @Test
    fun `smart wake offers only times that start before the gentle start`() {
        fun smart(gentle: Int, window: Int) =
            SettingsUiState(RingSettings(gentleStartMinutes = gentle, smartWindowMinutes = window)).smartWake

        assertEquals(Step(30, 25, null), smart(5, 30))
        assertEquals(Step(10, 0, 15), smart(5, 10))
        assertEquals(Step(0, null, 20), smart(15, 0))
        assertEquals(Step(12, 10, 15), smart(5, 12))
    }
}
