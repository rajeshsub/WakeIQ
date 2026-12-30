package com.wakeiq.presentation.alarm

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeiq.R
import com.wakeiq.presentation.common.BigTime
import com.wakeiq.presentation.common.Glyphs
import com.wakeiq.presentation.common.dayAndTime
import com.wakeiq.presentation.common.navigationSafe
import com.wakeiq.presentation.common.rememberClockText
import com.wakeiq.presentation.theme.RingingClock
import kotlinx.coroutines.delay

private val Soft = Color(0xFFEBD9CC)
private val SunButton = Color(0xFFFFD08A)
private val OnSunButton = Color(0xFF3A1C00)
private val LowestSky = 72.dp
private const val SETTLE_MS = 1_000L

@Composable
fun RingScreen(state: RingScreenState, actions: RingActions) {
    // Back must not leave the sound on with nothing to stop it.
    BackHandler { if (state !is RingScreenState.Ringing) actions.done() }
    val progress = when (state) {
        is RingScreenState.Ringing -> state.progress
        is RingScreenState.Snoozed -> SNOOZED_LIGHT
        is RingScreenState.Stopped -> 1f
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Ground)) {
        if (maxWidth > maxHeight && maxHeight < 520.dp) {
            Row(Modifier.fillMaxSize()) {
                Sunrise(progress, Modifier.fillMaxHeight().weight(2f))
                Column(
                    modifier = Modifier.weight(3f).fillMaxHeight().safeDrawingPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Words(state, isLow = true, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
                    Buttons(state, actions, isLow = true)
                }
            }
        } else {
            Column(Modifier.fillMaxSize().navigationSafe(), horizontalAlignment = Alignment.CenterHorizontally) {
                SkyOverGround(
                    modifier = Modifier.weight(1f),
                    sky = { Sunrise(progress, Modifier.fillMaxSize()) },
                    ground = { Words(state, isLow = false, Modifier.padding(20.dp, 6.dp, 20.dp, 14.dp)) },
                )
                Buttons(state, actions, isLow = false, Modifier.padding(20.dp, 14.dp, 20.dp, 28.dp))
            }
        }
    }
}

// The ground takes what its words need, the sky all the rest. With very large text the sky keeps a
// little height and the two scroll. The buttons are outside, so they are always in reach.
@Composable
private fun SkyOverGround(modifier: Modifier, sky: @Composable () -> Unit, ground: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val height = maxHeight
        Layout(listOf(sky, ground), Modifier.verticalScroll(rememberScrollState())) { (skies, grounds), constraints ->
            val words = grounds.first().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            val skyHeight = maxOf(height.roundToPx() - words.height, LowestSky.roundToPx())
            val scene = skies.first().measure(Constraints.fixed(constraints.maxWidth, skyHeight))
            layout(constraints.maxWidth, skyHeight + words.height) {
                scene.place(0, 0)
                words.place(0, skyHeight)
            }
        }
    }
}

@Composable
private fun Words(state: RingScreenState, isLow: Boolean, modifier: Modifier) {
    val clock = rememberClockText()
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BigTime(
            time = state.now.toLocalTime(),
            clock = clock,
            style = if (isLow) RingingClock.copy(fontSize = 56.sp, lineHeight = 60.sp) else RingingClock,
            halfSize = if (isLow) 20.sp else 30.sp,
            color = Color.White,
        )
        Text(
            text = title(state),
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = if (isLow) 2.dp else 8.dp).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        Text(
            text = detail(state),
            style = MaterialTheme.typography.bodyLarge,
            color = Soft,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun title(state: RingScreenState): String {
    val clock = rememberClockText()
    return when (state) {
        is RingScreenState.Ringing ->
            state.name.ifEmpty { stringResource(R.string.ring_unnamed, clock.full(state.setFor)) }
        is RingScreenState.Snoozed -> stringResource(R.string.ring_again_at, clock.full(state.until))
        is RingScreenState.Stopped -> stringResource(R.string.ring_stopped)
    }
}

@Composable
private fun detail(state: RingScreenState): String {
    val clock = rememberClockText()
    return when (state) {
        is RingScreenState.Ringing -> when {
            state.isEarly -> stringResource(R.string.ring_early, clock.full(state.setFor))
            state.fullAt != null -> stringResource(R.string.ring_full_at, clock.full(state.fullAt))
            state.name.isEmpty() -> stringResource(R.string.ring_full)
            else -> stringResource(R.string.ring_set_for, clock.full(state.setFor))
        }
        is RingScreenState.Snoozed -> stringResource(R.string.ring_snoozed_for, state.snoozeMinutes)
        is RingScreenState.Stopped -> state.next?.let {
            stringResource(R.string.ring_next, dayAndTime(it, state.now, clock))
        }
            ?: stringResource(R.string.no_alarm_is_on)
    }
}

// Done stands where the pressed button was, so a second press by a sleepy hand changes nothing. For
// the first second after a change the buttons take no press at all.
@Composable
private fun Buttons(state: RingScreenState, actions: RingActions, isLow: Boolean, modifier: Modifier = Modifier) {
    val height = if (isLow) 56.dp else 72.dp
    var isSettled by remember(state::class) { mutableStateOf(state is RingScreenState.Ringing) }
    LaunchedEffect(state::class) {
        delay(SETTLE_MS)
        isSettled = true
    }
    fun once(action: () -> Unit): () -> Unit = { if (isSettled) action() }
    val done = stringResource(R.string.done)
    Column(modifier.widthIn(max = 520.dp), Arrangement.spacedBy(if (isLow) 10.dp else 18.dp)) {
        when (state) {
            is RingScreenState.Ringing -> {
                RingButton(
                    stringResource(R.string.ring_snooze, state.snoozeMinutes),
                    height,
                    true,
                    Glyphs.Snooze,
                    once(actions.snooze),
                )
                RingButton(stringResource(R.string.ring_stop), height, false, Glyphs.Stop, once(actions.stop))
            }
            is RingScreenState.Snoozed -> {
                RingButton(done, height, true, null, once(actions.done))
                RingButton(
                    stringResource(R.string.stop_this_alarm),
                    height,
                    false,
                    Glyphs.Stop,
                    once {
                        actions.stopSnooze(state.alarmId)
                    },
                )
            }
            is RingScreenState.Stopped -> {
                RingButton(
                    stringResource(R.string.ring_again_in, state.snoozeMinutes),
                    height,
                    false,
                    null,
                    once(actions.ringAgainLater),
                )
                RingButton(done, height, true, null, once(actions.done))
            }
        }
    }
}

@Composable
private fun RingButton(text: String, height: Dp, isMain: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = height).semantics { role = Role.Button },
        shape = CircleShape,
        color = if (isMain) SunButton else Color.Transparent,
        contentColor = if (isMain) OnSunButton else Color.White,
        border = if (isMain) null else BorderStroke(2.dp, Soft),
    ) {
        Row(
            modifier = Modifier.padding(PaddingValues(horizontal = 20.dp, vertical = 10.dp)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(30.dp))
                Spacer(Modifier.size(9.dp))
            }
            Text(
                text,
                fontSize = 21.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val SNOOZED_LIGHT = 0.2f
