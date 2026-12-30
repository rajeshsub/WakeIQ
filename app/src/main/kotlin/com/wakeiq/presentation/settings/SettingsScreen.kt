package com.wakeiq.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wakeiq.R
import com.wakeiq.domain.model.MotionSensitivity
import com.wakeiq.presentation.WarmScreen
import com.wakeiq.presentation.common.BackButton
import com.wakeiq.presentation.common.CardShape
import com.wakeiq.presentation.common.FieldLabel
import com.wakeiq.presentation.common.Glyphs
import com.wakeiq.presentation.common.LinkRow
import com.wakeiq.presentation.common.NeedsYouMark
import com.wakeiq.presentation.common.ScreenBar
import com.wakeiq.presentation.common.SectionTitle
import com.wakeiq.presentation.common.SwitchRow
import com.wakeiq.presentation.common.isTextLarge
import com.wakeiq.presentation.common.rememberClockText
import com.wakeiq.presentation.common.rememberLinkOpener
import com.wakeiq.presentation.theme.WakeIQTheme
import java.time.LocalTime

@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions) {
    Scaffold(
        topBar = { ScreenBar(stringResource(R.string.settings), leading = { BackButton(actions.back) }) },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Column(Modifier.padding(16.dp, 4.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                ForEveryAlarm(state, actions)
            }
            SectionTitle(stringResource(R.string.this_phone), SectionPadding)
            val clock = rememberClockText()
            SwitchRow(
                title = stringResource(R.string.warm_screen),
                detail = stringResource(
                    R.string.warm_screen_text,
                    clock.full(LocalTime.of(WarmScreen.ON_HOUR, 0)),
                    clock.full(LocalTime.of(WarmScreen.OFF_HOUR, 0)),
                ),
                isOn = state.isScreenWarm,
                onChange = actions.setWarmScreen,
            )
            Permissions(state.needsPermissions, actions.openPermissions)
            state.update?.let { UpdatesSection(it, state.updatesByThemselves, actions) }
            SectionTitle(stringResource(R.string.about), SectionPadding)
            val open = rememberLinkOpener()
            LinkRow(stringResource(R.string.how_it_wakes_you), actions.openAbout)
            LinkRow(stringResource(R.string.privacy_policy), actions.openPrivacy)
            LinkRow(stringResource(R.string.source_code), { open(SOURCE_CODE) })
        }
    }
}

internal val SectionPadding = Modifier.padding(16.dp, 22.dp, 16.dp, 4.dp)

@Composable
private fun ForEveryAlarm(state: SettingsUiState, actions: SettingsActions) {
    SectionTitle(stringResource(R.string.for_every_alarm))
    Stepper(
        label = stringResource(R.string.gentle_start),
        step = state.gentleStart,
        effect = stringResource(R.string.gentle_start_text),
        onChange = actions.setGentleStart,
    )
    val smart = state.smartWake
    Stepper(
        label = stringResource(R.string.smart_wake),
        step = smart,
        effect = when {
            smart.value == 0 -> stringResource(R.string.smart_wake_is_off)
            smart.value <= state.ring.gentleStartMinutes -> stringResource(R.string.smart_wake_no_use)
            smart.more == null -> stringResource(R.string.smart_wake_longest, smart.value)
            else -> stringResource(R.string.smart_wake_effect)
        },
        onChange = actions.setSmartWake,
    )
    Movement(state.ring.sensitivity, actions.setSensitivity)
    Stepper(
        label = stringResource(R.string.snooze),
        step = state.snooze,
        effect = stringResource(R.string.snooze_text),
        onChange = actions.setSnooze,
    )
}

@Composable
private fun Stepper(label: String, step: Step, effect: String, onChange: (Int) -> Unit) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                FieldLabel(label)
                Text(
                    text = if (step.value ==
                        0
                    ) {
                        stringResource(R.string.off)
                    } else {
                        stringResource(R.string.minutes, step.value)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            StepButton(Glyphs.Minus, stringResource(R.string.less, label), step.less, onChange)
            StepButton(Glyphs.Plus, stringResource(R.string.more, label), step.more, onChange)
        }
        FieldLabel(effect)
    }
}

@Composable
private fun StepButton(icon: ImageVector, description: String, target: Int?, onChange: (Int) -> Unit) {
    FilledTonalIconButton(
        onClick = { target?.let(onChange) },
        enabled = target != null,
        modifier = Modifier.size(56.dp, 48.dp).semantics { contentDescription = description },
    ) { Icon(icon, contentDescription = null) }
}

private val Movements = listOf(
    MotionSensitivity.HIGH to R.string.movement_little,
    MotionSensitivity.MEDIUM to R.string.movement_some,
    MotionSensitivity.LOW to R.string.movement_lot,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Movement(chosen: MotionSensitivity, onChoose: (MotionSensitivity) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(R.string.movement_needed))
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (isTextLarge()) 1 else Movements.size,
        ) {
            Movements.forEach { (sensitivity, name) ->
                val isOn = sensitivity == chosen
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .selectable(selected = isOn, role = Role.RadioButton) { onChoose(sensitivity) },
                    shape = shape,
                    color = if (isOn) colors.primaryContainer else colors.surface,
                    contentColor = if (isOn) colors.onPrimaryContainer else colors.onSurface,
                    border = BorderStroke(1.dp, if (isOn) colors.primary else colors.outline),
                ) {
                    Row(
                        modifier = Modifier.heightIn(min = 48.dp).padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isOn) Icon(Glyphs.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(name),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isOn) FontWeight.Medium else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Permissions(needsUser: Boolean, onOpen: () -> Unit) {
    if (!needsUser) {
        LinkRow(stringResource(R.string.phone_permissions), onOpen, stringResource(R.string.permissions_all))
        return
    }
    val notice = WakeIQTheme.colors.notice
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(12.dp, 4.dp),
        shape = CardShape,
        color = notice.background,
        contentColor = notice.content,
    ) {
        Row(Modifier.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                NeedsYouMark()
                Text(stringResource(R.string.phone_permissions), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.permissions_missing), style = MaterialTheme.typography.bodySmall)
            }
            Icon(Glyphs.Next, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

private const val SOURCE_CODE = "https://github.com/rajeshsub/WakeIQ"
