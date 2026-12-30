package com.wakeiq.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val TABULAR = "tnum"

/** The time on the ringing screen, to be read from the pillow. */
val RingingClock = TextStyle(
    fontWeight = FontWeight.Light,
    fontSize = 88.sp,
    lineHeight = 90.sp,
    letterSpacing = (-2).sp,
    fontFeatureSettings = TABULAR,
)

val AlarmTypography = Typography(
    // The time in Android's time picker, which has no room for more.
    displayLarge = TextStyle(fontSize = 52.sp, lineHeight = 60.sp, fontFeatureSettings = TABULAR),
    // The time of the alarm being edited.
    displayMedium = TextStyle(
        fontSize = 58.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TABULAR,
    ),
    // The time of an alarm in the list.
    displaySmall = TextStyle(
        fontSize = 46.sp,
        lineHeight = 51.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TABULAR,
    ),
    headlineMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 27.sp, lineHeight = 33.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontSize = 14.sp, lineHeight = 18.sp),
)
