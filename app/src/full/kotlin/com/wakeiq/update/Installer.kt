package com.wakeiq.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.update.ApkInspector.Companion.hex
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import javax.inject.Inject

/** Hands a checked file to Android's installer. The answer comes to [InstallReceiver]. */
@InstrumentedOnly
class Installer @Inject constructor(@ApplicationContext private val context: Context) {
    fun mayInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /**
     * Writes the file into an install session and hashes what it writes, so what is installed is byte
     * for byte what was checked. From Android 12 on, an app may update itself without a press.
     */
    fun install(release: Release, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(file.length())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        installer.mySessions.forEach { installer.abandonSession(it.sessionId) }
        val session = installer.openSession(installer.createSession(params))
        var isHandedOver = false
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            DigestInputStream(file.inputStream(), digest).use { from ->
                session.openWrite("wakeiq.apk", 0, file.length()).use { to ->
                    from.copyTo(to)
                    session.fsync(to)
                }
            }
            if (digest.hex() != release.sha256) throw IOException("The file changed after it was checked")
            session.commit(answerTo(release).intentSender)
            isHandedOver = true
        } finally {
            if (!isHandedOver) session.abandon()
            session.close()
        }
    }

    private fun answerTo(release: Release): PendingIntent {
        val intent = Intent(context, InstallReceiver::class.java)
            .putExtra(InstallReceiver.EXTRA_VERSION, release.version.toString())
        // Android adds its answer to the intent, so it must be mutable. It names its receiver, which
        // no other app can reach.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
    }
}
