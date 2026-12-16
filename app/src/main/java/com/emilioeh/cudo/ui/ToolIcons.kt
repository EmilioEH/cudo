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
}
