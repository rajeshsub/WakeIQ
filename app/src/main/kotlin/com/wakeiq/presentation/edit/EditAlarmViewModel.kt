package com.wakeiq.presentation.edit

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wakeiq.data.audio.AudioPlayer
import com.wakeiq.data.audio.SoundLibrary
import com.wakeiq.data.preferences.AppPreferences
import com.wakeiq.domain.alarm.AlarmBook
import com.wakeiq.domain.alarm.ComingRing
import com.wakeiq.domain.alarm.RingTimes
import com.wakeiq.domain.alarm.TimeSource
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.RingSettings
import com.wakeiq.domain.repository.AlarmRepository
import com.wakeiq.presentation.common.everyMinute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.ZonedDateTime
import javax.inject.Inject

/** What lies over the alarm being edited. */
enum class EditStep { FORM, TIME, SOUND, LEAVE }

@Serializable
data class Editing(
    val draft: AlarmDraft,
    /** What is saved now. A new alarm is compared with an untouched one. */
    val saved: AlarmDraft,
    val step: EditStep = EditStep.FORM,
    val ownSoundName: String? = null,
    val isOwnSoundGone: Boolean = false,
    /** Whether the saved alarm, if it is on, was taken for a nap when it was set. */
    val isSavedNap: Boolean? = null,
    /** False until a new alarm got its first time. */
    val hasTime: Boolean = true,
) {
    val isChanged: Boolean get() = draft != saved
}

data class SoundState(
    val sample: BundledSound? = null,
    val isOwnSample: Boolean = false,
    val isAdding: Boolean = false,
    val couldNotAdd: Boolean = false,
)

data class EditUiState(
    val editing: Editing,
    val sounds: SoundState,
    val now: ZonedDateTime,
    val settings: RingSettings,
) {
    val draft: AlarmDraft get() = editing.draft

    /** The rules for a nap, as they would be decided if it were saved now. The same time stays what it was. */
    val isNap: Boolean
        get() {
            val saved = editing.saved
            val isSameTime = draft.hour == saved.hour && draft.minute == saved.minute && draft.days == saved.days
            return editing.isSavedNap?.takeIf { isSameTime }
                ?: (draft.days.isEmpty() && RingTimes.isNap(draft.hour, draft.minute, now))
        }

    val coming: ComingRing?
        get() = ComingRing.of(
            draft.toAlarm().copy(isNap = isNap, onceOn = RingTimes.onceDate(draft.hour, draft.minute, now)),
            settings,
            now,
        )
}

@HiltViewModel
@Suppress("TooManyFunctions") // One for each thing the form can change.
class EditAlarmViewModel @Inject constructor(
    private val state: SavedStateHandle,
    private val repository: AlarmRepository,
    private val book: AlarmBook,
    private val sounds: SoundLibrary,
    private val player: AudioPlayer,
    prefs: AppPreferences,
    time: TimeSource,
) : ViewModel() {
    // Kept as text, so an unfinished alarm is still there after Android has closed the app.
    private val editing: StateFlow<Editing?> = state.getStateFlow<String?>(KEY, null)
        .map { text -> text?.let { Json.decodeFromString<Editing>(it) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, current())
    private val soundState = MutableStateFlow(SoundState())
    private var sampleJob: Job? = null
    private var addJob: Job? = null
    private var saveJob: Job? = null

    // On a tablet another alarm can be pressed while one is open.
    private var afterLeaving: (() -> Unit)? = null

    /** Null while no alarm is open. */
    val uiState: StateFlow<EditUiState?> =
        combine(editing, soundState, time.everyMinute(), prefs.ringSettings) { editing, sounds, now, settings ->
            editing?.let { EditUiState(it, sounds, now, settings) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    fun openNew(): Unit = instead {
        val blank = AlarmDraft()
        set(Editing(draft = blank, saved = blank, step = EditStep.TIME, hasTime = false))
    }

    fun open(id: Long, step: EditStep = EditStep.FORM) {
        if (id == current()?.draft?.id) show(step) else instead { load(id, step) }
    }

    // Asks first when the open alarm would lose its changes.
    private fun instead(next: () -> Unit) {
        if (current()?.isChanged == true) {
            show(EditStep.LEAVE)
            afterLeaving = next
        } else {
            close()
            next()
        }
    }

    private fun load(id: Long, step: EditStep) {
        viewModelScope.launch {
            val alarm = repository.getById(id) ?: return@launch
            val draft = AlarmDraft.of(alarm)
            set(
                Editing(
                    draft = draft,
                    saved = draft,
                    step = step,
                    ownSoundName = draft.ownSound?.let { sounds.nameOf(it) },
                    isOwnSoundGone = !sounds.isAvailable(alarm.soundConfig),
                    isSavedNap = alarm.isNap.takeIf { alarm.isOn },
                ),
            )
        }
    }

    fun close() {
        stopSample()
        addJob?.cancel()
        soundState.value = SoundState()
        state[KEY] = null as String?
        val next = afterLeaving
        afterLeaving = null
        next?.invoke()
    }

    /** Back or Close: asks first when something would be lost. */
    fun leave() {
        if (current()?.isChanged == true) show(EditStep.LEAVE) else close()
    }

    fun show(step: EditStep) {
        stopSample()
        // A file still being copied belongs to the screen that is left.
        addJob?.cancel()
        afterLeaving = null
        soundState.value = SoundState()
        change { it.copy(step = step) }
    }

    fun setTime(hour: Int, minute: Int) = change {
        val draft = it.draft.copy(hour = hour, minute = minute)
        // The first time of a new alarm is its starting point and not yet a change to lose.
        it.copy(draft = draft, saved = if (it.hasTime) it.saved else draft, step = EditStep.FORM, hasTime = true)
    }

    fun toggleDay(day: DayOfWeek) = changeDraft { it.copy(days = if (day in it.days) it.days - day else it.days + day) }

    fun toggleEveryDay() = changeDraft {
        val all = DayOfWeek.entries.toSet()
        it.copy(days = if (it.days == all) emptySet() else all)
    }

    fun setName(name: String) = changeDraft { it.copy(name = name) }

    fun setColor(index: Int) = changeDraft { it.copy(colorIndex = index) }

    fun setSmartWake(isOn: Boolean) = changeDraft { it.copy(useSmartWake = isOn) }

    fun pick(sound: BundledSound) {
        addJob?.cancel()
        change {
            it.copy(draft = it.draft.copy(sound = sound, ownSound = null), ownSoundName = null, isOwnSoundGone = false)
        }
        play(SoundState(sample = sound))
    }

    fun playOwn() = play(SoundState(isOwnSample = true))

    fun addOwn(file: Uri) {
        stopSample()
        addJob?.cancel()
        soundState.value = SoundState(isAdding = true)
        addJob = viewModelScope.launch {
            val address = sounds.add(file)
            if (address == null) {
                soundState.value = SoundState(couldNotAdd = true)
            } else {
                val name = sounds.nameOf(address)
                change {
                    it.copy(draft = it.draft.copy(ownSound = address), ownSoundName = name, isOwnSoundGone = false)
                }
                playOwn()
            }
        }
    }

    fun stopSample() {
        sampleJob?.cancel()
        player.release()
        soundState.update { it.copy(sample = null, isOwnSample = false) }
    }

    fun save(onSaved: (Alarm) -> Unit) {
        val draft = current()?.draft ?: return
        // Two quick presses must not make two alarms.
        if (saveJob?.isActive == true) return
        saveJob = viewModelScope.launch {
            val alarm = book.save(draft.toAlarm())
            close()
            onSaved(alarm)
        }
    }

    override fun onCleared() {
        super.onCleared()
        player.release()
    }

    private fun play(what: SoundState) {
        val draft = current()?.draft ?: return
        stopSample()
        soundState.value = what
        player.playPreview(draft.toAlarm().soundConfig)
        sampleJob = viewModelScope.launch {
            delay(SAMPLE_MS)
            stopSample()
        }
    }

    private fun current(): Editing? = state.get<String>(KEY)?.let { Json.decodeFromString<Editing>(it) }

    private fun set(editing: Editing) {
        state[KEY] = Json.encodeToString(editing)
    }

    private fun change(block: (Editing) -> Editing) {
        current()?.let { set(block(it)) }
    }

    private fun changeDraft(block: (AlarmDraft) -> AlarmDraft) = change { it.copy(draft = block(it.draft)) }

    companion object {
        private const val KEY = "editing"
        private const val SAMPLE_MS = 6_000L
        private const val STOP_AFTER_MS = 5_000L
    }
}
