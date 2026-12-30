package com.wakeiq.presentation.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeiq.R
import com.wakeiq.domain.alarm.ComingRing
import com.wakeiq.presentation.common.BarButton
import com.wakeiq.presentation.common.BigTime
import com.wakeiq.presentation.common.CardShape
import com.wakeiq.presentation.common.FieldLabel
import com.wakeiq.presentation.common.Glyphs
import com.wakeiq.presentation.common.IconAndText
import com.wakeiq.presentation.common.MainButton
import com.wakeiq.presentation.common.NeedsYouMark
import com.wakeiq.presentation.common.QuietButton
import com.wakeiq.presentation.common.ScreenBar
import com.wakeiq.presentation.common.TouchTarget
import com.wakeiq.presentation.common.dayName
import com.wakeiq.presentation.common.isTextLarge
import com.wakeiq.presentation.common.name
import com.wakeiq.presentation.common.navigationSafe
import com.wakeiq.presentation.common.rememberClockText
import com.wakeiq.presentation.common.timeLeft
import com.wakeiq.presentation.theme.WakeIQTheme
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle

@Composable
fun EditAlarmScreen(state: EditUiState, actions: EditActions) {
    BackHandler(onBack = actions.leave)
    if (state.editing.step == EditStep.SOUND) {
        SoundScreen(state, actions.sounds)
        return
    }
    Scaffold(
        topBar = {
            ScreenBar(
                title = stringResource(if (state.draft.isNew) R.string.new_alarm else R.string.edit_alarm),
                leading = { BarButton(stringResource(R.string.close), Glyphs.Close, actions.leave) },
            )
        },
        bottomBar = { SaveBar(actions.save) },
    ) { padding ->
        Column(
            modifier = Modifier.padding(
                padding,
            ).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) { Form(state, actions) }
    }
    when (state.editing.step) {
        EditStep.TIME -> TimeDialog(
            hour = state.draft.hour,
            minute = state.draft.minute,
            onSet = actions.setTime,
            // Nothing is there yet to go back to while a new alarm waits for its first time.
            onCancel = {
                if (state.editing.hasTime) actions.show(EditStep.FORM) else actions.close()
            },
        )
        EditStep.LEAVE -> LeaveDialog(state, onDiscard = actions.close, onStay = { actions.show(EditStep.FORM) })
        else -> Unit
    }
}

@Composable
private fun SaveBar(onSave: () -> Unit) {
    Surface {
        Column(Modifier.navigationSafe()) {
            HorizontalDivider()
            MainButton(
                text = stringResource(R.string.save_alarm),
                onClick = onSave,
                modifier = Modifier.padding(16.dp, 12.dp).fillMaxWidth().heightIn(min = 56.dp),
            )
        }
    }
}

@Composable
private fun Form(state: EditUiState, actions: EditActions) {
    TimeAndWhen(state, onChange = { actions.show(EditStep.TIME) })
    Days(state.draft.days, actions)
    Sound(state, onChange = { actions.show(EditStep.SOUND) })
    SmartWake(state, actions.setSmartWake)
    OutlinedTextField(
        value = state.draft.name,
        onValueChange = actions.setName,
        label = { Text(stringResource(R.string.name_optional)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
    Colors(state.draft.colorIndex, actions.setColor)
    if (!state.draft.isNew) {
        QuietButton(
            text = stringResource(R.string.delete_alarm),
            onClick = actions.delete,
            icon = Glyphs.Bin,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeAndWhen(state: EditUiState, onChange: () -> Unit) {
    Column {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BigTime(
                time = LocalTime.of(state.draft.hour, state.draft.minute),
                clock = rememberClockText(),
                style = MaterialTheme.typography.displayMedium,
                halfSize = 21.sp,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            FilledTonalButton(onChange, Modifier.align(Alignment.CenterVertically).heightIn(min = TouchTarget)) {
                IconAndText(null, stringResource(R.string.change_time))
            }
        }
        state.coming?.let {
            Text(
                whenText(it, state),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun whenText(coming: ComingRing, state: EditUiState): String {
    val day = dayName(coming.at, state.now, rememberClockText())
    val left = timeLeft(state.now, coming.at)
    return when {
        coming is ComingRing.AtOnce -> stringResource(R.string.rings_nap, day, left)
        state.draft.days.isEmpty() -> stringResource(R.string.rings_once, day, left)
        else -> stringResource(R.string.rings_day, day, left)
    }
}

@Composable
private fun Days(days: Set<DayOfWeek>, actions: EditActions) {
    val clock = rememberClockText()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(R.string.repeat_on))
        val inRow = if (isTextLarge()) LARGE_DAYS_IN_ROW else DAYS_IN_ROW
        DayOfWeek.entries.chunked(inRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { day ->
                    DayChip(
                        text = day.name(clock, TextStyle.SHORT),
                        spoken = day.name(clock, TextStyle.FULL),
                        isOn = day in days,
                        modifier = Modifier.weight(1f),
                    ) { actions.toggleDay(day) }
                }
                if (row.size < inRow) {
                    val everyDay = stringResource(R.string.every_day)
                    DayChip(
                        everyDay,
                        everyDay,
                        days.size == DayOfWeek.entries.size,
                        Modifier.weight(1f),
                        actions.toggleEveryDay,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayChip(text: String, spoken: String, isOn: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier.clip(shape).toggleable(value = isOn, role = Role.Checkbox, onValueChange = { onToggle() }),
        shape = shape,
        color = if (isOn) colors.primaryContainer else colors.surface,
        contentColor = if (isOn) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (isOn) colors.primary else colors.outline),
    ) {
        // The tick stands beside the name, or above it when the text is very large.
        FlowRow(
            modifier = Modifier.heightIn(min = TouchTarget).padding(2.dp, 4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.Center,
        ) {
            if (isOn) {
                Icon(
                    Glyphs.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp).align(Alignment.CenterVertically),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isOn) FontWeight.Medium else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { if (spoken != text) contentDescription = spoken },
            )
        }
    }
}

@Composable
private fun Sound(state: EditUiState, onChange: () -> Unit) {
    val name = state.editing.ownSoundName ?: stringResource(state.draft.sound.displayNameRes)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val label: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                FieldLabel(stringResource(R.string.sound))
                Text(name, style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (isTextLarge()) {
            label(Modifier)
            FilledTonalButton(onChange, Modifier.heightIn(min = TouchTarget)) {
                IconAndText(null, stringResource(R.string.change_sound))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                label(Modifier.weight(1f))
                QuietButton(stringResource(R.string.change_sound), onChange)
            }
        }
        if (state.editing.isOwnSoundGone) {
            val notice = WakeIQTheme.colors.notice
            Surface(shape = CardShape, color = notice.background, contentColor = notice.content) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NeedsYouMark()
                    Text(stringResource(R.string.sound_gone, name), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun SmartWake(state: EditUiState, onChange: (Boolean) -> Unit) {
    val minutes = state.settings.smartWindowMinutes
    val isPossible = !state.isNap && minutes > 0
    val isOn = isPossible && state.draft.useSmartWake
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isOn, enabled = isPossible, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = TouchTarget),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Checkbox(checked = isOn, onCheckedChange = null, enabled = isPossible, modifier = Modifier.padding(top = 2.dp))
        Column {
            val soft = MaterialTheme.colorScheme.onSurfaceVariant
            Text(
                text = stringResource(R.string.smart_wake),
                style = MaterialTheme.typography.bodyLarge,
                color = if (isPossible) MaterialTheme.colorScheme.onSurface else soft,
            )
            Text(
                text = when {
                    state.isNap -> stringResource(R.string.smart_wake_nap)
                    minutes == 0 -> stringResource(R.string.smart_wake_off)
                    else -> stringResource(R.string.smart_wake_text, minutes)
                },
                style = MaterialTheme.typography.bodySmall,
                color = soft,
            )
        }
    }
}

private val ColorNames = listOf(
    R.string.color_none,
    R.string.color_amber,
    R.string.color_rose,
    R.string.color_sage,
    R.string.color_ocean,
    R.string.color_violet,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Colors(chosen: Int, onChoose: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(R.string.color))
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = ColorNames.size,
        ) {
            ColorNames.forEachIndexed { index, name ->
                val isOn = index == chosen
                val tint = WakeIQTheme.colors.tints.getOrNull(index - 1)
                val content = tint?.content ?: scheme.onSurface
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 52.dp * LocalDensity.current.fontScale)
                        .selectable(selected = isOn, role = Role.RadioButton) { onChoose(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                        shape = RoundedCornerShape(14.dp),
                        color = tint?.background ?: scheme.surface,
                        contentColor = content,
                        border = if (isOn) BorderStroke(3.dp, content) else BorderStroke(1.dp, scheme.outline),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isOn) Icon(Glyphs.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(
                        text = stringResource(name),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOn) scheme.onSurface else scheme.onSurfaceVariant,
                        fontWeight = if (isOn) FontWeight.Medium else null,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaveDialog(state: EditUiState, onDiscard: () -> Unit, onStay: () -> Unit) {
    val clock = rememberClockText()
    val saved = LocalTime.of(state.editing.saved.hour, state.editing.saved.minute)
    val changed = LocalTime.of(state.draft.hour, state.draft.minute)
    AlertDialog(
        onDismissRequest = onStay,
        title = { Text(stringResource(R.string.discard_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = when {
                    state.draft.isNew -> stringResource(R.string.discard_new)
                    saved != changed -> stringResource(R.string.discard_time, clock.full(changed), clock.full(saved))
                    else -> stringResource(R.string.discard_other)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = { QuietButton(stringResource(R.string.discard), onDiscard) },
        dismissButton = { QuietButton(stringResource(R.string.keep_editing), onStay) },
    )
}

private const val DAYS_IN_ROW = 4
private const val LARGE_DAYS_IN_ROW = 2
