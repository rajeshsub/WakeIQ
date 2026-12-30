package com.wakeiq.update

import com.wakeiq.core.InstrumentedOnly
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@InstrumentedOnly
class NoUpdates @Inject constructor() : AppUpdates {
    override val canUpdate = false
    override val state: StateFlow<UpdateState> = MutableStateFlow(UpdateState())

    override fun start() = Unit

    override fun checkNow() = Unit

    override fun installNow() = Unit

    override fun askToInstall() = Unit
}

@Module
@InstallIn(SingletonComponent::class)
abstract class UpdatesModule {
    @Binds
    abstract fun bindUpdates(impl: NoUpdates): AppUpdates
}
