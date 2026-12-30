package com.wakeiq.update

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.wakeiq.core.InstrumentedOnly
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@InstrumentedOnly
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Entry {
        fun updates(): GitHubUpdates
    }

    override suspend fun doWork(): Result {
        EntryPointAccessors.fromApplication(applicationContext, Entry::class.java).updates().run()
        return Result.success()
    }
}
