package com.wakeiq.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.wakeiq.core.InstrumentedOnly
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import javax.inject.Inject

/** Collects the facts that [UpdateRules] decides on. */
@InstrumentedOnly
class ApkInspector @Inject constructor(@ApplicationContext private val context: Context) {
    private val manager = context.packageManager

    fun installed(): ApkFacts = facts(manager.getPackageInfo(context.packageName, signingFlag()), sha256 = "", size = 0)

    /** Null when Android cannot read the file as an app. */
    fun of(file: File): ApkFacts? {
        // Android 9 and 10 fill in a file's signer only when they are asked in the old way too.
        @Suppress("DEPRECATION")
        val flags = signingFlag() or PackageManager.GET_SIGNATURES
        val info = manager.getPackageArchiveInfo(file.path, flags) ?: return null
        return facts(info, file.inputStream().use(::sha256), file.length())
    }

    private fun facts(info: PackageInfo, sha256: String, size: Long) = ApkFacts(
        packageName = info.packageName,
        versionName = info.versionName,
        versionCode = versionCode(info),
        signers = signers(info),
        sha256 = sha256,
        size = size,
    )

    @Suppress("DEPRECATION")
    private fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun signingFlag(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        PackageManager.GET_SIGNATURES
    }

    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo): Set<String> {
        val certificates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners ?: info.signatures
        } else {
            info.signatures
        }
        return certificates.orEmpty().map { sha256(it.toByteArray().inputStream()) }.toSet()
    }

    companion object {
        fun sha256(input: InputStream): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            DigestInputStream(input, digest).use { while (it.read(buffer) >= 0) Unit }
            return digest.hex()
        }

        fun MessageDigest.hex(): String = digest().joinToString("") { "%02x".format(it) }
    }
}
