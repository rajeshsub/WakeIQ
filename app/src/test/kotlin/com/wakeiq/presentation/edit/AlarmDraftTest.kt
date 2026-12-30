package com.wakeiq.presentation.edit

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.SoundConfig
import com.wakeiq.domain.model.SoundType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant

class AlarmDraftTest {
    private val alarm = Alarm(
        id = 3,
        hour = 6,
        minute = 45,
        daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
        soundConfig = SoundConfig(BundledSound.PIANO, own = "file:///sounds/1/raga.mp3", volume = 0.5f),
        label = "Work",
        useSmartWake = false,
        colorIndex = 4,
    )

    private fun SoundConfig(sound: BundledSound, own: String?, volume: Float) =
        SoundConfig(if (own == null) SoundType.BUNDLED else SoundType.CUSTOM, sound, own, volume)

    @Test
    fun `everything the form shows survives the way there and back`() {
        assertEquals(alarm, AlarmDraft.of(alarm).toAlarm())
        val bundled = alarm.copy(soundConfig = SoundConfig(BundledSound.PIANO, own = null, volume = 0.5f))
        assertEquals(bundled, AlarmDraft.of(bundled).toAlarm())
    }

    @Test
    fun `when it last rang is not part of the form`() {
        assertNull(AlarmDraft.of(alarm.copy(lastRingAt = Instant.EPOCH)).toAlarm().lastRingAt)
    }

    @Test
    fun `spaces around a name are not kept`() {
        assertEquals("Work", AlarmDraft(name = "  Work ").toAlarm().label)
    }
}
