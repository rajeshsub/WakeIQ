package com.wakeiq.data.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.alarm.TriggerIntents.put
import com.wakeiq.data.alarm.TriggerIntents.trigger
import com.wakeiq.data.audio.AudioPlayer
import com.wakeiq.data.sensor.MotionDetector
import com.wakeiq.domain.alarm.AlarmRinger
import com.wakeiq.domain.alarm.AlarmTrigger
import com.wakeiq.domain.alarm.Ring
import com.wakeiq.domain.alarm.SessionState
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.SoundType
import com.wakeiq.presentation.alarm.AlarmActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/**
 * The hands of [AlarmRinger]: hands it each trigger, then plays, watches or stops as its state says.
 * It decides nothing itself. It ends when there is nothing left to watch or ring.
 */
@AndroidEntryPoint
@InstrumentedOnly
class AlarmForegroundService : Service() {
    @Inject lateinit var ringer: AlarmRinger

    @Inject lateinit var motionDetector: MotionDetector

    @Inject lateinit var player: AudioPlayer

    @Inject lateinit var notifications: AlarmNotifications

    // The player belongs to the main thread, and so does everything here.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wakeLock: PowerManager.WakeLock? = null
    private var watchJob: Job? = null
    private var riseJob: Job? = null
    private var followJob: Job? = null
    private var playing: Ring? = null
    private var triggersInHand = 0
    private var lastStart = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStart = startId
        val trigger = intent?.trigger()
        if (trigger == null) {
            finishIfIdle(ringer.state.value)
            return START_NOT_STICKY
        }
        stayAwake()
        // Android wants a notification at once, before it is known whether the alarm still stands.
        // While one alarm rings, its own notification stays: the new trigger may only join it.
        val ring = playing
        if (ring == null) {
            showNotification(QUIET_ID, notifications.starting(trigger))
        } else {
            showNotification(RING_ID, notifications.ringing(ring))
        }
        triggersInHand++
        if (followJob == null) followJob = scope.launch { ringer.state.collect(::follow) }
        scope.launch {
            try {
                ringer.onTrigger(trigger, isRepeat = flags and START_FLAG_REDELIVERY != 0)
            } finally {
                triggersInHand--
                follow(ringer.state.value)
            }
        }
        // If Android ends the app while it rings, it starts it again with the same trigger.
        return START_REDELIVER_INTENT
    }

    private fun follow(state: SessionState) {
        val ring = state.ring
        val watch = state.watches.minByOrNull { it.target }
        when {
            ring != null -> follow(ring)
            watch != null -> {
                silence()
                if (watchJob?.isActive != true) {
                    watchJob =
                        scope.launch { motionDetector.movements(watch.sensitivity).collect { ringer.onMotion() } }
                }
                showNotification(QUIET_ID, notifications.watching(watch.target))
            }
            else -> finishIfIdle(state)
        }
    }

    private fun follow(ring: Ring) {
        val current = playing
        playing = ring
        if (current == null || current.startedAt != ring.startedAt || current.alarm.id != ring.alarm.id) {
            watchJob?.cancel()
            showNotification(RING_ID, notifications.ringing(ring))
            showRingingScreen()
            player.prepare(ring.alarm.soundConfig)
            player.play()
            rise(ring)
        } else if (current.fullAt != ring.fullAt) {
            rise(ring)
        }
    }

    // Gentle to full, then a new sound every two minutes, for ears that have got used to the first.
    private fun rise(ring: Ring) {
        riseJob?.cancel()
        riseJob = scope.launch {
            val remaining = Duration.between(Instant.now(), ring.fullAt).toMillis()
            if (remaining > 0) {
                player.escalateVolume(ring.alarm.soundConfig.peakVolume, remaining)
            } else {
                player.setVolume(ring.alarm.soundConfig.peakVolume)
            }
            val others = OTHER_SOUNDS.filter { it != ring.alarm.soundConfig.bundledSound }
            while (true) {
                others.forEach { sound ->
                    delay(SOUND_CHANGE_MS)
                    player.switchSound(ring.alarm.soundConfig.copy(type = SoundType.BUNDLED, bundledSound = sound))
                }
            }
        }
    }

    // The trigger's exemption lets the app open a screen now. The notification's full-screen intent
    // does the same on phones that forbid it.
    private fun showRingingScreen() {
        runCatching { startActivity(AlarmActivity.intent(this)) }
            .onFailure { Timber.w(it, "The ringing screen could not open by itself") }
    }

    private fun silence() {
        riseJob?.cancel()
        player.release()
        playing = null
    }

    private fun finishIfIdle(state: SessionState) {
        if (!state.isIdle || triggersInHand > 0) return
        silence()
        watchJob?.cancel()
        // Android says no when another trigger is already on its way here. It decides the rest then.
        if (stopSelfResult(lastStart)) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        scope.cancel()
        player.release()
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    // mediaPlayback is the type for playing sound, and a trigger from setAlarmClock may start it from
    // the background. Do not add systemExempted: it needs a permission WakeIQ cannot get, and asking
    // for it crashes the service the moment the alarm rings. Android can refuse the foreground when it
    // starts the service again by itself; the alarm must still ring then.
    private fun showNotification(id: Int, notification: Notification) {
        val type = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            else -> 0
        }
        runCatching { ServiceCompat.startForeground(this, id, notification, type) }
            .onFailure { Timber.e(it, "Not allowed into the foreground") }
    }

    private fun stayAwake() {
        val lock = wakeLock ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WakeIQ:alarm")
            .apply { setReferenceCounted(false) }
            .also { wakeLock = it }
        lock.acquire(LONGEST_NIGHT_WATCH_MS)
    }

    companion object {
        // Two numbers, because a full-screen intent only works on a notification that is new.
        private const val QUIET_ID = 1001
        private const val RING_ID = 1002
        private const val SOUND_CHANGE_MS = 120_000L

        // Smart wake watches for up to 30 minutes, and the ringing screen keeps the phone awake.
        private const val LONGEST_NIGHT_WATCH_MS = 2 * 60 * 60_000L

        private val OTHER_SOUNDS = listOf(
            BundledSound.MORNING_ROOSTERS,
            BundledSound.THUNDERSTORM,
            BundledSound.INDIAN_HARP,
            BundledSound.OCEAN_COAST,
        )

        fun start(context: Context, trigger: AlarmTrigger) = ContextCompat.startForegroundService(
            context,
            Intent(context, AlarmForegroundService::class.java).put(trigger),
        )
    }
}
