package com.wakeiq.data.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.alarm.TriggerIntents.trigger
import com.wakeiq.data.service.AlarmForegroundService
import timber.log.Timber

/** A trigger's time has come: hands it to the service, which may start from here and nowhere else. */
@InstrumentedOnly
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val trigger = intent.trigger()
        if (trigger == null) {
            Timber.w("Ignored a trigger without a set time")
        } else {
            AlarmForegroundService.start(context, trigger)
        }
    }
}
