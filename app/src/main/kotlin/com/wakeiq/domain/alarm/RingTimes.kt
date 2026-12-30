package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.RingSettings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** When alarms ring. Pure calendar arithmetic, so every rule here has a unit test. */
object RingTimes {
    /** Smart wake looks for light sleep, which needs a full sleep cycle first. */
    val NAP_LIMIT: Duration = Duration.ofMinutes(90)

    /** A ring that was due while the phone was off still counts for this long. */
    val LATE_LIMIT: Duration = Duration.ofMinutes(10)

    /**
     * How long a ring that nobody stopped starts again after Android has ended the app. Longer than
     * anyone oversleeps, and well short of the next day's ring.
     */
    val UNSTOPPED_LIMIT: Duration = Duration.ofHours(12)

    /**
     * How long a late ring waits. In the first seconds after a restart Android 15 lets no app start
     * the kind of service that plays sound.
     */
    val LATE_START: Duration = Duration.ofSeconds(30)

    // Gentle start and smart wake ring at most an hour ahead of the set time. A last ring further
    // ahead than this can only come from a clock that was wrong and has been put back.
    private val RUNG_AHEAD_LIMIT: Duration = Duration.ofHours(2)

    // A weekly alarm stopped just before midnight comes back eight days later, counted from today.
    private const val DAYS_AHEAD = 8L

    /** The alarm's next set time, or null when it is off or its one day has passed. */
    fun next(alarm: Alarm, now: ZonedDateTime): ZonedDateTime? {
        if (!alarm.isEnabled) return null
        val after = maxOf(now.toInstant(), believableLastRing(alarm, now) ?: Instant.MIN)
        return candidates(alarm, now).firstOrNull { it.toInstant() > after }
    }

    /** A set time that came within [LATE_LIMIT] while nothing could ring, or null. */
    fun justMissed(alarm: Alarm, now: ZonedDateTime): ZonedDateTime? {
        if (!alarm.isEnabled) return null
        val today = now.toLocalDate()
        return listOf(today, today.minusDays(1)).map { alarm.at(it, now) }.firstOrNull { due ->
            due <= now && Duration.between(due, now) <= LATE_LIMIT && isWaitingFor(alarm, due.toInstant(), now)
        }
    }

    /** True when [target] is a set time of the alarm as it stands now, and it has not rung for it. */
    fun isWaitingFor(alarm: Alarm, target: Instant, now: ZonedDateTime): Boolean {
        val date = target.atZone(now.zone).toLocalDate()
        val isItsDay = if (alarm.isRecurring) date.dayOfWeek in alarm.daysOfWeek else (alarm.onceOn ?: date) == date
        return alarm.isEnabled && isItsDay && alarm.at(date, now).toInstant() == target && !hasRung(alarm, target, now)
    }

    /** The first day a one-time alarm set now would ring. */
    fun onceDate(hour: Int, minute: Int, now: ZonedDateTime): LocalDate {
        val today = now.toLocalDate()
        val isAhead = ZonedDateTime.of(today, LocalTime.of(hour, minute), now.zone).isAfter(now)
        return if (isAhead) today else today.plusDays(1)
    }

    fun isNap(hour: Int, minute: Int, now: ZonedDateTime): Boolean {
        val ring = ZonedDateTime.of(onceDate(hour, minute, now), LocalTime.of(hour, minute), now.zone)
        return Duration.between(now, ring) < NAP_LIMIT
    }

    /**
     * The wake-ups that lead to a ring at [target]. Sound starts a gentle start ahead of it, so it is
     * full on time, and smart wake watches for movement before that. A start that is already past
     * moves to the set time itself.
     */
    fun triggers(alarm: Alarm, target: ZonedDateTime, settings: RingSettings, now: ZonedDateTime): List<AlarmTrigger> {
        val gentle = if (alarm.isNap) 0L else settings.gentleStartMinutes.toLong()
        val start = target.minusMinutes(gentle).takeIf { it.isAfter(now) } ?: target
        val ring = AlarmTrigger(alarm.id, TriggerKind.RING, start.toInstant(), target.toInstant())
        val watchFrom = target.minusMinutes(settings.smartWindowMinutes.toLong())
        val canWatch = alarm.useSmartWake && !alarm.isNap && watchFrom.isAfter(now) && watchFrom.isBefore(start)
        return if (canWatch) {
            listOf(
                ring.copy(kind = TriggerKind.WATCH, fireAt = watchFrom.toInstant()),
                ring,
            )
        } else {
            listOf(ring)
        }
    }

    private fun candidates(alarm: Alarm, now: ZonedDateTime): Sequence<ZonedDateTime> {
        val today = now.toLocalDate()
        return if (alarm.isRecurring) {
            (0L..DAYS_AHEAD).asSequence()
                .map { today.plusDays(it) }
                .filter { it.dayOfWeek in alarm.daysOfWeek }
                .map { alarm.at(it, now) }
        } else {
            sequenceOf(alarm.at(alarm.onceOn ?: onceDate(alarm.hour, alarm.minute, now), now))
        }
    }

    private fun hasRung(alarm: Alarm, target: Instant, now: ZonedDateTime): Boolean =
        believableLastRing(alarm, now)?.let { target <= it } ?: false

    private fun believableLastRing(alarm: Alarm, now: ZonedDateTime): Instant? =
        alarm.lastRingAt?.takeIf { it <= now.toInstant().plus(RUNG_AHEAD_LIMIT) }

    // A time the clocks skip that day moves on by the length of the gap, as java.time does.
    private fun Alarm.at(date: LocalDate, now: ZonedDateTime): ZonedDateTime =
        ZonedDateTime.of(date, LocalTime.of(hour, minute), now.zone)
}
