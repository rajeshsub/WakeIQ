package com.wakeiq.presentation.settings

import com.wakeiq.domain.model.MotionSensitivity

@Suppress("LongParameterList") // One for each thing the screen can do.
class SettingsActions(
    val back: () -> Unit = {},
    val setGentleStart: (Int) -> Unit = {},
    val setSmartWake: (Int) -> Unit = {},
    val setSensitivity: (MotionSensitivity) -> Unit = {},
    val setSnooze: (Int) -> Unit = {},
    val setWarmScreen: (Boolean) -> Unit = {},
    val openPermissions: () -> Unit = {},
    val setUpdatesByThemselves: (Boolean) -> Unit = {},
    val update: () -> Unit = {},
    val openAbout: () -> Unit = {},
    val openPrivacy: () -> Unit = {},
)
