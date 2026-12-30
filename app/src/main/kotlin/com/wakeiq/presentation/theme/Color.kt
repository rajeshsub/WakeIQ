package com.wakeiq.presentation.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Dawn colors, for phones whose wallpaper cannot lend its own (Android 11 and older).
internal val LightColors = lightColorScheme(
    primary = Color(0xFF87501F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCC1),
    onPrimaryContainer = Color(0xFF4A2600),
    secondaryContainer = Color(0xFFFFDCC1),
    onSecondaryContainer = Color(0xFF4A2600),
    background = Color(0xFFFFF8F4),
    onBackground = Color(0xFF231810),
    surface = Color(0xFFFFF8F4),
    onSurface = Color(0xFF231810),
    onSurfaceVariant = Color(0xFF65523F),
    surfaceContainer = Color(0xFFF7E9DF),
    surfaceContainerHigh = Color(0xFFF7E9DF),
    surfaceContainerHighest = Color(0xFFF7E9DF),
    outline = Color(0xFF84705F),
    outlineVariant = Color(0xFFDCC8BA),
    error = Color(0xFFA3262F),
    inverseSurface = Color(0xFF231810),
    inverseOnSurface = Color(0xFFFFF8F4),
    inversePrimary = Color(0xFFF3BB91),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFF3BB91),
    onPrimary = Color(0xFF4A2600),
    primaryContainer = Color(0xFF66401F),
    onPrimaryContainer = Color(0xFFFFE4D0),
    secondaryContainer = Color(0xFF66401F),
    onSecondaryContainer = Color(0xFFFFE4D0),
    background = Color(0xFF130D09),
    onBackground = Color(0xFFF5E9E1),
    surface = Color(0xFF130D09),
    onSurface = Color(0xFFF5E9E1),
    onSurfaceVariant = Color(0xFFCBB7A9),
    surfaceContainer = Color(0xFF2A1F18),
    surfaceContainerHigh = Color(0xFF2A1F18),
    surfaceContainerHighest = Color(0xFF2A1F18),
    outline = Color(0xFF9C8676),
    outlineVariant = Color(0xFF43342A),
    error = Color(0xFFFFB4AB),
    inverseSurface = Color(0xFFF5E9E1),
    inverseOnSurface = Color(0xFF130D09),
    inversePrimary = Color(0xFF87501F),
)

/** The two colors of a tinted surface. Every pair here has at least 7:1 between text and ground. */
data class Tint(val background: Color, val content: Color)

/** What needs the user carries this gold, in the list and in Settings. */
data class NoticeColors(val background: Color, val content: Color, val button: Color, val onButton: Color)

internal val LightNotice = NoticeColors(Color(0xFFFFE9B0), Color(0xFF4A3500), Color(0xFF6B4E00), Color(0xFFFFFFFF))
internal val DarkNotice = NoticeColors(Color(0xFF4A3705), Color(0xFFFFE8AE), Color(0xFFF5CE6B), Color(0xFF3B2A00))

internal val LightDone = Color(0xFF2C6A3C)
internal val DarkDone = Color(0xFFA2D8A8)

internal val LightTints = listOf(
    Tint(Color(0xFFFEF0C4), Color(0xFF7A350B)),
    Tint(Color(0xFFFFE3E6), Color(0xFF8E1034)),
    Tint(Color(0xFFD5F6E5), Color(0xFF06503B)),
    Tint(Color(0xFFDDF0FD), Color(0xFF074A6E)),
    Tint(Color(0xFFEAE5FE), Color(0xFF4C1D95)),
)
internal val DarkTints = listOf(
    Tint(Color(0xFF43300A), Color(0xFFFDE08A)),
    Tint(Color(0xFF4A1826), Color(0xFFFFD0D8)),
    Tint(Color(0xFF103B2C), Color(0xFFB4F1D5)),
    Tint(Color(0xFF0F374F), Color(0xFFC2E8FD)),
    Tint(Color(0xFF33245F), Color(0xFFE0DAFF)),
)
