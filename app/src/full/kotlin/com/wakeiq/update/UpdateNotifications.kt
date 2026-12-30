package com.wakeiq.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.wakeiq.MainActivity
import com.wakeiq.R
import com.wakeiq.core.InstrumentedOnly
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Tells of an update only when it needs the user. */
@InstrumentedOnly
class UpdateNotifications @Inject constructor(@ApplicationContext private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun askForPress(version: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.updates)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.update_ready, version))
            .setContentText(context.getString(R.string.update_open_to_install))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        // Without the permission Android drops it, and the list in the app still tells.
        manager.notify(ID, notification)
    }

    fun clear() = manager.cancel(ID)

    private companion object {
        const val CHANNEL = "updates"
        const val ID = 2001
    }
}
