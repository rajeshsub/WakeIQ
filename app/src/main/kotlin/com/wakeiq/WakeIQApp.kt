package com.wakeiq

import android.app.Application
import com.wakeiq.data.alarm.AlarmKeeper
import com.wakeiq.data.service.AlarmNotifications
import com.wakeiq.update.AppUpdates
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class WakeIQApp : Application() {

    @Inject lateinit var keeper: AlarmKeeper

    @Inject lateinit var updates: AppUpdates

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        AlarmNotifications.createChannels(this)
        // Every start is a chance to repair what a force stop or a move to a new phone lost.
        keeper.setAll()
        keeper.tidySounds()
        updates.start()
    }
}
