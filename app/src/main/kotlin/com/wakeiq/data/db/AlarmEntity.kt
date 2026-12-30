package com.wakeiq.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.SoundConfig
import com.wakeiq.domain.model.SoundType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: String,
    val isEnabled: Boolean,
    val soundType: String,
    val bundledSoundName: String,
    val customUri: String?,
    val peakVolume: Float,
    val label: String,
    val useSmartWake: Boolean,
    val colorIndex: Int,
    val onceOn: String?,
    val isNap: Boolean,
    val lastRingAt: Long?,
    val snoozedUntil: Long?,
) {
    fun toDomain(): Alarm = Alarm(
        id = id,
        hour = hour,
        minute = minute,
        daysOfWeek = daysOfWeek.split(",")
            .filter { it.isNotEmpty() }
            .map { DayOfWeek.valueOf(it) }
            .toSet(),
        isEnabled = isEnabled,
        soundConfig = SoundConfig(
            type = SoundType.valueOf(soundType),
            bundledSound = runCatching { BundledSound.valueOf(bundledSoundName) }
                .getOrDefault(BundledSound.BIRDS_LIGHT_RAIN),
            customUri = customUri,
            peakVolume = peakVolume,
        ),
        label = label,
        useSmartWake = useSmartWake,
        colorIndex = colorIndex,
        onceOn = onceOn?.let(LocalDate::parse),
        isNap = isNap,
        lastRingAt = lastRingAt?.let(Instant::ofEpochMilli),
        snoozedUntil = snoozedUntil?.let(Instant::ofEpochMilli),
    )
}

fun Alarm.toEntity(): AlarmEntity = AlarmEntity(
    id = id,
    hour = hour,
    minute = minute,
    daysOfWeek = daysOfWeek.joinToString(",") { it.name },
    isEnabled = isEnabled,
    soundType = soundConfig.type.name,
    bundledSoundName = soundConfig.bundledSound.name,
    customUri = soundConfig.customUri,
    peakVolume = soundConfig.peakVolume,
    label = label,
    useSmartWake = useSmartWake,
    colorIndex = colorIndex,
    onceOn = onceOn?.toString(),
    isNap = isNap,
    lastRingAt = lastRingAt?.toEpochMilli(),
    snoozedUntil = snoozedUntil?.toEpochMilli(),
)
