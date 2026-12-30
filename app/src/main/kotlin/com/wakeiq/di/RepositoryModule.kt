package com.wakeiq.di

import com.wakeiq.data.alarm.AlarmScheduler
import com.wakeiq.data.phone.AndroidPermissions
import com.wakeiq.data.phone.PhonePermissions
import com.wakeiq.data.preferences.AppPreferences
import com.wakeiq.data.repository.AlarmRepositoryImpl
import com.wakeiq.domain.alarm.RingSettingsSource
import com.wakeiq.domain.alarm.TimeSource
import com.wakeiq.domain.alarm.TriggerSetter
import com.wakeiq.domain.repository.AlarmRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.ZonedDateTime
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAlarmRepository(impl: AlarmRepositoryImpl): AlarmRepository

    @Binds
    abstract fun bindTriggerSetter(impl: AlarmScheduler): TriggerSetter

    @Binds
    abstract fun bindRingSettings(impl: AppPreferences): RingSettingsSource

    @Binds
    abstract fun bindPhonePermissions(impl: AndroidPermissions): PhonePermissions

    companion object {
        @Provides
        fun provideTimeSource(): TimeSource = TimeSource { ZonedDateTime.now() }
    }
}
