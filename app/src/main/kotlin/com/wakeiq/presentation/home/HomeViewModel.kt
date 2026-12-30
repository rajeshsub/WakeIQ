package com.wakeiq.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wakeiq.data.audio.SoundLibrary
import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.data.phone.PhonePermissions
import com.wakeiq.data.preferences.AppPreferences
import com.wakeiq.domain.alarm.AlarmBook
import com.wakeiq.domain.alarm.AlarmRinger
import com.wakeiq.domain.alarm.ComingRing
import com.wakeiq.domain.alarm.TimeSource
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.SoundType
import com.wakeiq.presentation.common.WEEKDAYS
import com.wakeiq.presentation.common.WEEKEND
import com.wakeiq.presentation.common.everyMinute
import com.wakeiq.update.AppUpdates
import com.wakeiq.update.UpdateState
import com.wakeiq.update.goOn
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.ZonedDateTime
import javax.inject.Inject

/** The one thing on the list that only the user can put right. */
sealed interface Need {
    data class Allow(val permission: PhonePermission) : Need

    data class ChooseSound(val alarm: Alarm, val fileName: String) : Need

    data class Update(val state: UpdateState) : Need
}

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data object Unreadable : HomeUiState

    data class Ready(
        val now: ZonedDateTime,
        val alarms: List<Alarm>,
        /** The next ring, or null when nothing is set. */
        val coming: ComingRing?,
        val need: Need? = null,
    ) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val book: AlarmBook,
    private val ringer: AlarmRinger,
    private val prefs: AppPreferences,
    private val permissions: PhonePermissions,
    private val sounds: SoundLibrary,
    private val updates: AppUpdates,
    time: TimeSource,
) : ViewModel() {
    private val missing = MutableStateFlow(permissions.missing())

    private val _deleted = MutableStateFlow<Alarm?>(null)

    /** The alarm deleted last, for as long as it can be brought back. */
    val deleted: StateFlow<Alarm?> = _deleted.asStateFlow()

    private val alarms: Flow<List<Alarm>> = book.alarms.onStart { addFirstAlarms() }

    val uiState: StateFlow<HomeUiState> = combine(
        alarms,
        prefs.ringSettings,
        time.everyMinute(),
        ringer.state.map { session -> session.watches.map { it.alarm.id }.toSet() }.distinctUntilChanged(),
        combine(missing, updates.state, ::Pair),
    ) { alarms, settings, now, watched, (missing, update) ->
        HomeUiState.Ready(
            now = now,
            alarms = alarms,
            coming = ComingRing.first(alarms, settings, now, watched),
            need = need(alarms, missing) ?: update.takeIf { it.needsUser }?.let(Need::Update),
        ) as HomeUiState
    }.catch { e ->
        Timber.e(e, "The alarms cannot be read")
        emit(HomeUiState.Unreadable)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), HomeUiState.Loading)

    /** Android tells nobody when a permission changes, so the screen looks again when it comes back. */
    fun look() {
        missing.value = permissions.missing()
    }

    fun ask(permission: PhonePermission) = permissions.ask(permission)

    fun update() = updates.goOn()

    fun turn(alarm: Alarm, isOn: Boolean, onNeedsAllowing: (Long) -> Unit) {
        viewModelScope.launch {
            book.setEnabled(alarm.id, isOn)
            if (isOn) checkAllowed(alarm.id, onNeedsAllowing)
        }
    }

    /** After an alarm was saved: shows once what Android still has to allow. */
    fun afterSaving(alarmId: Long, onNeedsAllowing: (Long) -> Unit) {
        viewModelScope.launch { checkAllowed(alarmId, onNeedsAllowing) }
    }

    private suspend fun checkAllowed(alarmId: Long, onNeedsAllowing: (Long) -> Unit) {
        look()
        if (missing.value.isEmpty() || prefs.permissionsShown.first()) return
        prefs.markPermissionsShown()
        onNeedsAllowing(alarmId)
    }

    fun stopSnooze(alarm: Alarm) {
        viewModelScope.launch { ringer.stopSnooze(alarm.id) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { book.delete(id)?.let { _deleted.value = it } }
    }

    fun undoDelete() {
        val alarm = _deleted.value ?: return
        _deleted.value = null
        viewModelScope.launch { book.restore(alarm) }
    }

    fun forgetDeleted(alarm: Alarm) {
        if (_deleted.value == alarm) _deleted.value = null
    }

    private suspend fun need(alarms: List<Alarm>, missing: List<PhonePermission>): Need? {
        val on = alarms.filter { it.isOn }
        val permission = missing.firstOrNull { it != PhonePermission.BACKGROUND }
        if (on.isEmpty()) return null
        if (permission != null) return Need.Allow(permission)
        return on.firstOrNull { it.soundConfig.type == SoundType.CUSTOM && !sounds.isAvailable(it.soundConfig) }
            ?.let { Need.ChooseSound(it, sounds.nameOf(it.soundConfig.customUri.orEmpty())) }
    }

    // Two alarms to turn on, so the first thing to do is a press and not a form.
    private suspend fun addFirstAlarms() {
        if (prefs.firstAlarmsAdded.first()) return
        if (book.alarms.first().isEmpty()) {
            book.save(Alarm(hour = 6, minute = 0, daysOfWeek = WEEKDAYS, isEnabled = false, colorIndex = SAGE))
            book.save(Alarm(hour = 7, minute = 0, daysOfWeek = WEEKEND, isEnabled = false, colorIndex = ROSE))
        }
        prefs.markFirstAlarmsAdded()
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
        const val ROSE = 2
        const val SAGE = 3
    }
}
