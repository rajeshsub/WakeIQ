package com.wakeiq.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wakeiq.R
import com.wakeiq.presentation.common.QuietButton
import com.wakeiq.presentation.common.rememberClockText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeDialog(hour: Int, minute: Int, onSet: (Int, Int) -> Unit, onCancel: () -> Unit) {
    val picker = rememberTimePickerState(hour, minute, rememberClockText().is24Hour)
    // The dial needs more height than a phone on its side has.
    val hasRoomForDial = LocalConfiguration.current.screenHeightDp >= DIAL_NEEDS_DP
    var isTyping by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val colors = TimePickerDefaults.colors(
        clockDialColor = scheme.surface,
        timeSelectorUnselectedContainerColor = scheme.surface,
        periodSelectorSelectedContainerColor = scheme.primaryContainer,
        periodSelectorSelectedContentColor = scheme.onPrimaryContainer,
    )
    Dialog(onCancel, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(16.dp).widthIn(max = 400.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp, 24.dp, 20.dp, 14.dp)) {
                Text(
                    text = stringResource(R.string.when_should_it_ring),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 16.dp).semantics { heading() },
                )
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isTyping ||
                        !hasRoomForDial
                    ) {
                        TimeInput(picker, colors = colors)
                    } else {
                        TimePicker(picker, colors = colors)
                    }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (hasRoomForDial) {
                        QuietButton(stringResource(if (isTyping) R.string.use_the_dial else R.string.type_it), {
                            isTyping =
                                !isTyping
                        })
                    }
                    Row {
                        QuietButton(stringResource(R.string.cancel), onCancel)
                        QuietButton(stringResource(R.string.set_time), { onSet(picker.hour, picker.minute) })
                    }
                }
            }
        }
    }
}

private const val DIAL_NEEDS_DP = 560
