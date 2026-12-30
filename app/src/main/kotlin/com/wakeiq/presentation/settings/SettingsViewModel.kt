package com.wakeiq.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wakeiq.data.phone.PhonePermissions
import com.wakeiq.data.preferences.AppPreferences
import com.wakeiq.domain.alarm.AlarmBook
import com.wakeiq.domain.model.MotionSensitivity
import com.wakeiq.domain.model.RingSettings
import com.wakeiq.update.AppUpdates
import com.wakeiq.update.UpdateState
import com.wakeiq.update.goOn
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val ring: RingSettings = RingSettings(),
    val isScreenWarm: Boolean = true,
    val needsPermissions: Boolean = false,
    /** Null in a build that does not update itself. */
    val update: UpdateState? = null,
    val updatesByThemselves: Boolean = true,
) {
    val gentleStart get() = Step.of(ring.gentleStartMinutes, AppPreferences.GENTLE_START_RANGE.toList())
    val snooze get() = Step.of(ring.snoozeMinutes, AppPreferences.SNOOZE_RANGE.toList())

    /** Movement can only bring a ring forward from before its gentle start, so shorter times are left out. */
    val smartWake
        get() = Step.of(
            value = ring.smartWindowMinutes,
            choices = AppPreferences.SMART_WINDOW_RANGE.filter {
                it == 0 ||
                    (it % SMART_STEP == 0 && it > ring.gentleStartMinutes)
            },
        )

    private companion object {
        const val SMART_STEP = 5
    }
}

/** A number with a smaller and a larger choice beside it, null where there is none. */
data class Step(val value: Int, val less: Int?, val more: Int?) {
    companion object {
        fun of(value: Int, choices: List<Int>) =
            Step(value, less = choices.lastOrNull { it < value }, more = choices.firstOrNull { it > value })
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: AppPreferences,
    private val book: AlarmBook,
    private val permissions: PhonePermissions,
    private val updates: AppUpdates,
) : ViewModel() {
    private val needsPermissions = MutableStateFlow(permissions.missing().isNotEmpty())

    val uiState: StateFlow<SettingsUiState> = combine(
        prefs.ringSettings,
        prefs.warmScreen,
        needsPermissions,
        updates.state,
        prefs.updatesByThemselves,
    ) { ring, warm, needs, update, byThemselves ->
        SettingsUiState(ring, warm, needs, update.takeIf { updates.canUpdate }, byThemselves)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_AFTER_MS),
        SettingsUiState(
            needsPermissions = needsPermissions.value,
            update = updates.state.value.takeIf { updates.canUpdate },
        ),
    )

    fun look() {
        needsPermissions.value = permissions.missing().isNotEmpty()
    }

    fun setGentleStart(minutes: Int) = changeRing { prefs.setGentleStart(minutes) }

    fun setSmartWindow(minutes: Int) = changeRing { prefs.setSmartWindow(minutes) }

    fun setSensitivity(sensitivity: MotionSensitivity) = changeRing { prefs.setSensitivity(sensitivity) }

    fun setSnooze(minutes: Int) = changeRing { prefs.setSnooze(minutes) }

    fun setWarmScreen(isOn: Boolean) {
        viewModelScope.launch { prefs.setWarmScreen(isOn) }
    }

    fun setUpdatesByThemselves(isOn: Boolean) {
        viewModelScope.launch { prefs.setUpdatesByThemselves(isOn) }
    }

    fun update() = updates.goOn()

    // Every alarm is set again, so a change counts at once and not from the next time it is saved.
    private fun changeRing(change: suspend () -> Unit) {
        viewModelScope.launch {
            change()
            book.armAll()
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
