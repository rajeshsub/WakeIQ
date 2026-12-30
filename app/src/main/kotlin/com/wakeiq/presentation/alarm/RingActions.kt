package com.wakeiq.presentation.alarm

class RingActions(
    val snooze: () -> Unit = {},
    val stop: () -> Unit = {},
    val stopSnooze: (Long) -> Unit = {},
    val ringAgainLater: () -> Unit = {},
    val done: () -> Unit = {},
)
