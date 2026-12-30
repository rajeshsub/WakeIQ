package com.wakeiq.presentation.home

import com.wakeiq.data.phone.PhonePermission
import com.wakeiq.domain.model.Alarm

@Suppress("LongParameterList") // One for each thing the screen can do.
class HomeActions(
    val add: () -> Unit = {},
    val open: (Long) -> Unit = {},
    val turn: (Alarm, Boolean) -> Unit = { _, _ -> },
    val stopSnooze: (Alarm) -> Unit = {},
    val delete: (Long) -> Unit = {},
    val undoDelete: () -> Unit = {},
    val forgetDeleted: (Alarm) -> Unit = {},
    val allow: (PhonePermission) -> Unit = {},
    val chooseSound: (Long) -> Unit = {},
    val openSettings: () -> Unit = {},
    val update: () -> Unit = {},
)
