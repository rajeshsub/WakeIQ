package com.wakeiq.data.phone

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.alarm.AlarmScheduler
import com.wakeiq.data.service.AlarmNotifications
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject

/** What Android has to allow, the most important first. */
enum class PhonePermission {
    /** Without it no alarm rings at all. Only Android 12 lets the user take it away. */
    EXACT_ALARMS,

    /** Without it the ringing screen may not appear. */
    NOTIFICATIONS,

    /** Without it the ringing screen does not appear over the lock. Android 14 and newer. */
    FULL_SCREEN,

    /** Without it some phones close the app overnight. */
    BACKGROUND,
}

interface PhonePermissions {
    fun missing(): List<PhonePermission>

    /** Opens the place where Android asks for it. */
    fun ask(permission: PhonePermission)
}

@InstrumentedOnly
class AndroidPermissions @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scheduler: AlarmScheduler,
) : PhonePermissions {
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val appAddress = Uri.parse("package:${context.packageName}")

    override fun missing(): List<PhonePermission> = PhonePermission.entries.filterNot(::isAllowed)

    private fun isAllowed(permission: PhonePermission): Boolean = when (permission) {
        PhonePermission.EXACT_ALARMS -> scheduler.canScheduleExactAlarms()
        PhonePermission.NOTIFICATIONS -> canNotify()
        PhonePermission.FULL_SCREEN ->
            Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || notifications.canUseFullScreenIntent()
        PhonePermission.BACKGROUND -> power.isIgnoringBatteryOptimizations(context.packageName)
    }

    private fun canNotify(): Boolean {
        val isChannelOn = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            notifications.getNotificationChannel(AlarmNotifications.RING_CHANNEL)?.importance !=
            NotificationManager.IMPORTANCE_NONE
        return isChannelOn && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    // An alarm clock is the use this exemption is meant for.
    @SuppressLint("BatteryLife")
    override fun ask(permission: PhonePermission) {
        val intent = when (permission) {
            PhonePermission.EXACT_ALARMS ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appAddress)
                } else {
                    appSettings()
                }
            PhonePermission.NOTIFICATIONS -> notificationSettings()
            PhonePermission.FULL_SCREEN ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, appAddress)
                } else {
                    appSettings()
                }
            PhonePermission.BACKGROUND -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, appAddress)
        }
        open(intent)
    }

    private fun notificationSettings(): Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        appSettings()
    }

    private fun appSettings() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appAddress)

    private fun open(intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Timber.w(e, "This phone has no such page, opening the app's own settings")
            context.startActivity(appSettings().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    companion object {
        /** True when Android can show its own question for notifications, which works until two refusals. */
        fun hasNotificationQuestion(context: Context): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
    }
}
