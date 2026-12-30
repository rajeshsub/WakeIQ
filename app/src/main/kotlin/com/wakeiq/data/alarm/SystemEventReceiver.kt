package com.wakeiq.data.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wakeiq.core.InstrumentedOnly
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import timber.log.Timber

/**
 * Hears of everything that makes Android drop alarms or moves the clock under them: a restart (once
 * before the first unlock and once after), an update of the app, a new time or time zone, and exact
 * alarms being allowed again. It starts no service: on Android 15 that is not allowed at a restart.
 */
@InstrumentedOnly
class SystemEventReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Entry {
        fun alarmKeeper(): AlarmKeeper
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in EVENTS) return
        Timber.i("Setting all alarms after ${intent.action}")
        val pending = goAsync()
        EntryPointAccessors.fromApplication(context.applicationContext, Entry::class.java)
            .alarmKeeper().setAll().invokeOnCompletion { pending.finish() }
    }

    private companion object {
        val EVENTS = setOf(
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
