package com.wakeiq.presentation.edit

import java.time.DayOfWeek

/** What the form can do. Leaving, saving and deleting go through the list beside or behind it. */
@Suppress("LongParameterList") // One for each thing the screen can do.
class EditActions(
    val leave: () -> Unit = {},
    val close: () -> Unit = {},
    val show: (EditStep) -> Unit = {},
    val setTime: (Int, Int) -> Unit = { _, _ -> },
    val toggleDay: (DayOfWeek) -> Unit = {},
    val toggleEveryDay: () -> Unit = {},
    val setName: (String) -> Unit = {},
    val setColor: (Int) -> Unit = {},
    val setSmartWake: (Boolean) -> Unit = {},
    val save: () -> Unit = {},
    val delete: () -> Unit = {},
    val sounds: SoundActions = SoundActions(),
)
