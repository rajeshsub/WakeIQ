package com.wakeiq.presentation.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeiq.R
import com.wakeiq.domain.model.Alarm
import com.wakeiq.presentation.common.BigTime
import com.wakeiq.presentation.common.CardShape
import com.wakeiq.presentation.common.ClockText
import com.wakeiq.presentation.common.Glyphs
import com.wakeiq.presentation.common.QuietButton
import com.wakeiq.presentation.common.daysText
import com.wakeiq.presentation.theme.Tint
import com.wakeiq.presentation.theme.WakeIQTheme
import java.time.LocalTime
import java.time.ZonedDateTime

/** One alarm. A press opens it, the switch turns it on and off, a swipe deletes it. */
@Composable
internal fun AlarmRow(
    alarm: Alarm,
    clock: ClockText,
    now: ZonedDateTime,
    isOpen: Boolean,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    // Not kept across screens, or an alarm brought back would come back swiped away.
    val density = LocalDensity.current
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipe = remember(alarm.id) {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, density, positionalThreshold = threshold)
    }
    LaunchedEffect(swipe.currentValue) {
        if (swipe.currentValue != SwipeToDismissBoxValue.Settled) actions.delete(alarm.id)
    }
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = { DeleteGround(isFromStart = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd) },
        modifier = modifier,
    ) { AlarmCard(alarm, clock, now, isOpen, actions) }
}

@Composable
private fun DeleteGround(isFromStart: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxSize(),
        shape = CardShape,
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
    ) {
        Box(Modifier.padding(horizontal = 24.dp), if (isFromStart) Alignment.CenterStart else Alignment.CenterEnd) {
            Icon(Glyphs.Bin, contentDescription = null)
        }
    }
}

@Composable
private fun AlarmCard(alarm: Alarm, clock: ClockText, now: ZonedDateTime, isOpen: Boolean, actions: HomeActions) {
    val scheme = MaterialTheme.colorScheme
    val plain = Tint(scheme.surfaceContainer, if (alarm.isOn) scheme.onSurface else scheme.onSurfaceVariant)
    val tint = WakeIQTheme.colors.tints.getOrNull(alarm.colorIndex - 1)?.takeIf { alarm.isOn } ?: plain
    val time = LocalTime.of(alarm.hour, alarm.minute)
    val delete = stringResource(R.string.delete_alarm)
    val edit = stringResource(R.string.edit_alarm)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("alarm_card_${alarm.id}"),
        shape = CardShape,
        color = tint.background,
        contentColor = tint.content,
        border = if (isOpen) BorderStroke(3.dp, tint.content) else null,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .clip(CardShape)
                    // TalkBack cannot swipe a row away, so the same action is in its menu.
                    .semantics {
                        customActions =
                            listOf(CustomAccessibilityAction(delete) { true.also { actions.delete(alarm.id) } })
                    }
                    .clickable(onClickLabel = edit) { actions.open(alarm.id) }
                    .padding(16.dp, 12.dp, 16.dp, 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    BigTime(time, clock, MaterialTheme.typography.displaySmall, halfSize = 21.sp)
                    AboutAlarm(alarm)
                }
                val name = stringResource(R.string.alarm_switch, clock.full(time))
                Switch(
                    checked = alarm.isOn,
                    onCheckedChange = { actions.turn(alarm, it) },
                    modifier = Modifier.semantics { contentDescription = name },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = tint.content,
                        checkedBorderColor = tint.content,
                        checkedThumbColor = tint.background,
                    ),
                )
            }
            alarm.snoozedUntil?.let { until ->
                SnoozedPart(clock.full(until.atZone(now.zone)), tint) { actions.stopSnooze(alarm) }
            }
        }
    }
}

@Composable
private fun AboutAlarm(alarm: Alarm) {
    val off = stringResource(R.string.off)
    val days = daysText(alarm.daysOfWeek, isAfterName = alarm.label.isNotEmpty() || !alarm.isOn)
    val strong = MaterialTheme.colorScheme.onSurface
    Text(
        text = buildAnnotatedString {
            if (!alarm.isOn) {
                withStyle(SpanStyle(color = strong, fontWeight = FontWeight.Medium)) { append(off) }
                append(", ")
            }
            if (alarm.label.isNotEmpty()) append("${alarm.label}, ")
            append(days)
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SnoozedPart(until: String, tint: Tint, onStop: () -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 4.dp, bottom = 4.dp)) {
        HorizontalDivider(Modifier.padding(end = 12.dp), color = tint.content)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.snoozed_until, until),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            QuietButton(stringResource(R.string.stop_this_alarm), onStop, color = tint.content)
        }
    }
}
