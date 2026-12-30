package com.wakeiq.presentation.edit

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.wakeiq.data.audio.AudioPlayer
import com.wakeiq.data.audio.SoundLibrary
import com.wakeiq.domain.alarm.ComingRing
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.BundledSound
import com.wakeiq.domain.model.SoundConfig
import com.wakeiq.domain.model.SoundType
import com.wakeiq.presentation.ScreenTest
import com.wakeiq.presentation.now
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek

@OptIn(ExperimentalCoroutinesApi::class)
class EditAlarmViewModelTest : ScreenTest() {
    private val handle = SavedStateHandle()
    private val player = mockk<AudioPlayer>(relaxed = true)
    private val sounds = mockk<SoundLibrary> {
        coEvery { isAvailable(any()) } returns true
        coEvery { nameOf(RAGA) } returns "raga.mp3"
        coEvery { add(any()) } returns RAGA
    }
    private val editor by lazy { editor() }
    private val open get() = editor.uiState.now

    private fun editor() = EditAlarmViewModel(handle, phone.store, phone.book, sounds, player, prefs, phone.time).kept()

    private suspend fun work() = phone.book.save(
        Alarm(hour = 6, minute = 0, daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY), label = "Work"),
    )

    @Test
    fun `a new alarm starts with its time, which is nothing to lose yet`() = showing({ editor.uiState }) {
        editor.openNew()
        assertEquals(EditStep.TIME, open.editing.step)

        editor.setTime(6, 30)
        assertEquals(EditStep.FORM, open.editing.step)
        assertFalse(open.editing.isChanged)

        editor.leave()
        assertNull(editor.uiState.value)
        assertTrue(phone.store.getAll().isEmpty())
    }

    @Test
    fun `leaving asks when something would be lost`() = showing({ editor.uiState }) {
        editor.open(work().id)
        editor.setTime(6, 30)

        editor.leave()
        assertEquals(EditStep.LEAVE, open.editing.step)

        editor.show(EditStep.FORM)
        editor.setTime(6, 0)
        editor.leave()
        assertNull(editor.uiState.value, "back at the saved time there is nothing to lose")
    }

    @Test
    fun `it tells when it will ring as the time and the days change`() = showing({ editor.uiState }) {
        editor.openNew()
        editor.setTime(6, 30)
        assertEquals("2026-06-02T06:30", open.coming?.at?.toLocalDateTime().toString())

        editor.toggleDay(DayOfWeek.FRIDAY)
        assertEquals("2026-06-05T06:30", open.coming?.at?.toLocalDateTime().toString())

        editor.toggleDay(DayOfWeek.FRIDAY)
        editor.setTime(22, 45)
        assertTrue(open.isNap)
        assertTrue(open.coming is ComingRing.AtOnce)
    }

    @Test
    fun `every day turns all days on, and off again`() = showing({ editor.uiState }) {
        editor.open(work().id)

        editor.toggleEveryDay()
        assertEquals(DayOfWeek.entries.toSet(), open.draft.days)
        editor.toggleEveryDay()
        assertEquals(emptySet<DayOfWeek>(), open.draft.days)
    }

    @Test
    fun `saving stores the alarm, sets it and closes`() = showing({ editor.uiState }) {
        var saved: Alarm? = null
        editor.openNew()
        editor.setTime(6, 30)
        editor.setName(" Run ")
        editor.setColor(2)
        editor.setSmartWake(false)
        editor.save { saved = it }

        assertNull(editor.uiState.value)
        assertEquals("Run", saved?.label)
        assertEquals(phone.store.getAll().single(), saved)
        phone.until("06:30")
        assertEquals("06:30", phone.ringsFor)
    }

    @Test
    fun `two quick presses on save make one alarm`() = showing({ editor.uiState }) {
        editor.openNew()
        editor.setTime(6, 30)
        val storing = launch { phone.session.change { delay(100) } }
        editor.save {}
        editor.save {}
        storing.join()
        advanceTimeBy(100)

        assertEquals(1, phone.store.getAll().size)
    }

    @Test
    fun `another alarm pressed on a tablet waits until the changes are dropped`() = showing({ editor.uiState }) {
        val first = work()
        val second = phone.book.save(Alarm(hour = 9, minute = 0))
        editor.open(first.id)
        editor.setName("Run")

        editor.open(second.id)
        assertEquals(EditStep.LEAVE, open.editing.step)
        assertEquals(first.id, open.draft.id)
        editor.show(EditStep.FORM)
        assertEquals("Run", open.draft.name, "staying keeps the changes")

        editor.open(second.id)
        editor.close()
        assertEquals(second.id, open.draft.id)
        editor.close()
        assertNull(editor.uiState.value)
    }

    @Test
    fun `the open alarm pressed again keeps its changes`() = showing({ editor.uiState }) {
        val alarm = work()
        editor.open(alarm.id)
        editor.setName("Run")
        editor.open(alarm.id, EditStep.SOUND)

        assertEquals("Run", open.draft.name)
        assertEquals(EditStep.SOUND, open.editing.step)
    }

    @Test
    fun `an alarm set last night is no nap when looked at in the morning`() = showing({ editor.uiState }) {
        val alarm = phone.book.save(Alarm(hour = 7, minute = 0))
        phone.until("06:20")
        advanceTimeBy(61_000)
        editor.open(alarm.id)
        assertFalse(open.isNap)

        editor.setTime(7, 10)
        assertTrue(open.isNap)
    }

    @Test
    fun `a file still being copied does not land in another alarm`() = showing({ editor.uiState }) {
        val copying = CompletableDeferred<String?>()
        coEvery { sounds.add(any()) } coAnswers { copying.await() }
        val second = phone.book.save(Alarm(hour = 9, minute = 0))
        editor.open(work().id, EditStep.SOUND)
        editor.addOwn(mockk<Uri>())
        editor.show(EditStep.FORM)
        assertFalse(open.sounds.isAdding)
        editor.open(second.id)

        copying.complete(RAGA)

        assertNull(open.draft.ownSound)
    }

    @Test
    fun `an unfinished alarm is still open after Android closed the app`() = showing({ editor.uiState }) {
        editor.openNew()
        editor.setTime(6, 30)
        editor.setName("Run")

        val again = editor()
        keepLooking(again.uiState)

        assertEquals("Run", again.uiState.now.draft.name)
    }

    @Test
    fun `an alarm that is gone does not open`() = showing({ editor.uiState }) {
        editor.open(99)

        assertNull(editor.uiState.value)
    }

    @Test
    fun `picking a sound plays a sample that ends by itself`() = showing({ editor.uiState }) {
        editor.open(work().id, EditStep.SOUND)
        editor.pick(BundledSound.PIANO)

        assertEquals(BundledSound.PIANO, open.sounds.sample)
        verify { player.playPreview(match { it.bundledSound == BundledSound.PIANO && it.type == SoundType.BUNDLED }) }

        advanceTimeBy(6_001)
        assertNull(open.sounds.sample)
    }

    @Test
    fun `an own sound is copied, named and played`() = showing({ editor.uiState }) {
        val copying = CompletableDeferred<String?>()
        coEvery { sounds.add(any()) } coAnswers { copying.await() }
        editor.open(work().id, EditStep.SOUND)
        editor.addOwn(mockk<Uri>())
        assertTrue(open.sounds.isAdding)

        copying.complete(RAGA)

        assertEquals(RAGA, open.draft.ownSound)
        assertEquals("raga.mp3", open.editing.ownSoundName)
        assertTrue(open.sounds.isOwnSample)
    }

    @Test
    fun `a file without sound changes nothing and is said`() = showing({ editor.uiState }) {
        coEvery { sounds.add(any()) } returns null
        editor.open(work().id, EditStep.SOUND)
        editor.addOwn(mockk<Uri>())

        assertTrue(open.sounds.couldNotAdd)
        assertFalse(open.editing.isChanged)
        editor.show(EditStep.FORM)
        assertFalse(open.sounds.couldNotAdd)
    }

    @Test
    fun `an own sound that is gone is said until another is picked`() = showing({ editor.uiState }) {
        coEvery { sounds.isAvailable(any()) } returns false
        val alarm = phone.book.save(
            Alarm(hour = 6, minute = 0, soundConfig = SoundConfig(SoundType.CUSTOM, customUri = RAGA)),
        )
        editor.open(alarm.id)
        assertTrue(open.editing.isOwnSoundGone)
        assertEquals("raga.mp3", open.editing.ownSoundName)

        editor.pick(BundledSound.STREAM)
        assertFalse(open.editing.isOwnSoundGone)
        assertNull(open.draft.ownSound)
    }

    private companion object {
        const val RAGA = "file:///sounds/1/raga.mp3"
    }
}
