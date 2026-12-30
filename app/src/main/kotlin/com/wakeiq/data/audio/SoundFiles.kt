package com.wakeiq.data.audio

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** The parts of taking in a sound file that need no phone. */
object SoundFiles {
    const val NAMELESS = "sound"

    /** Longer than any song. It keeps a wrong pick, like a film, from filling the phone. */
    const val MAX_BYTES = 100L * 1024 * 1024
    private const val MAX_NAME = 100

    /** A name another app gave, made safe to use as a file name and still readable. */
    fun safeName(name: String): String = name.map { if (it.isISOControl() || it in "/\\") '_' else it }
        .joinToString("")
        .trim { it == '.' || it.isWhitespace() }
        .takeLast(MAX_NAME)
        .ifEmpty { NAMELESS }

    fun copy(from: InputStream, to: OutputStream, maxBytes: Long = MAX_BYTES) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = from.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw IOException("Too big for an alarm sound")
            to.write(buffer, 0, read)
        }
        if (total == 0L) throw IOException("The file is empty")
    }
}
