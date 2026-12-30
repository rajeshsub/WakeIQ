package com.wakeiq.presentation.edit

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.SoundConfig
import com.wakeiq.domain.model.SoundType
import kotlinx.serialization.Serializable
import java.time.DayOfWeek

/** An alarm while it is being edited: what the user can change, and nothing else. */
@Serializable
data class AlarmDraft(
    val id: Long = 0L,
    val hour: Int = 7,
    val minute: Int = 0,
    val days: Set<DayOfWeek> = emptySet(),
    val name: String = "",
    val sound: BundledSound = BundledSound.BIRDS_LIGHT_RAIN,
    val ownSound: String? = null,
    val volume: Float = SoundConfig().peakVolume,
    val useSmartWake: Boolean = true,
    val colorIndex: Int = 0,
) {
    val isNew: Boolean get() = id == 0L

    fun toAlarm(): Alarm = Alarm(
        id = id,
        hour = hour,
        minute = minute,
        daysOfWeek = days,
        soundConfig = SoundConfig(
            type = if (ownSound == null) SoundType.BUNDLED else SoundType.CUSTOM,
            bundledSound = sound,
            customUri = ownSound,
            peakVolume = volume,
        ),
        label = name.trim(),
        useSmartWake = useSmartWake,
        colorIndex = colorIndex,
    )

    companion object {
        fun of(alarm: Alarm) = AlarmDraft(
            id = alarm.id,
            hour = alarm.hour,
            minute = alarm.minute,
            days = alarm.daysOfWeek,
            name = alarm.label,
            sound = alarm.soundConfig.bundledSound,
            ownSound = alarm.soundConfig.customUri.takeIf { alarm.soundConfig.type == SoundType.CUSTOM },
            volume = alarm.soundConfig.peakVolume,
            useSmartWake = alarm.useSmartWake,
            colorIndex = alarm.colorIndex,
        )
    }
}
