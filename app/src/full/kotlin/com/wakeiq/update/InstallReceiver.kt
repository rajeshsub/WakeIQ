package com.wakeiq.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import com.wakeiq.core.InstrumentedOnly
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject

/** Android's answer to an install. When it went well, the new version is already running instead. */
@AndroidEntryPoint
@InstrumentedOnly
class InstallReceiver : BroadcastReceiver() {
    @Inject lateinit var updates: GitHubUpdates

    @Inject lateinit var notifications: UpdateNotifications

    override fun onReceive(context: Context, intent: Intent) {
        val version = intent.getStringExtra(EXTRA_VERSION) ?: return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val question = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
        when {
            status == PackageInstaller.STATUS_SUCCESS -> notifications.clear()
            status == PackageInstaller.STATUS_PENDING_USER_ACTION && question != null -> {
                updates.show(UpdateState.Phase.NEEDS_PRESS, version)
                if (updates.isOnScreen) {
                    context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else {
                    notifications.askForPress(version)
                }
            }
            // The user closed Android's question. The version waits for them.
            status == PackageInstaller.STATUS_FAILURE_ABORTED -> updates.show(UpdateState.Phase.NEEDS_PRESS, version)
            else -> {
                Timber.w("Android did not install the update: $status")
                updates.show(UpdateState.Phase.FAILED, version)
            }
        }
    }

    companion object {
        const val EXTRA_VERSION = "version"
    }
}
