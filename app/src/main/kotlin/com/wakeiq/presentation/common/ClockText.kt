package com.wakeiq.presentation.common

import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Times the way the phone shows them: 12 or 24 hours, in the phone's language. */
data class ClockText(val is24Hour: Boolean, val locale: Locale) {
    /** "6:00", or "18:00" on a 24-hour clock. */
    fun digits(time: LocalTime): String =
        time.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale))

    /** "AM", or nothing on a 24-hour clock. */
    fun half(time: LocalTime): String =
        if (is24Hour) "" else time.format(DateTimeFormatter.ofPattern("a", locale)).uppercase(locale)

    /** "6:00 AM", which never breaks across two lines. */
    fun full(time: LocalTime): String =
        listOf(digits(time), half(time)).filter { it.isNotEmpty() }.joinToString("\u00A0")

    fun full(time: ZonedDateTime): String = full(time.toLocalTime())
}
