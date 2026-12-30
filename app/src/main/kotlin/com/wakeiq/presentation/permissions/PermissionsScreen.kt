package com.wakeiq.presentation.permissions

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakeiq.R
import com.wakeiq.data.phone.AndroidPermissions
import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.presentation.common.BackButton
import com.wakeiq.presentation.common.CardShape
import com.wakeiq.presentation.common.Glyphs
import com.wakeiq.presentation.common.MainButton
import com.wakeiq.presentation.common.QuietButton
import com.wakeiq.presentation.common.ScreenBar
import com.wakeiq.presentation.common.navigationSafe
import com.wakeiq.presentation.common.rememberClockText
import com.wakeiq.presentation.theme.WakeIQTheme
import java.time.LocalTime

@Composable
fun PermissionsRoute(onDone: () -> Unit, viewModel: PermissionsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.look() }
    // After an alarm was turned on, the screen has done its work once all is allowed.
    val isFinished = state.alarm != null && state.missing.isEmpty()
    LaunchedEffect(isFinished) { if (isFinished) onDone() }
    PermissionsScreen(state, onAsk = rememberAsk(viewModel::ask, viewModel::look), onDone = onDone)
}

/** Android's own question where there still is one, otherwise the page in the phone's settings. */
@SuppressLint("InlinedApi")
@Composable
fun rememberAsk(openSettings: (PhonePermission) -> Unit, onAnswer: () -> Unit): (PhonePermission) -> Unit {
    val context = LocalContext.current
    var couldExplain by rememberSaveable { mutableStateOf(false) }
    val question = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        // After two refusals Android says no without asking. Only the settings can change that.
        val isAskedForGood = !couldExplain && !canExplain(context)
        if (!isAllowed && isAskedForGood) openSettings(PhonePermission.NOTIFICATIONS)
        onAnswer()
    }
    return { permission ->
        if (permission == PhonePermission.NOTIFICATIONS && AndroidPermissions.hasNotificationQuestion(context)) {
            couldExplain = canExplain(context)
            question.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openSettings(permission)
        }
    }
}

// True from the first refusal until the second, false before and after.
@SuppressLint("InlinedApi")
private fun canExplain(context: Context): Boolean = context is Activity &&
    ActivityCompat.shouldShowRequestPermissionRationale(context, Manifest.permission.POST_NOTIFICATIONS)

@Composable
fun PermissionsScreen(state: PermissionsUiState, onAsk: (PhonePermission) -> Unit, onDone: () -> Unit) {
    val alarm = state.alarm
    Scaffold(
        topBar = {
            if (alarm == null) {
                ScreenBar(stringResource(R.string.phone_permissions), leading = { BackButton(onDone) })
            } else {
                ScreenBar(stringResource(R.string.before_the_first_ring))
            }
        },
        bottomBar = {
            if (alarm != null) {
                Surface {
                    QuietButton(
                        stringResource(R.string.not_now),
                        onDone,
                        Modifier.fillMaxWidth().navigationSafe().padding(16.dp, 8.dp),
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(
                padding,
            ).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (alarm != null) {
                val time = rememberClockText().full(LocalTime.of(alarm.hour, alarm.minute))
                Text(
                    text = stringResource(R.string.alarm_is_on, time),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            val intro = if (state.missing.isEmpty()) R.string.all_allowed else R.string.android_needs_ok
            Text(stringResource(intro), style = MaterialTheme.typography.bodyMedium)
            state.listed.forEach { Ask(it, isAllowed = it !in state.missing, onAsk = { onAsk(it) }) }
        }
    }
}

@Composable
private fun Ask(permission: PhonePermission, isAllowed: Boolean, onAsk: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Text(
                nameText(permission),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics {
                    heading()
                },
            )
            Text(
                text = purposeText(permission),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isAllowed) {
                val done = WakeIQTheme.colors.done
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Glyphs.Check, contentDescription = null, modifier = Modifier.size(20.dp), tint = done)
                    Text(stringResource(R.string.allowed), style = MaterialTheme.typography.labelLarge, color = done)
                }
            } else {
                MainButton(allowText(permission), onAsk, Modifier.padding(top = 14.dp))
            }
        }
    }
}

@Composable
private fun nameText(permission: PhonePermission) = stringResource(
    when (permission) {
        PhonePermission.EXACT_ALARMS -> R.string.exact_alarms
        PhonePermission.NOTIFICATIONS -> R.string.notifications
        PhonePermission.FULL_SCREEN -> R.string.full_screen
        PhonePermission.BACKGROUND -> R.string.background_use
    },
)

/** What it is good for. */
@Composable
private fun purposeText(permission: PhonePermission) = stringResource(
    when (permission) {
        PhonePermission.EXACT_ALARMS -> R.string.exact_alarms_for
        PhonePermission.NOTIFICATIONS -> R.string.notifications_for
        PhonePermission.FULL_SCREEN -> R.string.full_screen_for
        PhonePermission.BACKGROUND -> R.string.background_use_for
    },
)

@Composable
fun allowText(permission: PhonePermission) = stringResource(
    when (permission) {
        PhonePermission.EXACT_ALARMS -> R.string.allow_exact_alarms
        PhonePermission.NOTIFICATIONS -> R.string.allow_notifications
        PhonePermission.FULL_SCREEN -> R.string.allow_full_screen
        PhonePermission.BACKGROUND -> R.string.allow_background_use
    },
)

/** What goes wrong without it. */
@Composable
fun whyText(permission: PhonePermission) = stringResource(
    when (permission) {
        PhonePermission.EXACT_ALARMS -> R.string.without_exact_alarms
        PhonePermission.NOTIFICATIONS -> R.string.without_notifications
        PhonePermission.FULL_SCREEN -> R.string.without_full_screen
        PhonePermission.BACKGROUND -> R.string.without_background_use
    },
)
