package com.wakeiq.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import com.wakeiq.data.db.AlarmDao
import com.wakeiq.data.db.AlarmDatabase
import com.wakeiq.data.db.Migration2To3
import com.wakeiq.data.db.Migration3To4
import com.wakeiq.data.storage.ProtectedStorage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(storage: ProtectedStorage): AlarmDatabase {
        storage.prepare()
        return Room.databaseBuilder(storage.context, AlarmDatabase::class.java, AlarmDatabase.DATABASE_NAME)
            .addMigrations(Migration2To3, Migration3To4)
            .build()
    }

    @Provides
    fun provideAlarmDao(database: AlarmDatabase): AlarmDao = database.alarmDao()

    @Provides
    @Singleton
    fun provideSettingsStore(storage: ProtectedStorage): DataStore<Preferences> {
        storage.prepare()
        return PreferenceDataStoreFactory.create { storage.settingsFile }
    }
}
