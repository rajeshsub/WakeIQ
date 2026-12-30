package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.RingSettings
import java.time.ZoneId
import java.time.ZonedDateTime

/** How and when an alarm rings next, for the screens that tell. */
sealed interface ComingRing {
    val at: ZonedDateTime

    data class AfterSnooze(override val at: ZonedDateTime) : ComingRing

    /** At full sound from the start, for a nap. */
    data class AtOnce(override val at: ZonedDateTime) : ComingRing

    data class Gentle(
        override val at: ZonedDateTime,
        /** When the quiet start is, or null when there is no time left for one before [at]. */
        val quietFrom: ZonedDateTime?,
        /** When movement can start to bring the ring forward. */
        val watchFrom: ZonedDateTime?,
        /** The phone is watching for movement right now. */
        val isWatched: Boolean = false,
    ) : ComingRing

    companion object {
        fun of(alarm: Alarm, settings: RingSettings, now: ZonedDateTime, isWatched: Boolean = false): ComingRing? {
            val snoozed = alarm.snoozedUntil?.atZone(now.zone)?.takeIf { it > now }
            val next = RingTimes.next(alarm, now)
            return when {
                snoozed != null && (next == null || snoozed <= next) -> AfterSnooze(snoozed)
                next == null -> null
                alarm.isNap -> AtOnce(next)
                else -> gentle(alarm, next, settings, now).copy(isWatched = isWatched)
            }
        }

        /** The first ring among [alarms]. [watched] holds the ids of those being watched now. */
        fun first(
            alarms: List<Alarm>,
            settings: RingSettings,
            now: ZonedDateTime,
            watched: Set<Long> = emptySet(),
        ): ComingRing? = alarms.mapNotNull { of(it, settings, now, it.id in watched) }.minByOrNull { it.at.toInstant() }

        private fun gentle(alarm: Alarm, next: ZonedDateTime, settings: RingSettings, now: ZonedDateTime): Gentle {
            val triggers = RingTimes.triggers(alarm, next, settings, now)
            fun startOf(kind: TriggerKind, zone: ZoneId) = triggers.find { it.kind == kind }?.fireAt?.atZone(zone)
            return Gentle(
                at = next,
                quietFrom = startOf(TriggerKind.RING, now.zone)?.takeIf { it < next },
                watchFrom = startOf(TriggerKind.WATCH, now.zone),
            )
        }
    }
}
