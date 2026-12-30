package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.repository.AlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** Everything the user does to alarms. Each change sets the phone's triggers in the same step. */
class AlarmBook @Inject constructor(
    private val repository: AlarmRepository,
    private val armer: AlarmArmer,
    private val session: AlarmSession,
    private val time: TimeSource,
) {
    val alarms: Flow<List<Alarm>> get() = repository.observeAll()

    /** Saves the alarm as given. A new time or new days start it afresh. */
    suspend fun save(alarm: Alarm): Alarm = session.change {
        val old = if (alarm.id == 0L) null else repository.getById(alarm.id)
        val saved = if (old != null && alarm.goesOnFrom(old)) {
            alarm.copy(
                isEnabled = old.isEnabled,
                onceOn = old.onceOn,
                isNap = old.isNap,
                lastRingAt = old.lastRingAt,
                snoozedUntil = old.snoozedUntil,
            )
        } else {
            alarm.dated()
        }
        store(saved)
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) = session.change {
        repository.getById(id)?.let { alarm ->
            when {
                !enabled -> store(alarm.copy(isEnabled = false, snoozedUntil = null))
                !alarm.isEnabled -> store(alarm.copy(isEnabled = true).dated())
                else -> Unit
            }
        }
        Unit
    }

    /** Deletes the alarm and returns it as it was, for [restore]. */
    suspend fun delete(id: Long): Alarm? = session.change {
        repository.getById(id)?.also {
            repository.delete(id)
            forgetWatch(id)
            armer.arm(it.copy(isEnabled = false, snoozedUntil = null))
        }
    }

    suspend fun restore(alarm: Alarm) = session.change {
        store(alarm)
        Unit
    }

    suspend fun armAll() = session.change { armer.armAll() }

    private suspend fun store(alarm: Alarm): Alarm {
        val stored = alarm.copy(id = repository.save(alarm))
        forgetWatch(stored.id)
        armer.arm(stored)
        return stored
    }

    private fun forgetWatch(id: Long) = session.state.update { state ->
        state.copy(watches = state.watches.filterNot { it.alarm.id == id })
    }

    // The day and the nap rule of a one-time alarm are decided now, not again at every restart. A
    // repeating one counts from now, so it does not ring for the 7:00 that was five minutes ago.
    private fun Alarm.dated(): Alarm {
        val now = time.now()
        return if (isRecurring) {
            copy(onceOn = null, isNap = false, lastRingAt = now.toInstant(), snoozedUntil = null)
        } else {
            copy(
                onceOn = RingTimes.onceDate(hour, minute, now),
                isNap = RingTimes.isNap(hour, minute, now),
                lastRingAt = null,
                snoozedUntil = null,
            )
        }
    }

    private fun Alarm.goesOnFrom(old: Alarm): Boolean {
        val hasSameTimes = hour == old.hour && minute == old.minute && daysOfWeek == old.daysOfWeek
        return hasSameTimes && isEnabled && old.isOn
    }
}
