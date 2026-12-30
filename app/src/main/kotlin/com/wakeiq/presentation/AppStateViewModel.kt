package com.wakeiq.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.preferences.AppPreferences
import com.wakeiq.domain.alarm.TimeSource
import com.wakeiq.presentation.common.everyMinute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
@InstrumentedOnly
class AppStateViewModel @Inject constructor(prefs: AppPreferences, time: TimeSource) : ViewModel() {

    val isScreenWarm: StateFlow<Boolean> = combine(prefs.warmScreen, time.everyMinute()) { isOn, now ->
        WarmScreen.isActive(isOn, now.hour)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), false)

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
