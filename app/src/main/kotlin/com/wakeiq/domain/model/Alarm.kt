package com.wakeiq.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

data class Alarm(
    val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    val isEnabled: Boolean = true,
    val soundConfig: SoundConfig = SoundConfig(),
    val label: String = "",
    val useSmartWake: Boolean = true,
    val colorIndex: Int = 0,
    /** The day a one-time alarm rings, decided when it is saved or turned on. */
    val onceOn: LocalDate? = null,
    /** Set for a one-time alarm less than a sleep cycle away: it rings at full sound at once. */
    val isNap: Boolean = false,
    /** The set time of the latest ring. The next ring always comes strictly after it. */
    val lastRingAt: Instant? = null,
    val snoozedUntil: Instant? = null,
) {
    val isRecurring: Boolean get() = daysOfWeek.isNotEmpty()

    /** What the switch shows: a one-time alarm is still on while its snooze is running. */
    val isOn: Boolean get() = isEnabled || snoozedUntil != null
}
