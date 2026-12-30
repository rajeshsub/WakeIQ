package com.wakeiq.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.wakeiq.domain.model.MotionSensitivity
import com.wakeiq.domain.model.RingSettings
import com.wakeiq.presentation.MemoryStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class AppPreferencesTest {
    private val store = MemoryStore()
    private val prefs = AppPreferences(store)

    @Test
    fun `a new phone has the standard settings`() = runTest {
        assertEquals(RingSettings(5, 30, MotionSensitivity.MEDIUM, 9), prefs.ringSettings.first())
        assertTrue(prefs.warmScreen.first())
        assertTrue(prefs.updatesByThemselves.first())
        assertFalse(prefs.firstAlarmsAdded.first())
        assertFalse(prefs.permissionsShown.first())
    }

    @Test
    fun `what is set is kept`() = runTest {
        prefs.setGentleStart(7)
        prefs.setSmartWindow(0)
        prefs.setSensitivity(MotionSensitivity.HIGH)
        prefs.setSnooze(3)
        prefs.setWarmScreen(false)
        prefs.setUpdatesByThemselves(false)
        prefs.markFirstAlarmsAdded()
        prefs.markPermissionsShown()

        assertEquals(RingSettings(7, 0, MotionSensitivity.HIGH, 3), prefs.ringSettings.first())
        assertFalse(prefs.warmScreen.first())
        assertFalse(prefs.updatesByThemselves.first())
        assertTrue(prefs.firstAlarmsAdded.first())
        assertTrue(prefs.permissionsShown.first())
    }

    @Test
    fun `settings from 0_1 still count, and wild ones come back into range`() = runTest {
        store.data.value = mutablePreferencesOf(
            intPreferencesKey("ramp_duration_minutes") to 99,
            intPreferencesKey("smart_window_minutes") to 60,
            intPreferencesKey("motion_sensitivity") to 7,
            intPreferencesKey("snooze_duration_minutes") to 0,
        )

        assertEquals(RingSettings(15, 30, MotionSensitivity.MEDIUM, 1), prefs.ringSettings.first())
    }

    @Test
    fun `a settings file that cannot be read does not stop an alarm`() = runTest {
        val broken = mockk<DataStore<Preferences>> { every { data } returns flow { throw IOException("disk") } }

        assertEquals(RingSettings(), AppPreferences(broken).ringSettings.first())
    }
}
