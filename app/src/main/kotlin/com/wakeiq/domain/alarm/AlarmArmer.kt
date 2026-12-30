package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.repository.AlarmRepository
import kotlinx.coroutines.flow.first
import java.time.ZonedDateTime
import javax.inject.Inject

/** Turns what an alarm says into triggers on the phone. Callers hold the session's lock. */
class AlarmArmer @Inject constructor(
    private val repository: AlarmRepository,
    private val triggers: TriggerSetter,
    private val settings: RingSettingsSource,
    private val time: TimeSource,
) {
    /** Replaces everything set for the alarm by what it needs from now on. */
    suspend fun arm(alarm: Alarm) {
        val now = time.now()
        val planned = plan(alarm, now)
        triggers.cancelAll(alarm.id)
        planned.forEach(triggers::set)
    }

    /**
     * Sets every alarm again. Runs when the app opens, after a restart, an update, or a change of
     * clock or time zone: at those moments Android may have dropped or misplaced the triggers.
     */
    suspend fun armAll() {
        repository.getAll().forEach { alarm -> quietly("set alarm ${alarm.id}") { refresh(alarm) } }
    }

    suspend fun refresh(stored: Alarm) {
        val alarm = settled(stored, time.now())
        // On a full phone nothing can be saved, but it can still ring.
        if (alarm != stored) quietly("save alarm ${alarm.id}") { repository.save(alarm) }
        arm(alarm)
    }

    // Clears what the phone slept through: a one-time alarm whose day has gone, a snooze that ended.
    private fun settled(alarm: Alarm, now: ZonedDateTime): Alarm {
        val dated = if (alarm.isEnabled && !alarm.isRecurring && alarm.onceOn == null) {
            alarm.copy(onceOn = RingTimes.onceDate(alarm.hour, alarm.minute, now))
        } else {
            alarm
        }
        val isOver = dated.isEnabled && RingTimes.next(dated, now) == null && RingTimes.justMissed(dated, now) == null
        val isSnoozeOver = dated.snoozedUntil?.let { it < now.minus(RingTimes.LATE_LIMIT).toInstant() } ?: false
        return dated.copy(
            isEnabled = dated.isEnabled && !isOver,
            snoozedUntil = dated.snoozedUntil.takeUnless { isSnoozeOver },
        )
    }

    private suspend fun plan(alarm: Alarm, now: ZonedDateTime): List<AlarmTrigger> = buildList {
        val late = now.plus(RingTimes.LATE_START).toInstant()
        alarm.snoozedUntil?.let { end ->
            add(AlarmTrigger(alarm.id, TriggerKind.SNOOZE, if (end < now.toInstant()) late else end, end))
        }
        val missed = RingTimes.justMissed(alarm, now)
        val next = RingTimes.next(alarm, now)
        if (missed != null) {
            // Its ring sets the next day.
            add(AlarmTrigger(alarm.id, TriggerKind.RING, late, missed.toInstant()))
        } else if (next != null) {
            addAll(RingTimes.triggers(alarm, next, settings.ringSettings.first(), now))
        }
    }
}
