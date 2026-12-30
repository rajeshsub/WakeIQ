package com.wakeiq.presentation.permissions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.data.phone.PhonePermissions
import com.wakeiq.domain.alarm.AlarmBook
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.repository.AlarmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PermissionsUiState(
    /** The alarm that was just turned on, when that is why this screen shows. */
    val alarm: Alarm? = null,
    /** What was missing when the screen opened, so a granted one stays in view with its tick. */
    val listed: List<PhonePermission>,
    val missing: List<PhonePermission>,
)

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    handle: SavedStateHandle,
    repository: AlarmRepository,
    private val permissions: PhonePermissions,
    private val book: AlarmBook,
) : ViewModel() {
    private val state = MutableStateFlow(permissions.missing().let { PermissionsUiState(listed = it, missing = it) })
    val uiState: StateFlow<PermissionsUiState> = state.asStateFlow()

    init {
        val id = handle.get<Long>(ALARM_ID) ?: NO_ALARM
        if (id != NO_ALARM) {
            viewModelScope.launch {
                val alarm = repository.getById(id)
                state.update { it.copy(alarm = alarm) }
            }
        }
    }

    /** Android tells nobody when a permission changes, so the screen looks again when it comes back. */
    fun look() {
        val before = state.value.missing
        val now = permissions.missing()
        state.update { it.copy(missing = now, listed = it.listed + now.filterNot(it.listed::contains)) }
        // Nothing could be set while exact alarms were off.
        if (PhonePermission.EXACT_ALARMS in before - now.toSet()) viewModelScope.launch { book.armAll() }
    }

    fun ask(permission: PhonePermission) = permissions.ask(permission)

    companion object {
        const val ALARM_ID = "alarm"
        const val NO_ALARM = -1L
    }
}
