package com.wakeiq.data.alarm

import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.audio.SoundLibrary
import com.wakeiq.data.storage.ProtectedStorage
import com.wakeiq.domain.alarm.AlarmBook
import dagger.Lazy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/** Sets all alarms again whenever Android may have lost or misplaced them. */
@Singleton
@InstrumentedOnly
class AlarmKeeper @Inject constructor(
    private val storage: ProtectedStorage,
    private val book: Lazy<AlarmBook>,
    private val sounds: Lazy<SoundLibrary>,
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, e -> Timber.e(e, "Could not set the alarms") },
    )

    fun setAll(): Job = scope.launch {
        if (storage.prepare()) book.get().armAll()
    }

    /** Copies sounds an older version only pointed at, and clears copies no alarm uses. */
    @Suppress("TooGenericExceptionCaught")
    fun tidySounds(): Job = scope.launch {
        try {
            if (storage.prepare()) sounds.get().tidy()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Could not tidy the sounds")
        }
    }
}
