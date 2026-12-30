package com.wakeiq.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Colors that Material has no name for. */
@Immutable
data class WakeIQColors(val notice: NoticeColors, val done: Color, val tints: List<Tint>)

private val LocalWakeIQColors = staticCompositionLocalOf { WakeIQColors(LightNotice, LightDone, LightTints) }

object WakeIQTheme {
    val colors: WakeIQColors
        @Composable get() = LocalWakeIQColors.current
}

@Composable
fun WakeIQTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    val own = if (darkTheme) {
        WakeIQColors(DarkNotice, DarkDone, DarkTints)
    } else {
        WakeIQColors(LightNotice, LightDone, LightTints)
    }
    CompositionLocalProvider(LocalWakeIQColors provides own) {
        MaterialTheme(colorScheme = colorScheme, typography = AlarmTypography, content = content)
    }
}
