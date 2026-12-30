package com.wakeiq.domain.model

/** The settings every alarm shares. They are read when an alarm is armed and when it rings. */
data class RingSettings(
    val gentleStartMinutes: Int = 5,
    val smartWindowMinutes: Int = 30,
    val sensitivity: MotionSensitivity = MotionSensitivity.MEDIUM,
    val snoozeMinutes: Int = 9,
)
