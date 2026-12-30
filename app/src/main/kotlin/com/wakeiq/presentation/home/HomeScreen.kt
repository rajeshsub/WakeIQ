package com.wakeiq.presentation.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wakeiq.R
import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.domain.alarm.ComingRing
import com.wakeiq.domain.model.Alarm
import com.wakeiq.presentation.common.BarButton
import com.wakeiq.presentation.common.ClockText
import com.wakeiq.presentation.common.Glyphs
import com.wakeiq.presentation.common.IconAndText
import com.wakeiq.presentation.common.NeedsYouCard
import com.wakeiq.presentation.common.ScreenBar
import com.wakeiq.presentation.common.dayAndTime
import com.wakeiq.presentation.common.rememberClockText
import com.wakeiq.presentation.common.timeLeft
import com.wakeiq.presentation.permissions.allowText
import com.wakeiq.presentation.permissions.whyText
import com.wakeiq.presentation.settings.UpdateCard
import java.time.LocalTime
import java.time.ZonedDateTime

@Composable
fun HomeScreen(state: HomeUiState, deleted: Alarm?, openId: Long?, actions: HomeActions) {
    val messages = remember { SnackbarHostState() }
    OfferUndo(deleted, messages, actions)
    Scaffold(
        topBar = {
            ScreenBar(stringResource(R.string.alarms)) {
                BarButton(stringResource(R.string.settings), Glyphs.Settings, actions.openSettings)
            }
        },
        floatingActionButton = {
            if (state is HomeUiState.Ready) {
                ExtendedFloatingActionButton(onClick = actions.add) {
                    IconAndText(Glyphs.Plus, stringResource(R.string.new_alarm))
                }
            }
        },
        snackbarHost = { SnackbarHost(messages) },
    ) { padding ->
        when (state) {
            HomeUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            HomeUiState.Unreadable -> Headline(
                title = stringResource(R.string.unreadable_title),
                detail = stringResource(R.string.unreadable_text),
                modifier = Modifier.padding(padding),
            )
            is HomeUiState.Ready -> AlarmList(state, openId, actions, padding)
        }
    }
}

@Composable
private fun OfferUndo(deleted: Alarm?, messages: SnackbarHostState, actions: HomeActions) {
    if (deleted == null) return
    val time = rememberClockText().full(LocalTime.of(deleted.hour, deleted.minute))
    val message = if (deleted.label.isEmpty()) {
        stringResource(R.string.alarm_deleted, time)
    } else {
        stringResource(R.string.named_alarm_deleted, time, deleted.label)
    }
    val undo = stringResource(R.string.undo)
    LaunchedEffect(deleted) {
        // Android lengthens this for people who need more time to read or reach a button.
        val result = messages.showSnackbar(message, undo, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) actions.undoDelete() else actions.forgetDeleted(deleted)
    }
}

@Composable
private fun AlarmList(state: HomeUiState.Ready, openId: Long?, actions: HomeActions, padding: PaddingValues) {
    val clock = rememberClockText()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        // Room to scroll the last alarm out from under the button.
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item(key = "next") {
            val (title, detail) = headline(state, clock)
            Headline(title, detail)
        }
        state.need?.let { need -> item(key = "need") { NeedCard(need, actions) } }
        items(state.alarms, key = { it.id }) { alarm ->
            AlarmRow(
                alarm = alarm,
                clock = clock,
                now = state.now,
                isOpen = alarm.id == openId,
                actions = actions,
                modifier = Modifier.animateItem().padding(12.dp, 4.dp),
            )
        }
    }
}

@Composable
private fun Headline(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp, 6.dp, 16.dp, 16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}

@Composable
private fun headline(state: HomeUiState.Ready, clock: ClockText): Pair<String, String> {
    val coming = state.coming
    return when {
        state.alarms.isEmpty() -> stringResource(R.string.no_alarms_title) to stringResource(R.string.no_alarms_text)
        coming == null -> stringResource(R.string.no_alarm_is_on) to stringResource(R.string.turn_one_on)
        state.need == Need.Allow(PhonePermission.EXACT_ALARMS) ->
            stringResource(R.string.cannot_ring_title, clock.full(coming.at)) to
                stringResource(R.string.cannot_ring_text)
        coming is ComingRing.AfterSnooze ->
            stringResource(R.string.ring_again_at, clock.full(coming.at)) to
                stringResource(R.string.after_snooze, timeLeft(state.now, coming.at))
        else -> stringResource(R.string.rings_at, dayAndTime(coming.at, state.now, clock)) to
            howItRings(coming, state.now, clock)
    }
}

@Composable
private fun howItRings(coming: ComingRing, now: ZonedDateTime, clock: ClockText): String {
    val left = timeLeft(now, coming.at)
    if (coming !is ComingRing.Gentle) return stringResource(R.string.in_at_once, left)
    val quiet = coming.quietFrom?.let(clock::full)
    val watch = coming.watchFrom?.let(clock::full)
    return when {
        quiet == null -> stringResource(R.string.in_gentle_now, left)
        watch != null -> stringResource(R.string.in_gentle_or_watch, left, quiet, watch)
        coming.isWatched -> stringResource(R.string.in_gentle_or_sooner, left, quiet)
        else -> stringResource(R.string.in_gentle, left, quiet)
    }
}

@Composable
private fun NeedCard(need: Need, actions: HomeActions) {
    val modifier = Modifier.padding(12.dp, 0.dp, 12.dp, 12.dp)
    when (need) {
        is Need.Allow -> NeedsYouCard(
            title = allowText(need.permission),
            why = whyText(need.permission),
            button = allowText(need.permission),
            onClick = { actions.allow(need.permission) },
            modifier = modifier,
        )
        is Need.ChooseSound -> NeedsYouCard(
            title = stringResource(
                R.string.choose_another_sound,
                rememberClockText().full(LocalTime.of(need.alarm.hour, need.alarm.minute)),
            ),
            why = stringResource(R.string.sound_gone, need.fileName),
            button = stringResource(R.string.choose_sound),
            onClick = { actions.chooseSound(need.alarm.id) },
            modifier = modifier,
        )
        is Need.Update -> UpdateCard(need.state, actions.update, modifier)
    }
}
