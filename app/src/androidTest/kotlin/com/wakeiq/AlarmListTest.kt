package com.wakeiq

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wakeiq.domain.alarm.AlarmBook
import com.wakeiq.domain.model.Alarm
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

/**
 * The way from the list to a new alarm and back, on a real phone's screen. It is one test, because
 * the settings file may be opened only once in a process. No text is typed: the keyboard's
 * animation hangs on the emulator that CI uses.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class AlarmListTest {
    @get:Rule(order = 0)
    val permissionsRule = GrantSystemPermissionsRule()

    @get:Rule(order = 1)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 2)
    val screen = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var book: AlarmBook

    @Before
    fun startWithNoAlarms() {
        hiltRule.inject()
        waitForText(R.string.new_alarm)
        alarms().forEach { runBlocking { book.delete(it.id) } }
        waitForText(R.string.no_alarms_title)
    }

    @Test
    fun anAlarmCanBeAddedDeletedBroughtBackAndTurnedOff() {
        val alarm = addAlarm()
        assertTrue(alarm.isOn)

        deleteAsAScreenReader()
        waitForText(R.string.undo)
        waitForText(R.string.no_alarms_title)
        assertEquals(emptyList<Alarm>(), alarms())

        press(R.string.undo)
        waitFor("the alarm to come back", isToggleable())
        assertEquals(listOf(alarm), alarms())

        screen.onNode(isToggleable()).performClick()
        waitForText(R.string.no_alarm_is_on)
        assertFalse(alarms().single().isOn)

        openNewAlarm()
        press(R.string.close)
        waitForText(R.string.new_alarm)
        assertEquals("closing a form that was not changed saves nothing", 1, alarms().size)
    }

    private fun addAlarm(): Alarm {
        openNewAlarm()
        press(R.string.save_alarm)
        waitForText(R.string.new_alarm)
        return alarms().single()
    }

    private fun openNewAlarm() {
        press(R.string.new_alarm)
        waitForText(R.string.when_should_it_ring)
        press(R.string.set_time)
        waitForText(R.string.save_alarm)
    }

    // A screen reader cannot swipe a row away, so deleting is also an action in the row's menu.
    private fun deleteAsAScreenReader() {
        val hasMenu = SemanticsMatcher("has a menu of actions") { SemanticsActions.CustomActions in it.config }
        val actions = screen.onNode(hasMenu).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        screen.runOnUiThread { actions.single { it.label == text(R.string.delete_alarm) }.action() }
    }

    private fun alarms(): List<Alarm> = runBlocking { book.alarms.first() }

    private fun text(@StringRes id: Int): String = screen.activity.getString(id)

    private fun press(@StringRes id: Int) {
        screen.onNodeWithText(text(id)).performClick()
    }

    private fun waitForText(@StringRes id: Int) = waitFor(text(id), hasText(text(id)))

    // The emulator can stand still for many seconds, so the wait is long.
    private fun waitFor(what: String, matcher: SemanticsMatcher) = screen.waitUntil(what, 30_000) {
        screen.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }
}
