package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.RingSettings
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZonedDateTime

enum class TriggerKind {
    /** Start watching for movement. */
    WATCH,

    /** Start ringing. */
    RING,

    /** A snooze is over. */
    SNOOZE,
}

/** One wake-up asked of the phone. [target] is the set time it serves, or the end of the snooze. */
data class AlarmTrigger(val alarmId: Long, val kind: TriggerKind, val fireAt: Instant, val target: Instant)

/** The phone's alarm clock. An alarm holds at most one trigger of each kind. */
interface TriggerSetter {
    fun set(trigger: AlarmTrigger)
    fun cancelAll(alarmId: Long)
}

interface RingSettingsSource {
    val ringSettings: Flow<RingSettings>
}

/** Now, in the phone's current time zone. */
fun interface TimeSource {
    fun now(): ZonedDateTime
}
