package com.emilioeh.cudo.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Simple line icons for the board tools, drawn on a 24 by 24 grid. */
object ToolIcons {
    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    private fun ImageVector.Builder.line(width: Float = 2f, pathBuilder: PathBuilder.() -> Unit) =
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBuilder,
        )

    private fun ImageVector.Builder.solid(pathBuilder: PathBuilder.() -> Unit) =
        path(fill = SolidColor(Color.Black), pathBuilder = pathBuilder)

    private fun PathBuilder.dot(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx + r, y1 = cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx - r, y1 = cy)
        close()
    }

    val Select = icon("Select") {
        line(width = 1.8f) {
            moveTo(6f, 3.5f); lineTo(18.5f, 12f); lineTo(12.6f, 13.4f); lineTo(9.6f, 19f); close()
        }
        solid { moveTo(6f, 3.5f); lineTo(18.5f, 12f); lineTo(12.6f, 13.4f); lineTo(9.6f, 19f); close() }
    }

    /** A dashed pick box with a pointer: the Select mode. */
    val Marquee = icon("Marquee") {
        line(width = 1.8f) {
            // The dashed box.
            moveTo(3.5f, 3.5f); lineTo(6.5f, 3.5f)
            moveTo(9.5f, 3.5f); lineTo(12.5f, 3.5f)
            moveTo(15.5f, 3.5f); lineTo(17f, 3.5f); lineTo(17f, 5f)
            moveTo(17f, 8f); lineTo(17f, 9.5f)
            moveTo(3.5f, 6.5f); lineTo(3.5f, 9.5f)
            moveTo(3.5f, 12.5f); lineTo(3.5f, 15.5f); lineTo(5f, 15.5f)
            moveTo(8f, 15.5f); lineTo(9.5f, 15.5f)
        }
        solid { moveTo(11.5f, 11f); lineTo(21f, 15f); lineTo(16.8f, 16.4f); lineTo(15f, 20.5f); close() }
    }

    /** An open hand: the Pan mode, which only moves the board. */
    val Hand = icon("Hand") {
        line(width = 1.8f) {
            moveTo(8f, 13.5f); lineTo(8f, 5.5f)
            moveTo(11f, 11f); lineTo(11f, 4f)
            moveTo(14f, 11f); lineTo(14f, 4.5f)
            moveTo(17f, 11.5f); lineTo(17f, 7f)
            moveTo(17f, 11.5f); lineTo(17f, 15f)
            quadTo(17f, 21f, 11.5f, 21f); lineTo(10.5f, 21f)
            quadTo(8.2f, 21f, 6.8f, 18.8f); lineTo(4.6f, 15.3f)
            quadTo(4f, 14.2f, 5.1f, 13.6f); quadTo(6.2f, 13.1f, 7f, 14.1f); lineTo(8f, 15.5f)
        }
    }

    val Frame = icon("Frame") {
        solid { moveTo(3f, 3f); lineTo(11f, 3f); lineTo(11f, 6.5f); lineTo(3f, 6.5f); close() }
        line { moveTo(3.5f, 8.5f); lineTo(20.5f, 8.5f); lineTo(20.5f, 20.5f); lineTo(3.5f, 20.5f); close() }
    }

    val Sticky = icon("Sticky") {
        line {
            moveTo(4f, 4f); lineTo(20f, 4f); lineTo(20f, 14f); lineTo(14f, 20f); lineTo(4f, 20f); close()
            moveTo(20f, 14f); lineTo(14f, 14f); lineTo(14f, 20f)
        }
    }

    val Text = icon("Text") {
        line(width = 2.2f) {
            moveTo(5f, 6f); lineTo(5f, 4.5f); lineTo(19f, 4.5f); lineTo(19f, 6f)
            moveTo(12f, 4.5f); lineTo(12f, 19.5f)
            moveTo(9f, 19.5f); lineTo(15f, 19.5f)
        }
    }

    val Box = icon("Box") {
        line {
            moveTo(6f, 5f); lineTo(18f, 5f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 20f, y1 = 7f)
            lineTo(20f, 17f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 18f, y1 = 19f)
            lineTo(6f, 19f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 4f, y1 = 17f)
            lineTo(4f, 7f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 6f, y1 = 5f)
            close()
        }
    }

    val Rounded = icon("Rounded") {
        line {
            moveTo(9f, 5f); lineTo(15f, 5f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 20f, y1 = 10f)
            lineTo(20f, 14f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 15f, y1 = 19f)
            lineTo(9f, 19f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 4f, y1 = 14f)
            lineTo(4f, 10f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 9f, y1 = 5f)
            close()
        }
    }

    val Circle = icon("Circle") {
        line {
            moveTo(12f, 4f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 20f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 4f)
            close()
        }
    }

    val Triangle = icon("Triangle") {
        line { moveTo(12f, 4f); lineTo(21f, 20f); lineTo(3f, 20f); close() }
    }

    val Corners = icon("Corners") {
        line { moveTo(5f, 20f); lineTo(5f, 12f); arcTo(7f, 7f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 12f, y1 = 5f); lineTo(20f, 5f) }
    }

    val Diamond = icon("Diamond") {
        line { moveTo(12f, 3f); lineTo(21f, 12f); lineTo(12f, 21f); lineTo(3f, 12f); close() }
    }

    val Arrow = icon("Arrow") {
        line {
            moveTo(5f, 19f); lineTo(19f, 5f)
            moveTo(10.5f, 5f); lineTo(19f, 5f); lineTo(19f, 13.5f)
        }
    }

    val Photo = icon("Photo") {
        line {
            moveTo(3.5f, 5f); lineTo(20.5f, 5f); lineTo(20.5f, 19f); lineTo(3.5f, 19f); close()
            moveTo(3.5f, 16f); lineTo(8.5f, 11f); lineTo(13f, 15.5f); lineTo(15.5f, 13f); lineTo(20.5f, 18f)
        }
        solid { dot(15.5f, 9f, 1.6f) }
    }

    val More = icon("More") {
        solid {
            dot(5.5f, 12f, 1.8f)
            dot(12f, 12f, 1.8f)
            dot(18.5f, 12f, 1.8f)
        }
    }

    /** Two screenshots joined into one tall picture. */
    val Stitch = icon("Stitch") {
        line {
            moveTo(7f, 2.5f); lineTo(17f, 2.5f); lineTo(17f, 21.5f); lineTo(7f, 21.5f); close()
        }
        line(width = 1.6f) {
            moveTo(4f, 12f); lineTo(6f, 12f)
            moveTo(9f, 12f); lineTo(11f, 12f)
            moveTo(13f, 12f); lineTo(15f, 12f)
            moveTo(18f, 12f); lineTo(20f, 12f)
        }
    }

    /** Two screenshots stacked, for stitching down. */
    val StitchDown = icon("StitchDown") {
        line {
            moveTo(7f, 2.5f); lineTo(17f, 2.5f); lineTo(17f, 11f); lineTo(7f, 11f); close()
            moveTo(7f, 13f); lineTo(17f, 13f); lineTo(17f, 21.5f); lineTo(7f, 21.5f); close()
        }
    }

    /** Two screenshots side by side, for stitching across. */
    val StitchAcross = icon("StitchAcross") {
        line {
            moveTo(2.5f, 7f); lineTo(11f, 7f); lineTo(11f, 17f); lineTo(2.5f, 17f); close()
            moveTo(13f, 7f); lineTo(21.5f, 7f); lineTo(21.5f, 17f); lineTo(13f, 17f); close()
        }
    }

    /** A turning arrow, for turning a screenshot a quarter. */
    val Angle = icon("Angle") {
        line {
            moveTo(5f, 19f); lineTo(19f, 19f)
            moveTo(5f, 19f); lineTo(15f, 6f)
            moveTo(11f, 19f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 8.7f, y1 = 14.3f)
        }
    }
    val Turn = icon("Turn") {
        line {
            moveTo(19f, 12f)
            arcTo(7f, 7f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 5f)
            moveTo(12f, 5f); lineTo(15.5f, 2.5f)
            moveTo(12f, 5f); lineTo(15.5f, 7.5f)
        }
    }

    /** Two shapes held together in one box. */
    val Group = icon("Group") {
        line {
            moveTo(3.5f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 20.5f); lineTo(3.5f, 20.5f); close()
        }
        solid {
            moveTo(7f, 7f); lineTo(12f, 7f); lineTo(12f, 12f); lineTo(7f, 12f); close()
            moveTo(13f, 12.5f); lineTo(17f, 17f); lineTo(13f, 17f); close()
        }
    }

    /** The same two shapes, with the box around them broken. */
    val Ungroup = icon("Ungroup") {
        line {
            moveTo(3.5f, 8f); lineTo(3.5f, 3.5f); lineTo(8f, 3.5f)
            moveTo(16f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 8f)
            moveTo(20.5f, 16f); lineTo(20.5f, 20.5f); lineTo(16f, 20.5f)
            moveTo(8f, 20.5f); lineTo(3.5f, 20.5f); lineTo(3.5f, 16f)
        }
        solid {
            moveTo(7f, 7f); lineTo(11f, 7f); lineTo(11f, 11f); lineTo(7f, 11f); close()
            moveTo(13f, 13f); lineTo(17f, 17f); lineTo(13f, 17f); close()
        }
    }

    /** Photos in a grid. */
    val Collage = icon("Collage") {
        line {
            moveTo(3.5f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 20.5f); lineTo(3.5f, 20.5f); close()
            moveTo(11f, 3.5f); lineTo(11f, 20.5f)
            moveTo(11f, 12.5f); lineTo(20.5f, 12.5f)
        }
    }

    val Undo = icon("Undo") {
        line {
            moveTo(9f, 13.5f); lineTo(4.5f, 9f); lineTo(9f, 4.5f)
            moveTo(4.5f, 9f); lineTo(14.5f, 9f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 14.5f, y1 = 19f)
            lineTo(11f, 19f)
        }
    }

    val Redo = icon("Redo") {
        line {
            moveTo(15f, 13.5f); lineTo(19.5f, 9f); lineTo(15f, 4.5f)
            moveTo(19.5f, 9f); lineTo(9.5f, 9f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 9.5f, y1 = 19f)
            lineTo(13f, 19f)
        }
    }

    /** A horseshoe magnet: snapping on. */
    val Magnet = icon("Magnet") {
        line {
            moveTo(5f, 4f); lineTo(5f, 12f)
            arcTo(7f, 7f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 19f, y1 = 12f)
            lineTo(19f, 4f); lineTo(15f, 4f); lineTo(15f, 12f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 9f, y1 = 12f)
            lineTo(9f, 4f); close()
            moveTo(5f, 8f); lineTo(9f, 8f)
            moveTo(15f, 8f); lineTo(19f, 8f)
        }
    }

    /** The magnet struck through: snapping off. */
    val MagnetOff = icon("MagnetOff") {
        line {
            moveTo(5f, 4f); lineTo(5f, 12f)
            arcTo(7f, 7f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 19f, y1 = 12f)
            lineTo(19f, 4f); lineTo(15f, 4f); lineTo(15f, 12f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 9f, y1 = 12f)
            lineTo(9f, 4f); close()
            moveTo(5f, 8f); lineTo(9f, 8f)
            moveTo(15f, 8f); lineTo(19f, 8f)
            moveTo(3f, 3f); lineTo(21f, 21f)
        }
    }

    val Minus = icon("Minus") { line { moveTo(6f, 12f); lineTo(18f, 12f) } }

    val Plus = icon("Plus") {
        line {
            moveTo(6f, 12f); lineTo(18f, 12f)
            moveTo(12f, 6f); lineTo(12f, 18f)
        }
    }

    val Copy = icon("Copy") {
        line {
            moveTo(8.5f, 8.5f); lineTo(19.5f, 8.5f); lineTo(19.5f, 19.5f); lineTo(8.5f, 19.5f); close()
            moveTo(15.5f, 8.5f); lineTo(15.5f, 4.5f); lineTo(4.5f, 4.5f); lineTo(4.5f, 15.5f); lineTo(8.5f, 15.5f)
        }
    }

    val Front = icon("Front") {
        line { moveTo(4f, 9f); lineTo(4f, 20f); lineTo(15f, 20f) }
        solid { moveTo(8f, 4f); lineTo(20f, 4f); lineTo(20f, 16f); lineTo(8f, 16f); close() }
    }

    val Back = icon("Back") {
        line { moveTo(8.5f, 4f); lineTo(20f, 4f); lineTo(20f, 15.5f); lineTo(8.5f, 15.5f); close() }
        solid { moveTo(4f, 9f); lineTo(14f, 9f); lineTo(14f, 20f); lineTo(4f, 20f); close() }
    }

    val Unlock = icon("Unlock") {
        line {
            moveTo(5f, 11f); lineTo(19f, 11f); lineTo(19f, 20f); lineTo(5f, 20f); close()
            moveTo(8f, 11f); lineTo(8f, 7.5f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 15.6f, y1 = 5.8f)
        }
    }

    val Outline = icon("Outline") {
        line(width = 2.4f) { moveTo(4.5f, 6f); lineTo(19.5f, 6f); lineTo(19.5f, 18f); lineTo(4.5f, 18f); close() }
    }

    val Filled = icon("Filled") {
        solid { moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 18.5f); lineTo(4f, 18.5f); close() }
    }

    val Style = icon("Style") {
        line {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 17f); lineTo(20f, 17f)
        }
        solid { dot(9f, 7f, 2.6f); dot(15.5f, 12f, 2.6f); dot(7.5f, 17f, 2.6f) }
    }

    val AlignLeft = icon("AlignLeft") {
        line { moveTo(4f, 6f); lineTo(20f, 6f); moveTo(4f, 10f); lineTo(14f, 10f); moveTo(4f, 14f); lineTo(20f, 14f); moveTo(4f, 18f); lineTo(14f, 18f) }
    }

    val AlignCenter = icon("AlignCenter") {
        line { moveTo(4f, 6f); lineTo(20f, 6f); moveTo(7f, 10f); lineTo(17f, 10f); moveTo(4f, 14f); lineTo(20f, 14f); moveTo(7f, 18f); lineTo(17f, 18f) }
    }

    val AlignRight = icon("AlignRight") {
        line { moveTo(4f, 6f); lineTo(20f, 6f); moveTo(10f, 10f); lineTo(20f, 10f); moveTo(4f, 14f); lineTo(20f, 14f); moveTo(10f, 18f); lineTo(20f, 18f) }
    }

    val Crop = icon("Crop") {
        line {
            moveTo(6.5f, 2.5f); lineTo(6.5f, 17.5f); lineTo(21.5f, 17.5f)
            moveTo(2.5f, 6.5f); lineTo(17.5f, 6.5f); lineTo(17.5f, 21.5f)
        }
    }

    private fun PathBuilder.rect(l: Float, t: Float, r: Float, b: Float) {
        moveTo(l, t); lineTo(r, t); lineTo(r, b); lineTo(l, b); close()
    }

    /** Stacked layers, for the Arrange menu. */
    val Arrange = icon("Arrange") {
        solid { moveTo(12f, 3f); lineTo(21f, 8f); lineTo(12f, 13f); lineTo(3f, 8f); close() }
        line { moveTo(3.5f, 12.5f); lineTo(12f, 17f); lineTo(20.5f, 12.5f); moveTo(3.5f, 16.5f); lineTo(12f, 21f); lineTo(20.5f, 16.5f) }
    }

    // ---- arranging: three straight tiles with one still tilted, then a small picture of each layout

    private fun PathBuilder.tile(x: Float, y: Float, w: Float, h: Float, r: Float = 1.4f) {
        moveTo(x + r, y); lineTo(x + w - r, y); quadTo(x + w, y, x + w, y + r)
        lineTo(x + w, y + h - r); quadTo(x + w, y + h, x + w - r, y + h)
        lineTo(x + r, y + h); quadTo(x, y + h, x, y + h - r)
        lineTo(x, y + r); quadTo(x, y, x + r, y); close()
    }

    val Tidy = icon("Tidy") {
        line(1.9f) {
            tile(3.5f, 3.5f, 7.3f, 7.3f); tile(3.5f, 13.2f, 7.3f, 7.3f); tile(13.2f, 13.2f, 7.3f, 7.3f)
            moveTo(17.3f, 1.6f); lineTo(22.4f, 6.7f); lineTo(17.3f, 11.8f); lineTo(12.2f, 6.7f); close()
        }
    }
    val LayGrid = icon("LayGrid") {
        line(1.8f) { for (x in listOf(3f, 9.7f, 16.4f)) for (y in listOf(6.2f, 13.2f)) tile(x, y, 4.6f, 4.6f, 1f) }
    }
    val LayRow = icon("LayRow") { line(1.8f) { for (x in listOf(2.5f, 9.5f, 16.5f)) tile(x, 8.5f, 5f, 7f, 1f) } }
    val LayColumn = icon("LayColumn") { line(1.8f) { for (y in listOf(2.5f, 9.5f, 16.5f)) tile(7.5f, y, 9f, 5f, 1f) } }
    val LayType = icon("LayType") {
        line(1.8f) {
            for (y in listOf(4f, 10f, 16f)) {
                tile(2.8f, y, 4.2f, 4.2f, 1f)
                dot(16f, y + 2.1f, 2.4f)
            }
        }
    }
    val LayFlow = icon("LayFlow") {
        line(1.8f) {
            tile(2.5f, 9.2f, 5.6f, 5.6f, 1f); tile(16f, 3f, 5.5f, 5.5f, 1f); tile(16f, 15.5f, 5.5f, 5.5f, 1f)
            moveTo(8.5f, 12f); lineTo(11.5f, 12f)
            curveTo(13f, 12f, 12.2f, 5.8f, 14f, 5.8f)
            moveTo(11.5f, 12f); curveTo(13f, 12f, 12.2f, 18.2f, 14f, 18.2f)
        }
    }

    val Forward = icon("Forward") { line { moveTo(12f, 20f); lineTo(12f, 7f); moveTo(6.5f, 12.5f); lineTo(12f, 7f); lineTo(17.5f, 12.5f) } }
    val ToFront = icon("ToFront") { line { moveTo(12f, 21f); lineTo(12f, 9f); moveTo(6.5f, 14.5f); lineTo(12f, 9f); lineTo(17.5f, 14.5f); moveTo(5f, 4f); lineTo(19f, 4f) } }
    val Backward = icon("Backward") { line { moveTo(12f, 4f); lineTo(12f, 17f); moveTo(6.5f, 11.5f); lineTo(12f, 17f); lineTo(17.5f, 11.5f) } }
    val ToBack = icon("ToBack") { line { moveTo(12f, 3f); lineTo(12f, 15f); moveTo(6.5f, 9.5f); lineTo(12f, 15f); lineTo(17.5f, 9.5f); moveTo(5f, 20f); lineTo(19f, 20f) } }

    /** The select arrow with a plus, for picking more than one item. */
    val SelectMore = icon("SelectMore") {
        solid { moveTo(4f, 3f); lineTo(14.5f, 10.2f); lineTo(9.6f, 11.4f); lineTo(7.1f, 16f); close() }
        line(width = 2.2f) { moveTo(17f, 13f); lineTo(17f, 21f); moveTo(13f, 17f); lineTo(21f, 17f) }
    }

    val AlignItemsLeft = icon("AlignItemsLeft") { line(1.8f) { moveTo(4f, 3f); lineTo(4f, 21f); rect(7f, 6f, 19f, 10f); rect(7f, 14f, 14f, 18f) } }
    val AlignItemsCenter = icon("AlignItemsCenter") { line(1.8f) { moveTo(12f, 3f); lineTo(12f, 21f); rect(5f, 6f, 19f, 10f); rect(8f, 14f, 16f, 18f) } }
    val AlignItemsRight = icon("AlignItemsRight") { line(1.8f) { moveTo(20f, 3f); lineTo(20f, 21f); rect(5f, 6f, 17f, 10f); rect(10f, 14f, 17f, 18f) } }
    val AlignItemsTop = icon("AlignItemsTop") { line(1.8f) { moveTo(3f, 4f); lineTo(21f, 4f); rect(6f, 7f, 10f, 19f); rect(14f, 7f, 18f, 14f) } }
    val AlignItemsMiddle = icon("AlignItemsMiddle") { line(1.8f) { moveTo(3f, 12f); lineTo(21f, 12f); rect(6f, 5f, 10f, 19f); rect(14f, 8f, 18f, 16f) } }
    val AlignItemsBottom = icon("AlignItemsBottom") { line(1.8f) { moveTo(3f, 20f); lineTo(21f, 20f); rect(6f, 5f, 10f, 17f); rect(14f, 10f, 18f, 17f) } }
    val SpaceAcross = icon("SpaceAcross") { line(1.8f) { moveTo(3.5f, 4f); lineTo(3.5f, 20f); moveTo(20.5f, 4f); lineTo(20.5f, 20f); rect(9f, 7f, 15f, 17f) } }
    val SpaceDown = icon("SpaceDown") { line(1.8f) { moveTo(4f, 3.5f); lineTo(20f, 3.5f); moveTo(4f, 20.5f); lineTo(20f, 20.5f); rect(7f, 9f, 17f, 15f) } }

    /** Arrows four ways, for the Move pointer. */
    val Move = icon("Move") {
        line {
            moveTo(12f, 3f); lineTo(12f, 21f); moveTo(3f, 12f); lineTo(21f, 12f)
            moveTo(9f, 6f); lineTo(12f, 3f); lineTo(15f, 6f)
            moveTo(9f, 18f); lineTo(12f, 21f); lineTo(15f, 18f)
            moveTo(6f, 9f); lineTo(3f, 12f); lineTo(6f, 15f)
            moveTo(18f, 9f); lineTo(21f, 12f); lineTo(18f, 15f)
        }
    }

    /** A plain line, for the line tool. */
    val Line = icon("Line") { line { moveTo(5f, 19f); lineTo(19f, 5f) } }

    /** A line with an arrowhead at the right. */
    val EndsEnd = icon("EndsEnd") { line { moveTo(3f, 12f); lineTo(20f, 12f); moveTo(15f, 7f); lineTo(20f, 12f); lineTo(15f, 17f) } }

    /** A line with an arrowhead at the left. */
    val EndsStart = icon("EndsStart") { line { moveTo(4f, 12f); lineTo(21f, 12f); moveTo(9f, 7f); lineTo(4f, 12f); lineTo(9f, 17f) } }

    /** A line with arrowheads at both ends. */
    val EndsBoth = icon("EndsBoth") {
        line {
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(15f, 7f); lineTo(20f, 12f); lineTo(15f, 17f)
            moveTo(9f, 7f); lineTo(4f, 12f); lineTo(9f, 17f)
        }
    }

    /** A line with no arrowheads. */
    val EndsNone = icon("EndsNone") { line { moveTo(3f, 12f); lineTo(21f, 12f) } }

    /** A straight connector between two dots. */
    val RouteStraight = icon("RouteStraight") {
        line { moveTo(6f, 18f); lineTo(18f, 6f) }
        solid { dot(5f, 19f, 2.2f); dot(19f, 5f, 2.2f) }
    }

    /** A curved connector between two dots. */
    val RouteCurved = icon("RouteCurved") {
        line { moveTo(5f, 18f); curveTo(12f, 18f, 12f, 6f, 19f, 6f) }
        solid { dot(4f, 18f, 2.2f); dot(20f, 6f, 2.2f) }
    }

    /** A connector with square corners between two dots. */
    val RouteAngled = icon("RouteAngled") {
        line { moveTo(5f, 18f); lineTo(12f, 18f); lineTo(12f, 6f); lineTo(19f, 6f) }
        solid { dot(4f, 18f, 2.2f); dot(20f, 6f, 2.2f) }
    }

    /** A tray with an arrow coming out of it, for export. */
    val Export = icon("Export") {
        line {
            moveTo(12f, 15f); lineTo(12f, 3.5f)
            moveTo(7.5f, 8f); lineTo(12f, 3.5f); lineTo(16.5f, 8f)
            moveTo(4.5f, 13f); lineTo(4.5f, 20f); lineTo(19.5f, 20f); lineTo(19.5f, 13f)
        }
    }

    /** A tray with an arrow going into it, for bringing boards back from a backup. */
    val Restore = icon("Restore") {
        line {
            moveTo(12f, 3.5f); lineTo(12f, 15f)
            moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
            moveTo(4.5f, 13f); lineTo(4.5f, 20f); lineTo(19.5f, 20f); lineTo(19.5f, 13f)
        }
    }

    /** An x, for closing the menu. */
    val Close = icon("Close") {
        line { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }
    }

    /** An arrow pointing back, for going up one ring of the menu. */
    val BackArrow = icon("BackArrow") {
        line { moveTo(19f, 12f); lineTo(5f, 12f); moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f) }
    }

    /** An eye, for ways of looking at the board. */
    val Eye = icon("Eye") {
        line {
            moveTo(2.5f, 12f); curveTo(5.5f, 6.5f, 18.5f, 6.5f, 21.5f, 12f)
            curveTo(18.5f, 17.5f, 5.5f, 17.5f, 2.5f, 12f); close()
        }
        solid { dot(12f, 12f, 3f) }
    }

    /** The eye with a line through it: hidden. */
    val EyeOff = icon("EyeOff") {
        line {
            moveTo(2.5f, 12f); curveTo(5.5f, 6.5f, 18.5f, 6.5f, 21.5f, 12f)
            curveTo(18.5f, 17.5f, 5.5f, 17.5f, 2.5f, 12f); close()
        }
        solid { dot(12f, 12f, 3f) }
        line { moveTo(4f, 20f); lineTo(20f, 4f) }
    }

    /** Four squares, for the board itself. */
    val Grid = icon("Grid") {
        line {
            moveTo(4f, 4f); lineTo(10.5f, 4f); lineTo(10.5f, 10.5f); lineTo(4f, 10.5f); close()
            moveTo(13.5f, 4f); lineTo(20f, 4f); lineTo(20f, 10.5f); lineTo(13.5f, 10.5f); close()
            moveTo(4f, 13.5f); lineTo(10.5f, 13.5f); lineTo(10.5f, 20f); lineTo(4f, 20f); close()
            moveTo(13.5f, 13.5f); lineTo(20f, 13.5f); lineTo(20f, 20f); lineTo(13.5f, 20f); close()
        }
    }

    /** Two sheets stacked, for frames and layers. */
    val Layers = icon("Layers") {
        line {
            moveTo(12f, 3.5f); lineTo(21f, 8.5f); lineTo(12f, 13.5f); lineTo(3f, 8.5f); close()
            moveTo(3f, 12.5f); lineTo(12f, 17.5f); lineTo(21f, 12.5f)
            moveTo(3f, 16f); lineTo(12f, 21f); lineTo(21f, 16f)
        }
    }

    /** A small map with the part on screen marked, for the mini map. */
    val Map = icon("Map") {
        line {
            moveTo(3.5f, 5f); lineTo(20.5f, 5f); lineTo(20.5f, 19f); lineTo(3.5f, 19f); close()
        }
        solid { moveTo(11f, 9f); lineTo(17f, 9f); lineTo(17f, 14f); lineTo(11f, 14f); close() }
    }

    /** Four corners pointing out, for fitting the whole board on screen. */
    val FitAll = icon("FitAll") {
        line {
            moveTo(4f, 9f); lineTo(4f, 4f); lineTo(9f, 4f)
            moveTo(15f, 4f); lineTo(20f, 4f); lineTo(20f, 9f)
            moveTo(20f, 15f); lineTo(20f, 20f); lineTo(15f, 20f)
            moveTo(9f, 20f); lineTo(4f, 20f); lineTo(4f, 15f)
        }
    }

    /** A magnifying glass, for zoom. */
    val Zoom = icon("Zoom") {
        line {
            moveTo(4f, 10.5f); curveTo(4f, 2f, 17f, 2f, 17f, 10.5f); curveTo(17f, 19f, 4f, 19f, 4f, 10.5f); close()
            moveTo(15.2f, 15.2f); lineTo(20.5f, 20.5f)
        }
    }

    /** Arrows pointing left and right, for moving the menu to the other side. */
    val Flip = icon("Flip") {
        line {
            moveTo(3.5f, 9f); lineTo(20.5f, 9f); moveTo(16.5f, 5f); lineTo(20.5f, 9f); lineTo(16.5f, 13f)
            moveTo(20.5f, 15f); lineTo(3.5f, 15f); moveTo(7.5f, 11f); lineTo(3.5f, 15f); lineTo(7.5f, 19f)
        }
    }

    /** A pencil, for changing what's picked. */
    val Pencil = icon("Pencil") {
        line {
            moveTo(4f, 20f); lineTo(4.8f, 15.8f); lineTo(15.5f, 5.1f); lineTo(18.9f, 8.5f); lineTo(8.2f, 19.2f); close()
            moveTo(13.3f, 7.3f); lineTo(16.7f, 10.7f)
        }
    }

    /** A pencil drawing a wavy line, for drawing freehand. */
    val Draw = icon("Draw") {
        line {
            moveTo(9f, 15f); lineTo(9.6f, 11.9f); lineTo(17.6f, 3.9f); lineTo(20.1f, 6.4f); lineTo(12.1f, 14.4f); close()
            moveTo(16f, 5.5f); lineTo(18.5f, 8f)
        }
        line(width = 1.8f) {
            moveTo(3f, 20f); curveTo(5f, 17f, 6.5f, 17f, 7.5f, 19f); curveTo(8.5f, 21f, 11f, 20.5f, 13f, 18.5f)
        }
    }

    /** A wavy line on its own, for a pencil stroke in the layers list. */
    val Scribble = icon("Scribble") {
        line {
            moveTo(3.5f, 15f); curveTo(5f, 7f, 8f, 6f, 9.5f, 11f); curveTo(11f, 16f, 13.5f, 17f, 15f, 11f)
            curveTo(16f, 7f, 18.5f, 6.5f, 20.5f, 10f)
        }
    }

    /** An eraser, for rubbing out pencil strokes. */
    val Eraser = icon("Eraser") {
        line {
            moveTo(13.5f, 4.5f); lineTo(20f, 11f); lineTo(11f, 20f); lineTo(7f, 20f); lineTo(3.8f, 16.8f)
            lineTo(3.8f, 14.2f); close()
            moveTo(8.5f, 9.5f); lineTo(15f, 16f)
            moveTo(11f, 20f); lineTo(20.5f, 20f)
        }
    }

    /** A bin, for delete. */
    val Trash = icon("Trash") {
        line {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f)
            moveTo(9f, 6.5f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 6.5f)
            moveTo(6f, 6.5f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 6.5f)
            moveTo(10f, 10f); lineTo(10f, 16.5f); moveTo(14f, 10f); lineTo(14f, 16.5f)
        }
    }

    /** A padlock, for lock. */
    val Lock = icon("Lock") {
        line {
            moveTo(5f, 11f); lineTo(19f, 11f); lineTo(19f, 20.5f); lineTo(5f, 20.5f); close()
            moveTo(8f, 11f); lineTo(8f, 8f); curveTo(8f, 2.5f, 16f, 2.5f, 16f, 8f); lineTo(16f, 11f)
        }
    }

    /** A star in a rounded square, for the icon set. */
    val Icon = icon("Icon") {
        line {
            moveTo(7f, 3.5f); lineTo(17f, 3.5f); curveTo(19f, 3.5f, 20.5f, 5f, 20.5f, 7f); lineTo(20.5f, 17f)
            curveTo(20.5f, 19f, 19f, 20.5f, 17f, 20.5f); lineTo(7f, 20.5f); curveTo(5f, 20.5f, 3.5f, 19f, 3.5f, 17f)
            lineTo(3.5f, 7f); curveTo(3.5f, 5f, 5f, 3.5f, 7f, 3.5f); close()
        }
        line(width = 1.6f) {
            moveTo(12f, 7f); lineTo(13.4f, 10.2f); lineTo(16.8f, 10.5f); lineTo(14.2f, 12.7f); lineTo(15f, 16f)
            lineTo(12f, 14.3f); lineTo(9f, 16f); lineTo(9.8f, 12.7f); lineTo(7.2f, 10.5f); lineTo(10.6f, 10.2f); close()
        }
    }

    /** Letters with a down arrow, for picking a font. */
    val Font = icon("Font") {
        line {
            moveTo(4f, 18f); lineTo(9f, 5f); lineTo(14f, 18f)
            moveTo(6f, 13.5f); lineTo(12f, 13.5f)
            moveTo(15.5f, 13f); lineTo(18f, 15.5f); lineTo(20.5f, 13f)
        }
    }

    val Check = icon("Check") {
        line { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) }
    }

    /** A wide sticky note. */
    val StickyWide = icon("StickyWide") {
        line {
            moveTo(2.5f, 6.5f); lineTo(21.5f, 6.5f); lineTo(21.5f, 14f); lineTo(16f, 18.5f); lineTo(2.5f, 18.5f); close()
            moveTo(21.5f, 14f); lineTo(16f, 14f); lineTo(16f, 18.5f)
        }
    }

    /** A bent line with a dot on each corner, for moving a shape's corners one at a time. */
    val Points = icon("Points") {
        line(width = 1.6f) { moveTo(5f, 18f); lineTo(9f, 6f); lineTo(19f, 9f); lineTo(16f, 18f) }
        solid {
            dot(5f, 18f, 2.2f)
            dot(9f, 6f, 2.2f)
            dot(19f, 9f, 2.2f)
            dot(16f, 18f, 2.2f)
        }
    }

    /** A finger tapping, for Cut out's Tap. */
    val TapFinger = icon("TapFinger") {
        line(width = 1.6f) {
            moveTo(10f, 13.5f); lineTo(10f, 5.5f); curveTo(10f, 4.4f, 11.8f, 4.4f, 11.8f, 5.5f); lineTo(11.8f, 11f)
            lineTo(17f, 12f); curveTo(18.4f, 12.3f, 19.1f, 13.4f, 18.8f, 14.8f); lineTo(18f, 18.5f); curveTo(17.7f, 20f, 16.6f, 21f, 15f, 21f)
            lineTo(12.5f, 21f); curveTo(11.4f, 21f, 10.5f, 20.5f, 9.9f, 19.6f); lineTo(7f, 15.5f); curveTo(6.4f, 14.6f, 7.6f, 13.6f, 8.5f, 14.4f); lineTo(10f, 15.5f)
            moveTo(6.5f, 7.5f); curveTo(6.5f, 4.5f, 8.7f, 2.5f, 10.9f, 2.5f); curveTo(13.1f, 2.5f, 15.3f, 4.5f, 15.3f, 7.5f)
        }
    }

    /** A dashed loop, for Cut out's Circle. */
    val Lasso = icon("Lasso") {
        line(width = 1.8f) {
            for (k in 0 until 8) {
                val a0 = Math.toRadians(k * 45.0 + 8.0)
                val a1 = Math.toRadians(k * 45.0 + 34.0)
                moveTo(12f + 8f * kotlin.math.cos(a0).toFloat(), 12f + 8f * kotlin.math.sin(a0).toFloat())
                lineTo(12f + 8f * kotlin.math.cos(a1).toFloat(), 12f + 8f * kotlin.math.sin(a1).toFloat())
            }
        }
    }

    /** A paint brush, for Cut out's Brush. */
    val Brush = icon("Brush") {
        line(width = 1.6f) {
            moveTo(20f, 4f); lineTo(11f, 13f)
            moveTo(11.5f, 15.5f); curveTo(10.5f, 14.5f, 8.5f, 14.5f, 7.5f, 15.5f); curveTo(6f, 17f, 7f, 18.5f, 4f, 20f)
            curveTo(8f, 20.5f, 10.5f, 19.5f, 11.5f, 18.5f); curveTo(12.5f, 17.5f, 12.5f, 16.5f, 11.5f, 15.5f); close()
        }
    }

    /** A bandage, for Cut out's Bring back. */
    val BringBack = icon("BringBack") {
        line(width = 1.6f) {
            moveTo(4.5f, 14.5f); lineTo(14.5f, 4.5f); curveTo(16f, 3f, 18.2f, 3f, 19.6f, 4.4f); curveTo(21f, 5.8f, 21f, 8f, 19.5f, 9.5f)
            lineTo(9.5f, 19.5f); curveTo(8f, 21f, 5.8f, 21f, 4.4f, 19.6f); curveTo(3f, 18.2f, 3f, 16f, 4.5f, 14.5f); close()
        }
        solid {
            dot(10.6f, 12f, 0.9f); dot(12f, 10.6f, 0.9f); dot(13.4f, 12f, 0.9f); dot(12f, 13.4f, 0.9f)
        }
    }

    /** Scissors, for Cut out: cutting a subject out of its photo. */
    val CutOut = icon("CutOut") {
        line(width = 1.8f) {
            // Two finger rings.
            moveTo(9.5f, 6.5f); curveTo(9.5f, 8.43f, 7.93f, 10f, 6f, 10f); curveTo(4.07f, 10f, 2.5f, 8.43f, 2.5f, 6.5f); curveTo(2.5f, 4.57f, 4.07f, 3f, 6f, 3f); curveTo(7.93f, 3f, 9.5f, 4.57f, 9.5f, 6.5f); close()
            moveTo(9.5f, 17.5f); curveTo(9.5f, 19.43f, 7.93f, 21f, 6f, 21f); curveTo(4.07f, 21f, 2.5f, 19.43f, 2.5f, 17.5f); curveTo(2.5f, 15.57f, 4.07f, 14f, 6f, 14f); curveTo(7.93f, 14f, 9.5f, 15.57f, 9.5f, 17.5f); close()
            // Two blades crossing.
            moveTo(8.6f, 8.8f); lineTo(21f, 18.5f)
            moveTo(8.6f, 15.2f); lineTo(21f, 5.5f)
        }
    }

    /** Three lines, for the board's menu. */
    val Burger = icon("Burger") {
        line(width = 2.2f) {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 17.5f); lineTo(20f, 17.5f)
        }
    }

    /** The closed corner button: three dots along a curve. */
    val ArcDots = icon("ArcDots") {
        solid {
            dot(6f, 16.5f, 2f)
            dot(10.5f, 9.5f, 2f)
            dot(17.5f, 6f, 2f)
        }
    }

    private fun ImageVector.Builder.device(l: Float, t: Float, r: Float, b: Float, bar: Boolean = false) {
        line {
            moveTo(l + 2f, t); lineTo(r - 2f, t); curveTo(r - 0.9f, t, r, t + 0.9f, r, t + 2f); lineTo(r, b - 2f)
            curveTo(r, b - 0.9f, r - 0.9f, b, r - 2f, b); lineTo(l + 2f, b); curveTo(l + 0.9f, b, l, b - 0.9f, l, b - 2f)
            lineTo(l, t + 2f); curveTo(l, t + 0.9f, l + 0.9f, t, l + 2f, t); close()
            if (bar) { moveTo((l + r) / 2f - 1.5f, t + 2f); lineTo((l + r) / 2f + 1.5f, t + 2f) }
        }
    }

    /** The Fold's cover screen: tall and narrow. */
    val DeviceFoldCover = icon("DeviceFoldCover") { device(7.5f, 2.5f, 16.5f, 21.5f) }

    /** The Fold's inner screen: nearly square, with the fold down the middle. */
    val DeviceFoldInner = icon("DeviceFoldInner") {
        device(3.5f, 4f, 20.5f, 20f)
        line(width = 1.2f) { moveTo(12f, 5.5f); lineTo(12f, 18.5f) }
    }

    /** An Android phone. */
    val DevicePhone = icon("DevicePhone") {
        device(6.5f, 2.5f, 17.5f, 21.5f)
        solid { dot(12f, 4.8f, 0.9f) }
    }

    /** An iPhone, with its pill at the top. */
    val DeviceIPhone = icon("DeviceIPhone") { device(6.5f, 2.5f, 17.5f, 21.5f, bar = true) }

    /** A tablet. */
    val DeviceTablet = icon("DeviceTablet") {
        device(4.5f, 2.5f, 19.5f, 21.5f)
        line(width = 1.4f) { moveTo(10.5f, 19f); lineTo(13.5f, 19f) }
    }

    /** A computer screen on a stand. */
    val DeviceComputer = icon("DeviceComputer") {
        device(2.5f, 4f, 21.5f, 16.5f)
        line { moveTo(12f, 16.5f); lineTo(12f, 20f); moveTo(8f, 20.5f); lineTo(16f, 20.5f) }
    }

    /** Fold something small: two marks drawing in toward a corner. */
    val Collapse = icon("Collapse") {
        line {
            moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f)
            moveTo(20f, 10f); lineTo(14f, 10f); lineTo(14f, 4f)
            moveTo(4f, 20f); lineTo(10f, 14f)
            moveTo(20f, 4f); lineTo(14f, 10f)
        }
    }

    /** A small arrow pointing right, for a value that opens more. */
    val ChevronRight = icon("ChevronRight") {
        line { moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f) }
    }
    val Eyedropper = icon("Eyedropper") {
        line {
            // The bulb.
            moveTo(15f, 6.5f)
            arcTo(2.6f, 2.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 20.2f, y1 = 6.5f)
            arcTo(2.6f, 2.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 15f, y1 = 6.5f)
            // The collar.
            moveTo(12.5f, 6.5f); lineTo(17.5f, 11.5f)
            // The glass tube, down to its tip.
            moveTo(14f, 8f); lineTo(5.5f, 16.5f); lineTo(5f, 19f); lineTo(7.5f, 18.5f); lineTo(16f, 10f)
            moveTo(5f, 19f); lineTo(3.5f, 20.5f)
        }
    }
    val ChevronUp = icon("ChevronUp") { line { moveTo(6f, 15f); lineTo(12f, 9f); lineTo(18f, 15f) } }

    val ChevronDown = icon("ChevronDown") {
        line { moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f) }
    }
}
