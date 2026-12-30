package com.wakeiq.presentation.alarm

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser

/** The ground under the sky. All text sits on it, so its contrast never changes with the light. */
internal val Ground = Color(0xFF1A0E08)

private const val SCENE_WIDTH = 390f
private const val SCENE_HEIGHT = 250f

/** The colors of the scene at one moment of the sunrise. */
private data class Light(
    val at: Float,
    val high: Color,
    val middle: Color,
    val low: Color,
    val glowInner: Color,
    val glowOuter: Color,
    val glow: Float,
    val sun: Color,
    val sunRadius: Float,
    val farHill: Color,
    val nearHill: Color,
)

private val Night = Light(
    at = 0f,
    high = Color(0xFF0B0A1C),
    middle = Color(0xFF22132A),
    low = Color(0xFF5B2A22),
    glowInner = Color(0xFFFF9A3D),
    glowOuter = Color(0xFFD9602A),
    glow = 0.55f,
    sun = Color(0xFFFFB55E),
    sunRadius = 34f,
    farHill = Color(0xFF2A1622),
    nearHill = Color(0xFF190D14),
)
private val Dawn = Night.copy(
    at = 0.2f,
    high = Color(0xFF17132E),
    middle = Color(0xFF4A2238),
    low = Color(0xFFB4532B),
    glow = 0.75f,
    farHill = Color(0xFF4B2130),
    nearHill = Color(0xFF251018),
)
private val Day = Light(
    at = 1f,
    high = Color(0xFF7FB4DA),
    middle = Color(0xFFFFD58A),
    low = Color(0xFFFFB04A),
    glowInner = Color(0xFFFFF3C4),
    glowOuter = Color(0xFFFFE3A0),
    glow = 0.9f,
    sun = Color(0xFFFFF6D6),
    sunRadius = 46f,
    farHill = Color(0xFFC9743A),
    nearHill = Color(0xFF7A3A1D),
)

private data class Star(val x: Float, val y: Float, val radius: Float)

private val Stars = listOf(
    Star(40f, 34f, 1.4f),
    Star(96f, 72f, 1f),
    Star(142f, 26f, 1.1f),
    Star(214f, 58f, 1.5f),
    Star(268f, 24f, 1f),
    Star(318f, 82f, 1.2f),
    Star(356f, 40f, 1.5f),
    Star(62f, 112f, 0.9f),
    Star(300f, 128f, 0.9f),
    Star(180f, 104f, 1f),
)

private fun hill(path: String) = PathParser().parsePathString(path).toPath()

private val FarHill = hill("M-400 206C-100 206 0 206 0 206C60 176 110 184 160 200S290 226 390 178L790 178V250H-400Z")
private val NearHill = hill("M-400 226L0 226C80 204 150 232 220 226S330 206 390 218L790 218V250H-400Z")
private val Meadow = hill("M-400 243L0 243C100 232 250 236 390 241L790 241V250H-400Z")

private fun lightAt(progress: Float): Light {
    val (from, to) = if (progress < Dawn.at) Night to Dawn else Dawn to Day
    val t = ((progress - from.at) / (to.at - from.at)).coerceIn(0f, 1f)
    fun mix(a: Float, b: Float) = a + (b - a) * t
    return Light(
        at = progress,
        high = lerp(from.high, to.high, t),
        middle = lerp(from.middle, to.middle, t),
        low = lerp(from.low, to.low, t),
        glowInner = lerp(from.glowInner, to.glowInner, t),
        glowOuter = lerp(from.glowOuter, to.glowOuter, t),
        glow = mix(from.glow, to.glow),
        sun = lerp(from.sun, to.sun, t),
        sunRadius = mix(from.sunRadius, to.sunRadius),
        farHill = lerp(from.farHill, to.farHill, t),
        nearHill = lerp(from.nearHill, to.nearHill, t),
    )
}

/** A sun that rises with the sound: [progress] 0 is night, 1 is day. */
@Composable
internal fun Sunrise(progress: Float, modifier: Modifier = Modifier) {
    val light = lightAt(progress)
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(0f to light.high, SKY_MIDDLE to light.middle, 1f to light.low))
        // The scene stands on the lower edge. In a tall space the sky goes on above it.
        val scale = maxOf(
            size.width / SCENE_WIDTH,
            size.height / TALLEST_SCENE,
        ).coerceAtMost(size.height / LOWEST_SCENE)
        clipRect {
            withTransform({
                translate((size.width - SCENE_WIDTH * scale) / 2, size.height - SCENE_HEIGHT * scale)
                scale(scale, scale, Offset.Zero)
            }) { drawScene(light, progress) }
        }
    }
}

private fun DrawScope.drawScene(light: Light, progress: Float) {
    val starlight = (STARS_AT_NIGHT - progress * STARS_FADE).coerceAtLeast(0f)
    Stars.forEach { drawCircle(STAR_COLOR, it.radius, Offset(it.x, it.y), alpha = starlight) }
    val sun = Offset(SCENE_WIDTH / 2, SUN_LOWEST - SUN_CLIMB * progress)
    val glow = Brush.radialGradient(
        0f to light.glowInner.copy(alpha = light.glow),
        GLOW_MIDDLE to light.glowOuter.copy(alpha = light.glow / 2),
        1f to light.glowOuter.copy(alpha = 0f),
        center = sun,
        radius = GLOW_RADIUS,
    )
    drawCircle(glow, GLOW_RADIUS, sun)
    drawCircle(light.sun, light.sunRadius, sun)
    drawPath(FarHill, light.farHill)
    drawPath(NearHill, light.nearHill)
    drawPath(Meadow, Ground)
    // Closes the hairline that rounding can leave under the meadow.
    drawRect(Ground, Offset(-SCENE_WIDTH, SCENE_HEIGHT - 1), Size(SCENE_WIDTH * 3, 2f))
}

private const val SKY_MIDDLE = 0.62f
private const val TALLEST_SCENE = 400f
private const val LOWEST_SCENE = 190f
private const val STARS_AT_NIGHT = 0.9f
private const val STARS_FADE = 1.6f
private const val SUN_LOWEST = 208f
private const val SUN_CLIMB = 118f
private const val GLOW_MIDDLE = 0.45f
private const val GLOW_RADIUS = 170f
private val STAR_COLOR = Color(0xFFFFF3DC)
