package com.wakeiq.data.audio

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.storage.ProtectedStorage
import com.wakeiq.domain.alarm.AlarmSession
import com.wakeiq.domain.model.SoundConfig
import com.wakeiq.domain.model.SoundType
import com.wakeiq.domain.repository.AlarmRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The user's own sounds. WakeIQ keeps a copy of a chosen file, because the original can be moved,
 * deleted or still be in the cloud at the moment it has to wake someone.
 */
@Singleton
@InstrumentedOnly
class SoundLibrary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: ProtectedStorage,
    private val repository: AlarmRepository,
    private val session: AlarmSession,
) {
    /** Copies the file in and returns the copy's address, or null when it cannot be read or played. */
    suspend fun add(source: Uri): String? = withContext(Dispatchers.IO) {
        val folder = File(storage.soundsFolder, UUID.randomUUID().toString())
        val copy = File(folder, SoundFiles.safeName(displayName(source)))
        try {
            folder.mkdirs()
            val input = context.contentResolver.openInputStream(source) ?: throw IOException("Nothing to read")
            input.use { from -> copy.outputStream().use { SoundFiles.copy(from, it) } }
            if (!hasSound(copy)) throw IOException("No sound in it")
            Uri.fromFile(copy).toString()
        } catch (e: IOException) {
            Timber.w(e, "Could not take in a sound")
            folder.deleteRecursively()
            null
        } catch (e: SecurityException) {
            Timber.w(e, "Not allowed to read a sound")
            folder.deleteRecursively()
            null
        }
    }

    suspend fun isAvailable(sound: SoundConfig): Boolean = withContext(Dispatchers.IO) {
        val address = sound.customUri
        sound.type == SoundType.BUNDLED || (address != null && canOpen(Uri.parse(address)))
    }

    suspend fun nameOf(address: String): String = withContext(Dispatchers.IO) { displayName(Uri.parse(address)) }

    /** Takes in what an older version only pointed at, then deletes copies that no alarm uses. */
    suspend fun tidy() {
        repository.getAll().filter { it.soundConfig.isPointer() }.forEach { alarm ->
            val copy = add(Uri.parse(alarm.soundConfig.customUri)) ?: return@forEach
            session.change {
                val latest = repository.getById(alarm.id)
                if (latest != null && latest.soundConfig == alarm.soundConfig) {
                    repository.save(latest.copy(soundConfig = latest.soundConfig.copy(customUri = copy)))
                }
            }
        }
        val used = repository.getAll().mapNotNull { it.soundConfig.customUri }
        // A copy made a moment ago may belong to an alarm that is still being edited.
        val old = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        withContext(Dispatchers.IO) {
            storage.soundsFolder.listFiles().orEmpty()
                .filter { folder -> folder.lastModified() < old && used.none { folder.name in it } }
                .forEach { it.deleteRecursively() }
        }
    }

    private fun SoundConfig.isPointer(): Boolean =
        customUri != null && Uri.parse(customUri).scheme == ContentResolver.SCHEME_CONTENT

    private fun canOpen(uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    } catch (e: IOException) {
        Timber.w(e, "A sound is gone")
        false
    } catch (e: SecurityException) {
        Timber.w(e, "A sound may not be read any more")
        false
    }

    private fun displayName(uri: Uri): String {
        val name = if (uri.scheme == ContentResolver.SCHEME_CONTENT) queryName(uri) else null
        return name ?: uri.lastPathSegment?.substringAfterLast('/') ?: SoundFiles.NAMELESS
    }

    // Any app can stand behind a content address, so whatever it throws only costs the name.
    private fun queryName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()

    private fun hasSound(file: File): Boolean = runCatching {
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(file.path)
            reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
        } finally {
            reader.release()
        }
    }.getOrDefault(false)
}
