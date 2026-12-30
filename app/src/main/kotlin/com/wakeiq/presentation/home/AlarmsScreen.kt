package com.wakeiq.presentation.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakeiq.R
import com.wakeiq.presentation.edit.EditActions
import com.wakeiq.presentation.edit.EditAlarmScreen
import com.wakeiq.presentation.edit.EditAlarmViewModel
import com.wakeiq.presentation.edit.EditStep
import com.wakeiq.presentation.edit.SoundActions
import com.wakeiq.presentation.permissions.rememberAsk

private val TwoPanesFrom = 840.dp
private val ListWidth = 400.dp

/** The alarms and the one that is open: one after the other on a phone, side by side on a tablet. */
@Composable
fun AlarmsScreen(
    onOpenSettings: () -> Unit,
    onNeedsAllowing: (Long) -> Unit,
    home: HomeViewModel = hiltViewModel(),
    editor: EditAlarmViewModel = hiltViewModel(),
) {
    val state by home.uiState.collectAsStateWithLifecycle()
    val deleted by home.deleted.collectAsStateWithLifecycle()
    val editing by editor.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { home.look() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { editor.stopSample() }

    val ask = rememberAsk(home::ask, home::look)
    val list: @Composable () -> Unit = {
        HomeScreen(
            state = state,
            deleted = deleted,
            openId = editing?.draft?.id,
            actions = HomeActions(
                add = editor::openNew,
                open = { editor.open(it) },
                turn = { alarm, isOn -> home.turn(alarm, isOn, onNeedsAllowing) },
                stopSnooze = home::stopSnooze,
                delete = { id ->
                    if (editing?.draft?.id == id) editor.close()
                    home.delete(id)
                },
                undoDelete = home::undoDelete,
                forgetDeleted = home::forgetDeleted,
                allow = ask,
                chooseSound = { editor.open(it, EditStep.SOUND) },
                openSettings = onOpenSettings,
                update = home::update,
            ),
        )
    }
    val form: @Composable () -> Unit = {
        editing?.let { open ->
            EditAlarmScreen(
                state = open,
                actions = editActions(
                    editor = editor,
                    onSave = { editor.save { home.afterSaving(it.id, onNeedsAllowing) } },
                    onDelete = {
                        editor.close()
                        home.delete(open.draft.id)
                    },
                ),
            )
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= TwoPanesFrom) {
            Row {
                Box(Modifier.width(ListWidth).fillMaxHeight()) { list() }
                VerticalDivider()
                Box(Modifier.weight(1f).fillMaxHeight()) { if (editing == null) NothingOpen() else form() }
            }
        } else if (editing == null) {
            list()
        } else {
            form()
        }
    }
}

private fun editActions(editor: EditAlarmViewModel, onSave: () -> Unit, onDelete: () -> Unit) = EditActions(
    leave = editor::leave,
    close = editor::close,
    show = editor::show,
    setTime = editor::setTime,
    toggleDay = editor::toggleDay,
    toggleEveryDay = editor::toggleEveryDay,
    setName = editor::setName,
    setColor = editor::setColor,
    setSmartWake = editor::setSmartWake,
    save = onSave,
    delete = onDelete,
    sounds = SoundActions(
        back = { editor.show(EditStep.FORM) },
        pick = editor::pick,
        playOwn = editor::playOwn,
        addOwn = editor::addOwn,
        stop = editor::stopSample,
    ),
)

@Composable
private fun NothingOpen() {
    Surface(Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.pick_an_alarm),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
