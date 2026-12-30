package com.wakeiq.presentation.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** WakeIQ's own line icons, all drawn on a 24 by 24 grid with a 2 wide round pen. */
object Glyphs {
    val Settings =
        glyph("M4 7h9M17 7h3M4 17h3M11 17h9M13 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0M7 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0")
    val Plus = glyph("M12 5v14M5 12h14")
    val Minus = glyph("M5 12h14")
    val Close = glyph("M6 6l12 12M18 6L6 18")
    val Back = glyph("M20 12H5M11 6l-6 6 6 6", mirrored = true)
    val Next = glyph("M9 5l7 7-7 7", mirrored = true)
    val Check = glyph("M5 12.5l4.5 4.5L19 7.5")
    val Bin = glyph("M5 7h14M10 7V4.5h4V7M7 7l1 13h8l1-13")
    val Stop = glyph("M8 6.5h8a1.5 1.5 0 0 1 1.5 1.5v8a1.5 1.5 0 0 1-1.5 1.5H8a1.5 1.5 0 0 1-1.5-1.5V8z")
    val File = glyph("M6 3.5h8l4 4v13H6zM14 3.5v4h4")
    val NeedsYou = glyph("M12 3.5l7.5 7.5-7.5 9.5-7.5-9.5zM12 8.5v4M12 15.200v.3")
    val Snooze = glyph("M5 8h6l-6 8h6M14 5h5l-5 6h5")

    private const val GRID = 24f
    private const val PEN = 2f

    private fun glyph(path: String, mirrored: Boolean = false): ImageVector = ImageVector.Builder(
        defaultWidth = GRID.dp,
        defaultHeight = GRID.dp,
        viewportWidth = GRID,
        viewportHeight = GRID,
        autoMirror = mirrored,
    ).addPath(
        pathData = addPathNodes(path),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = PEN,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
