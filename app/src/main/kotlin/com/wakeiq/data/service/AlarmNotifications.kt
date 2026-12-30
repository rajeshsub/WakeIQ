package com.wakeiq.data.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import com.wakeiq.MainActivity
import com.wakeiq.R
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.domain.alarm.AlarmTrigger
import com.wakeiq.domain.alarm.Ring
import com.wakeiq.domain.alarm.TriggerKind
import com.wakeiq.presentation.alarm.AlarmActivity
import com.wakeiq.presentation.common.ClockText
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** The notifications Android asks for while the app watches or rings. */
@InstrumentedOnly
class AlarmNotifications @Inject constructor(@ApplicationContext private val context: Context) {

    /** For the moment between a trigger and what it leads to. */
    fun starting(trigger: AlarmTrigger): Notification =
        if (trigger.kind == TriggerKind.WATCH) watching(trigger.target) else quiet(timeOf(trigger.target)).build()

    fun watching(target: Instant): Notification = quiet(context.getString(R.string.notif_watch_title))
        .setContentText(context.getString(R.string.notif_watch_text, timeOf(target)))
        .build()

    private fun quiet(title: String) = NotificationCompat.Builder(context, WATCH_CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentIntent(open(Intent(context, MainActivity::class.java)))
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)

    // The full-screen intent lights the screen and shows the ringing screen over the lock. The
    // buttons are on that screen, so the notification has none of its own.
    fun ringing(ring: Ring): Notification {
        val screen = open(AlarmActivity.intent(context))
        return NotificationCompat.Builder(context, RING_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ring.alarm.label.ifEmpty { timeOf(ring.target) })
            .setContentText(context.getString(R.string.notif_ring_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(screen)
            .setFullScreenIntent(screen, true)
            .build()
    }

    private fun open(intent: Intent): PendingIntent =
        PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun timeOf(instant: Instant): String {
        val clock = ClockText(DateFormat.is24HourFormat(context), context.resources.configuration.locales[0])
        return clock.full(instant.atZone(ZoneId.systemDefault()))
    }

    companion object {
        const val RING_CHANNEL = "alarm_channel_v4"
        const val WATCH_CHANNEL = "smart_wake"
        private const val OLD_CHANNEL = "alarm_channel_v3"

        fun createChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val ring = NotificationChannel(
                RING_CHANNEL,
                context.getString(R.string.notif_channel_ring),
                NotificationManager.IMPORTANCE_HIGH,
            )
            // The service plays the sound, so that it can rise slowly.
            ring.setSound(null, null)
            ring.enableVibration(true)
            // Watching happens while its owner sleeps: no sound, no vibration, no light.
            val watch = NotificationChannel(
                WATCH_CHANNEL,
                context.getString(R.string.notif_channel_watch),
                NotificationManager.IMPORTANCE_LOW,
            )
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannels(listOf(ring, watch))
            manager.deleteNotificationChannel(OLD_CHANNEL)
        }
    }
}
