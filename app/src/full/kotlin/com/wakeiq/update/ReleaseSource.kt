package com.wakeiq.update

import com.wakeiq.core.InstrumentedOnly
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/** The only code in WakeIQ that uses the internet. It asks GitHub, and says nothing about the phone. */
@InstrumentedOnly
class ReleaseSource @Inject constructor() {

    fun latest(): Release? = connect(Releases.LATEST) { connection ->
        connection.inputStream.bufferedReader().use { Releases.read(it.readText()) }
    }

    /** Downloads through a partial file, so a broken download is never taken for a whole one. */
    fun download(release: Release, to: File) = connect(release.url) { connection ->
        val partial = File(to.path + ".part")
        connection.inputStream.use { from -> partial.outputStream().use { copy(from, it, release.size) } }
        if (!partial.renameTo(to)) throw IOException("The download could not be kept")
    }

    private fun copy(from: InputStream, to: OutputStream, expected: Long) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val count = from.read(buffer)
            if (count < 0) break
            total += count
            if (total > expected) throw IOException("More than the release says")
            to.write(buffer, 0, count)
        }
    }

    private fun <T> connect(address: String, use: (HttpURLConnection) -> T): T {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // Without this, Android would tell the phone's model and version.
            connection.setRequestProperty("User-Agent", "WakeIQ")
            if (connection.responseCode !=
                HttpURLConnection.HTTP_OK
            ) {
                throw IOException("HTTP ${connection.responseCode}")
            }
            return use(connection)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 30_000
    }
}
