package com.wakeiq.presentation.alarm

import com.wakeiq.domain.alarm.AfterRing
import com.wakeiq.domain.alarm.Ring
import com.wakeiq.domain.alarm.SessionState
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/** What the ringing screen shows, before it is put into words. */
sealed interface RingScreenState {
    val now: ZonedDateTime
    val snoozeMinutes: Int

    data class Ringing(
        override val now: ZonedDateTime,
        override val snoozeMinutes: Int,
        val name: String,
        val setFor: ZonedDateTime,
        /** When sound and light are full, or null once they are. */
        val fullAt: ZonedDateTime?,
        val isEarly: Boolean,
        /** From 0, dark and quiet, to 1. */
        val progress: Float,
    ) : RingScreenState

    data class Snoozed(
        override val now: ZonedDateTime,
        override val snoozeMinutes: Int,
        val alarmId: Long,
        val until: ZonedDateTime,
    ) : RingScreenState

    data class Stopped(override val now: ZonedDateTime, override val snoozeMinutes: Int, val next: ZonedDateTime?) :
        RingScreenState

    companion object {
        /** Null when there is nothing to show and the screen can close. */
        fun of(session: SessionState, now: ZonedDateTime): RingScreenState? {
            val after = session.after
            return when {
                session.ring != null -> ringing(session.ring, now)
                after is AfterRing.Snoozed ->
                    Snoozed(now, after.snoozeMinutes, after.alarm.id, after.until.atZone(now.zone))
                after is AfterRing.Stopped -> Stopped(now, after.snoozeMinutes, after.next)
                else -> null
            }
        }

        private fun ringing(ring: Ring, now: ZonedDateTime): Ringing {
            val target = ring.target.atZone(now.zone)
            return Ringing(
                now = now,
                snoozeMinutes = ring.snoozeMinutes,
                name = ring.alarm.label,
                setFor = target,
                fullAt = ring.fullAt.atZone(now.zone).takeIf { it > now },
                isEarly = ring.isEarly && now < target,
                progress = progress(ring.startedAt, ring.fullAt, now.toInstant()),
            )
        }

        fun progress(from: Instant, to: Instant, now: Instant): Float {
            val whole = Duration.between(from, to).toMillis()
            val done = Duration.between(from, now).toMillis()
            return if (whole <= 0) 1f else (done.toFloat() / whole).coerceIn(0f, 1f)
        }
    }
}
