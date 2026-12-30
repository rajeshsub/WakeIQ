package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.RingSettings
import com.wakeiq.domain.repository.AlarmRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import timber.log.Timber
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decides what rings. The service only plays what [state] says, and the ringing screen only shows
 * it, so all the rules are here:
 *
 * - An alarm is marked as rung, and set for its next day, the moment it starts to ring.
 * - One alarm rings at a time. Another one that comes due joins it instead of being lost.
 * - When the alarm's row cannot be read, it still rings.
 */
@Singleton
@Suppress("TooManyFunctions") // Every way a ring starts and ends, kept together under one lock.
class AlarmRinger @Inject constructor(
    private val repository: AlarmRepository,
    private val armer: AlarmArmer,
    private val triggers: TriggerSetter,
    private val settings: RingSettingsSource,
    private val session: AlarmSession,
    private val time: TimeSource,
) {
    val state: StateFlow<SessionState> = session.state.asStateFlow()

    /** A trigger fired. [isRepeat] marks one handed over again after the app was closed while ringing. */
    suspend fun onTrigger(trigger: AlarmTrigger, isRepeat: Boolean = false) = session.change {
        val alarm = try {
            repository.getById(trigger.alarmId) ?: return@change
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Timber.e(e, "Could not read alarm ${trigger.alarmId}")
            ringUnread(trigger)
            return@change
        }
        when {
            isRepeat && isInterrupted(alarm, trigger) -> start(alarm, trigger, ringSettings())
            !isDue(alarm, trigger) -> quietly("set alarm ${alarm.id} again") { armer.refresh(alarm) }
            trigger.kind == TriggerKind.WATCH -> watch(alarm, trigger.target)
            session.state.value.ring != null -> join(alarm, trigger)
            else -> ring(alarm, trigger)
        }
    }

    /** Movement was felt: the watched alarm that is due first rings now. */
    suspend fun onMotion() = session.change {
        val current = session.state.value
        val watch = current.watches.minByOrNull { it.target }
        if (watch != null && current.ring == null) {
            ring(
                watch.alarm,
                AlarmTrigger(watch.alarm.id, TriggerKind.RING, watch.target, watch.target),
                isEarly = true,
            )
        }
    }

    suspend fun snooze() = session.change {
        session.state.value.ring?.let { snooze(it.alarm, it.snoozeMinutes) }
        Unit
    }

    suspend fun stop() = session.change {
        session.state.value.ring?.let { showStopped(it.alarm, it.snoozeMinutes) }
        Unit
    }

    /** Takes back a stop: the alarm comes back after one snooze. */
    suspend fun ringAgainLater() = session.change {
        val after = session.state.value.after
        if (after is AfterRing.Stopped) snooze(after.alarm, after.snoozeMinutes)
    }

    suspend fun stopSnooze(id: Long) = session.change {
        quietly("end the snooze of alarm $id") {
            repository.getById(id)?.copy(snoozedUntil = null)?.let {
                repository.save(it)
                armer.arm(it)
            }
        }
        val after = session.state.value.after
        if (after is AfterRing.Snoozed && after.alarm.id == id) showStopped(after.alarm, after.snoozeMinutes)
    }

    /** The ringing screen was closed. */
    fun clearAfter() = session.state.update { it.copy(after = null) }

    // A broken database must not keep anyone asleep: the trigger alone is enough to ring, with the
    // standard sound. Nothing is saved, so the real alarm is untouched if it can be read later.
    private suspend fun ringUnread(trigger: AlarmTrigger) {
        if (trigger.kind == TriggerKind.WATCH || session.state.value.ring != null) return
        val at = trigger.target.atZone(time.now().zone)
        start(Alarm(id = trigger.alarmId, hour = at.hour, minute = at.minute), trigger, ringSettings())
    }

    // The ring for this trigger had begun, so it is marked, but nothing rings any more.
    private fun isInterrupted(alarm: Alarm, trigger: AlarmTrigger): Boolean = when {
        session.state.value.ring != null || isStale(trigger, RingTimes.UNSTOPPED_LIMIT) -> false
        trigger.kind == TriggerKind.SNOOZE -> alarm.snoozedUntil == null
        else -> alarm.lastRingAt == trigger.target
    }

    // A trigger can outlive what it was set for: the alarm was changed a moment ago, or the phone's
    // clock jumped ahead and fired everything it skipped.
    private fun isStale(trigger: AlarmTrigger, limit: Duration = RingTimes.LATE_LIMIT): Boolean =
        Duration.between(trigger.target, time.now()) > limit

    private fun isDue(alarm: Alarm, trigger: AlarmTrigger): Boolean = !isStale(trigger) &&
        when (trigger.kind) {
            // Ending a snooze also cancels its trigger. So if one comes and no snooze is stored, the
            // snooze could not be saved, and the alarm must still come back.
            TriggerKind.SNOOZE -> alarm.snoozedUntil == null || alarm.snoozedUntil == trigger.target
            else -> RingTimes.isWaitingFor(alarm, trigger.target, time.now())
        }

    // While another alarm rings there is nobody asleep to watch. The ring trigger still comes.
    private suspend fun watch(alarm: Alarm, target: Instant) {
        val sensitivity = ringSettings().sensitivity
        session.state.update { state ->
            val others = state.watches.filterNot { it.alarm.id == alarm.id }
            if (state.ring == null) state.copy(watches = others + Watch(alarm, target, sensitivity)) else state
        }
    }

    private suspend fun ring(alarm: Alarm, trigger: AlarmTrigger, isEarly: Boolean = false) {
        val settings = ringSettings()
        val rung = alarm.afterRing(trigger)
        start(rung, trigger, settings, isEarly)
        quietly("mark alarm ${alarm.id} as rung") { repository.save(rung) }
        quietly("set the next day of alarm ${alarm.id}") { armer.arm(rung) }
    }

    // Full at the set time, whatever made it start late. Woken early or after a snooze, it takes a
    // whole gentle start.
    private fun start(alarm: Alarm, trigger: AlarmTrigger, settings: RingSettings, isEarly: Boolean = false) {
        val now = time.now().toInstant()
        val gentle = now.plus(Duration.ofMinutes(settings.gentleStartMinutes.toLong()))
        val fullAt = when {
            alarm.isNap -> now
            isEarly || trigger.kind == TriggerKind.SNOOZE -> gentle
            else -> maxOf(now, trigger.target)
        }
        session.state.value =
            SessionState(ring = Ring(alarm, trigger.target, now, fullAt, settings.snoozeMinutes, isEarly))
    }

    // The other alarm is due while one rings. When it is set for later it is put off until then,
    // because the first may be stopped by that time. Otherwise it joins, and at its set time the
    // sound goes to full.
    private suspend fun join(alarm: Alarm, trigger: AlarmTrigger) {
        val now = time.now().toInstant()
        val isLater = now < trigger.target && trigger.target != session.state.value.ring?.target
        if (trigger.kind == TriggerKind.RING && isLater) {
            triggers.set(trigger.copy(fireAt = trigger.target))
            return
        }
        session.state.update { state ->
            state.copy(ring = state.ring?.let { it.copy(fullAt = minOf(it.fullAt, maxOf(now, trigger.target))) })
        }
        val rung = alarm.afterRing(trigger)
        quietly("mark alarm ${alarm.id} as rung") { repository.save(rung) }
        quietly("set the next day of alarm ${alarm.id}") { armer.arm(rung) }
    }

    private suspend fun snooze(ringing: Alarm, minutes: Int) {
        val until = time.now().plusMinutes(minutes.toLong()).toInstant().truncatedTo(ChronoUnit.MILLIS)
        val stored = quietly("read alarm ${ringing.id}") { repository.getById(ringing.id) }?.copy(snoozedUntil = until)
        val latest = stored ?: ringing.copy(snoozedUntil = until)
        if (stored != null) quietly("keep the snooze of alarm ${ringing.id}") { repository.save(stored) }
        quietly("set the snooze of alarm ${ringing.id}") { armer.arm(latest) }
        session.state.value = SessionState(after = AfterRing.Snoozed(latest, minutes, until))
    }

    private suspend fun showStopped(alarm: Alarm, snoozeMinutes: Int) {
        // Usually all are set already. Not so when the storage failed while this one started to ring.
        quietly("set the alarms again") { armer.armAll() }
        val now = time.now()
        val next = quietly("read the next ring") { ComingRing.first(repository.getAll(), RingSettings(), now)?.at }
        session.state.value = SessionState(after = AfterRing.Stopped(alarm, snoozeMinutes, next))
    }

    private suspend fun ringSettings(): RingSettings =
        quietly("read the settings") { settings.ringSettings.first() } ?: RingSettings()

    private fun Alarm.afterRing(trigger: AlarmTrigger): Alarm = if (trigger.kind == TriggerKind.SNOOZE) {
        copy(snoozedUntil = null)
    } else {
        copy(lastRingAt = trigger.target, isEnabled = isEnabled && isRecurring, snoozedUntil = null)
    }
}
