package com.wakeiq.presentation.common

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.wakeiq.R
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** How near a day is, which decides how it is named. */
enum class DayDistance {
    TODAY,
    TOMORROW,
    THIS_WEEK,
    LATER,
    ;

    companion object {
        private const val WEEK = 7

        fun of(day: LocalDate, today: LocalDate): DayDistance = when (ChronoUnit.DAYS.between(today, day)) {
            0L -> TODAY
            1L -> TOMORROW
            in 2 until WEEK -> THIS_WEEK
            else -> LATER
        }
    }
}

/** The time left as someone would say it. The minute that has begun does not count any more. */
data class TimeLeft(val days: Int, val hours: Int, val minutes: Int) {
    companion object {
        fun between(now: ZonedDateTime, target: ZonedDateTime): TimeLeft {
            val left = Duration.between(now.truncatedTo(ChronoUnit.MINUTES), target).coerceAtLeast(Duration.ZERO)
            return TimeLeft(left.toDays().toInt(), left.toHoursPart(), left.toMinutesPart())
        }

        private fun Duration.toHoursPart(): Int = (toHours() % Duration.ofDays(1).toHours()).toInt()

        private fun Duration.toMinutesPart(): Int = (toMinutes() % Duration.ofHours(1).toMinutes()).toInt()
    }
}

val WEEKDAYS: Set<DayOfWeek> = DayOfWeek.entries.filter { it <= DayOfWeek.FRIDAY }.toSet()
val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

@Composable
fun rememberClockText(): ClockText {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    // WakeIQ speaks English only, so the names of days do too. British and American dates differ.
    val locale = LocalConfiguration.current.locales[0].takeIf { it.language == "en" } ?: Locale.US
    return remember(is24Hour, locale) { ClockText(is24Hour, locale) }
}

/** "tomorrow at 6:00 AM", for the middle or the end of a sentence. */
@Composable
fun dayAndTime(target: ZonedDateTime, now: ZonedDateTime, clock: ClockText): String =
    stringResource(R.string.day_at, dayName(target, now, clock), clock.full(target))

/** "today", "tomorrow", "Saturday" or, a week or more away, "Saturday, January 9". */
@Composable
fun dayName(target: ZonedDateTime, now: ZonedDateTime, clock: ClockText): String =
    when (DayDistance.of(target.toLocalDate(), now.toLocalDate())) {
        DayDistance.TODAY -> stringResource(R.string.today)
        DayDistance.TOMORROW -> stringResource(R.string.tomorrow)
        DayDistance.THIS_WEEK -> target.dayOfWeek.name(clock, TextStyle.FULL)
        DayDistance.LATER -> {
            val pattern = DateFormat.getBestDateTimePattern(clock.locale, "EEEEMMMMd")
            target.format(DateTimeFormatter.ofPattern(pattern, clock.locale))
        }
    }

/** "8 h 20 min", "50 min" or "2 days 3 h". */
@Composable
fun timeLeft(now: ZonedDateTime, target: ZonedDateTime): String {
    val left = TimeLeft.between(now, target)
    val minutes = stringResource(R.string.minutes, left.minutes)
    val hours = stringResource(R.string.hours, left.hours)
    val parts = when {
        left.days > 0 -> listOf(
            pluralStringResource(R.plurals.days, left.days, left.days),
            hours.takeIf {
                left.hours >
                    0
            },
        )
        left.hours > 0 -> listOf(hours, minutes.takeIf { left.minutes > 0 })
        else -> listOf(minutes)
    }
    return parts.filterNotNull().joinToString(" ")
}

/** "Weekdays", "Once" or "Mon, Wed". After a name the words that are not names of days start small. */
@Composable
fun daysText(days: Set<DayOfWeek>, isAfterName: Boolean = false): String {
    val clock = rememberClockText()
    return when {
        days.isEmpty() -> stringResource(if (isAfterName) R.string.once_after else R.string.once)
        days.size == DayOfWeek.entries.size -> stringResource(
            if (isAfterName) R.string.every_day_after else R.string.every_day,
        )
        days == WEEKDAYS -> stringResource(if (isAfterName) R.string.weekdays_after else R.string.weekdays)
        days == WEEKEND -> stringResource(if (isAfterName) R.string.weekends_after else R.string.weekends)
        else -> days.sorted().joinToString(", ") { it.name(clock, TextStyle.SHORT) }
    }
}

fun DayOfWeek.name(clock: ClockText, style: TextStyle): String = getDisplayName(style, clock.locale)
