package com.wakeiq.data.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.wakeiq.MainActivity
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.alarm.TriggerIntents.put
import com.wakeiq.domain.alarm.AlarmTrigger
import com.wakeiq.domain.alarm.TriggerKind
import com.wakeiq.domain.alarm.TriggerSetter
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/** Sets triggers with Android's alarm clock, the only kind that rings on time while the phone sleeps. */
@Singleton
@InstrumentedOnly
class AlarmScheduler @Inject constructor(@ApplicationContext private val context: Context) : TriggerSetter {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** False only on Android 12, where the user can take this away. */
    fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    override fun set(trigger: AlarmTrigger) {
        if (!canScheduleExactAlarms()) {
            Timber.w("Exact alarms are not allowed, alarm ${trigger.alarmId} is not set")
            return
        }
        // Tapping the time in the status bar opens the app.
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val fire = PendingIntent.getBroadcast(
            context,
            TriggerIntents.requestCode(trigger.alarmId, trigger.kind),
            TriggerIntents.receiverIntent(context).put(trigger),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(trigger.fireAt.toEpochMilli(), open), fire)
        Timber.i("Set ${trigger.kind} of alarm ${trigger.alarmId} for ${trigger.fireAt}")
    }

    override fun cancelAll(alarmId: Long) = TriggerKind.entries.forEach { kind ->
        PendingIntent.getBroadcast(
            context,
            TriggerIntents.requestCode(alarmId, kind),
            TriggerIntents.receiverIntent(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )?.let(alarmManager::cancel)
    }
}
