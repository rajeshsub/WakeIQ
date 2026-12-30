package com.wakeiq.presentation.permissions

import androidx.lifecycle.SavedStateHandle
import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.data.phone.PhonePermission.BACKGROUND
import com.wakeiq.data.phone.PhonePermission.EXACT_ALARMS
import com.wakeiq.data.phone.PhonePermission.FULL_SCREEN
import com.wakeiq.data.phone.PhonePermission.NOTIFICATIONS
import com.wakeiq.domain.model.Alarm
import com.wakeiq.presentation.ScreenTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PermissionsViewModelTest : ScreenTest() {
    private fun screen(alarmId: Long? = null) =
        PermissionsViewModel(SavedStateHandle(mapOf("alarm" to alarmId)), phone.store, permissions, phone.book)

    @Test
    fun `a permission that was granted stays in view`() {
        permissions.missing = listOf(NOTIFICATIONS, BACKGROUND)
        val screen = screen()
        screen.ask(NOTIFICATIONS)
        assertEquals(listOf(NOTIFICATIONS), permissions.asked)

        permissions.missing = listOf(BACKGROUND)
        screen.look()

        assertEquals(listOf(NOTIFICATIONS, BACKGROUND), screen.uiState.value.listed)
        assertEquals(listOf(BACKGROUND), screen.uiState.value.missing)
    }

    @Test
    fun `one that went missing meanwhile joins the list`() {
        permissions.missing = listOf(BACKGROUND)
        val screen = screen()
        permissions.missing = listOf(FULL_SCREEN, BACKGROUND)
        screen.look()

        assertEquals(listOf(BACKGROUND, FULL_SCREEN), screen.uiState.value.listed)
    }

    @Test
    fun `it names the alarm that was just turned on`() = showing({ phone.book.alarms }) {
        val alarm = phone.book.save(Alarm(hour = 6, minute = 0))

        assertEquals(alarm, screen(alarm.id).uiState.value.alarm)
        assertNull(screen(PermissionsViewModel.NO_ALARM).uiState.value.alarm)
        assertNull(screen().uiState.value.alarm)
    }

    @Test
    fun `alarms are set as soon as Android allows exact ones`() = showing({ phone.book.alarms }) {
        permissions.missing = listOf(EXACT_ALARMS)
        val screen = screen()
        phone.book.save(Alarm(hour = 6, minute = 0))
        phone.pending.clear()

        screen.look()
        assertEquals(emptyList<String>(), phone.ringTriggers())

        permissions.missing = emptyList<PhonePermission>()
        screen.look()
        assertEquals(listOf("2026-06-02T05:55"), phone.ringTriggers())
    }
}
