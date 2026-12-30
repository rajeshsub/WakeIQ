package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.MotionSensitivity
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Watching for movement ahead of [target]. */
data class Watch(val alarm: Alarm, val target: Instant, val sensitivity: MotionSensitivity)

/** Ringing now. Sound and light rise from [startedAt] to [fullAt]. */
data class Ring(
    val alarm: Alarm,
    val target: Instant,
    val startedAt: Instant,
    val fullAt: Instant,
    val snoozeMinutes: Int,
    /** Started by movement, ahead of the gentle start. */
    val isEarly: Boolean = false,
)

/** What the ringing screen shows once the sound is off. */
sealed interface AfterRing {
    val alarm: Alarm
    val snoozeMinutes: Int

    data class Snoozed(override val alarm: Alarm, override val snoozeMinutes: Int, val until: Instant) : AfterRing

    data class Stopped(override val alarm: Alarm, override val snoozeMinutes: Int, val next: ZonedDateTime?) : AfterRing
}

data class SessionState(val watches: List<Watch> = emptyList(), val ring: Ring? = null, val after: AfterRing? = null) {
    val isIdle: Boolean get() = watches.isEmpty() && ring == null
}

/**
 * What is watching or ringing right now, shared by the ones who change it. Every change to the
 * alarms or to this state goes through [change], so an edit never meets a ring half way.
 */
@Singleton
class AlarmSession @Inject constructor() {
    private val lock = Mutex()
    val state = MutableStateFlow(SessionState())

    /**
     * One change at a time, and always to its end. A screen that closes or a watch that stops half way
     * must not leave an alarm that is saved as on but not set.
     */
    suspend fun <T> change(block: suspend () -> T): T = withContext(NonCancellable) { lock.withLock { block() } }
}
