package com.wakeiq.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.wakeiq.domain.alarm.RingSettingsSource
import com.wakeiq.domain.model.MotionSensitivity
import com.wakeiq.domain.model.RingSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppPreferences @Inject constructor(private val store: DataStore<Preferences>) : RingSettingsSource {

    // Settings that cannot be read must not stop an alarm, so the standard ones take their place.
    private val data: Flow<Preferences> = store.data.catch { e ->
        if (e !is IOException) throw e
        Timber.e(e, "Could not read the settings")
        emit(emptyPreferences())
    }

    override val ringSettings: Flow<RingSettings> = data.map {
        val standard = RingSettings()
        RingSettings(
            gentleStartMinutes = (it[KEY_GENTLE_START] ?: standard.gentleStartMinutes).coerceIn(GENTLE_START_RANGE),
            smartWindowMinutes = (it[KEY_SMART_WINDOW] ?: standard.smartWindowMinutes).coerceIn(SMART_WINDOW_RANGE),
            sensitivity = it[KEY_SENSITIVITY]?.let(MotionSensitivity.entries::getOrNull) ?: standard.sensitivity,
            snoozeMinutes = (it[KEY_SNOOZE] ?: standard.snoozeMinutes).coerceIn(SNOOZE_RANGE),
        )
    }

    val warmScreen: Flow<Boolean> = data.map { it[KEY_WARM_SCREEN] ?: true }

    val firstAlarmsAdded: Flow<Boolean> = data.map { it[KEY_FIRST_ALARMS_ADDED] ?: false }

    val updatesByThemselves: Flow<Boolean> = data.map { it[KEY_UPDATES] ?: true }

    /** True once the user has seen what Android has to allow. After that only the list reminds. */
    val permissionsShown: Flow<Boolean> = data.map { it[KEY_PERMISSIONS_SHOWN] ?: false }

    suspend fun setGentleStart(minutes: Int) = set(KEY_GENTLE_START, minutes)

    suspend fun setSmartWindow(minutes: Int) = set(KEY_SMART_WINDOW, minutes)

    suspend fun setSensitivity(sensitivity: MotionSensitivity) = set(KEY_SENSITIVITY, sensitivity.ordinal)

    suspend fun setSnooze(minutes: Int) = set(KEY_SNOOZE, minutes)

    suspend fun setWarmScreen(enabled: Boolean) = set(KEY_WARM_SCREEN, enabled)

    suspend fun markFirstAlarmsAdded() = set(KEY_FIRST_ALARMS_ADDED, true)

    suspend fun markPermissionsShown() = set(KEY_PERMISSIONS_SHOWN, true)

    suspend fun setUpdatesByThemselves(enabled: Boolean) = set(KEY_UPDATES, enabled)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }

    companion object {
        val GENTLE_START_RANGE = 1..15
        val SMART_WINDOW_RANGE = 0..30
        val SNOOZE_RANGE = 1..30

        // The names are from 0.1, so settings made there still count.
        private val KEY_SMART_WINDOW = intPreferencesKey("smart_window_minutes")
        private val KEY_GENTLE_START = intPreferencesKey("ramp_duration_minutes")
        private val KEY_SENSITIVITY = intPreferencesKey("motion_sensitivity")
        private val KEY_SNOOZE = intPreferencesKey("snooze_duration_minutes")
        private val KEY_WARM_SCREEN = booleanPreferencesKey("blue_light_reduction_enabled")
        private val KEY_FIRST_ALARMS_ADDED = booleanPreferencesKey("default_alarm_seeded")
        private val KEY_PERMISSIONS_SHOWN = booleanPreferencesKey("permissions_shown")
        private val KEY_UPDATES = booleanPreferencesKey("updates_by_themselves")
    }
}
