package com.wakeiq.data.storage

import android.content.Context
import android.os.UserManager
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.db.AlarmDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The storage Android opens before the phone is first unlocked after a restart. Alarms, settings and
 * the user's own sounds live here, so an alarm rings even if nobody has typed the PIN yet. Versions
 * up to 0.1.5 kept them in the storage that opens with the first unlock; [prepare] moves them over.
 * See docs/adr/0010-alarms-before-the-first-unlock.md.
 */
@Singleton
@InstrumentedOnly
class ProtectedStorage @Inject constructor(@ApplicationContext private val app: Context) {
    val context: Context = app.createDeviceProtectedStorageContext()
    val settingsFile: File get() = File(context.filesDir, SETTINGS_PATH)
    val soundsFolder: File get() = File(context.filesDir, "sounds")

    /**
     * Makes the storage ready and says whether it is. It is not while the phone waits for its first
     * unlock and the data of an older version has yet to be moved: then nothing may open it.
     */
    @Synchronized
    fun prepare(): Boolean {
        val marker = File(context.filesDir, "storage_moved")
        if (marker.exists()) return true
        if (!app.getSystemService(UserManager::class.java).isUserUnlocked) return false
        // The newest changes can be in a second file beside the database. Android moves them one by
        // one, so if that was cut short, what is left moves now.
        val old = app.getDatabasePath(AlarmDatabase.DATABASE_NAME)
        if (old.parentFile?.list().orEmpty().any { it.startsWith(old.name) }) {
            check(context.moveDatabaseFrom(app, AlarmDatabase.DATABASE_NAME)) { "The alarms could not be moved" }
        }
        val oldSettings = File(app.filesDir, SETTINGS_PATH)
        if (oldSettings.exists()) {
            oldSettings.copyTo(settingsFile, overwrite = true)
            oldSettings.delete()
        }
        marker.parentFile?.mkdirs()
        marker.createNewFile()
        Timber.i("Alarms and settings are in protected storage")
        return true
    }

    private companion object {
        const val SETTINGS_PATH = "datastore/app_prefs.preferences_pb"
    }
}
