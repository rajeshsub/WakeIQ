package com.wakeiq.presentation.alarm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wakeiq.domain.alarm.AlarmRinger
import com.wakeiq.domain.alarm.TimeSource
import com.wakeiq.presentation.common.everySecond
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlarmViewModel @Inject constructor(private val ringer: AlarmRinger, private val time: TimeSource) : ViewModel() {

    val state: StateFlow<RingScreenState?> = combine(ringer.state, time.everySecond()) { session, now ->
        RingScreenState.of(session, now)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RingScreenState.of(ringer.state.value, time.now()))

    fun snooze() = act { ringer.snooze() }

    fun stop() = act { ringer.stop() }

    fun ringAgainLater() = act { ringer.ringAgainLater() }

    fun stopSnooze(alarmId: Long) = act { ringer.stopSnooze(alarmId) }

    fun close() = ringer.clearAfter()

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
