package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.model.Camera
import kotlin.math.floor

/** Board grid spacing in board units at 100% zoom. */
const val GRID_STEP = 24f

/**
 * The board itself: dot paper you can move around with a finger and zoom with two.
 * Items will be drawn here in the next phase.
 */
@Composable
fun BoardCanvas(camera: MutableState<Camera>, modifier: Modifier = Modifier) {
    val colors = LocalCanvasColors.current
    Canvas(
        modifier
            .clipToBounds()
            .pointerInput(camera) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    // Move first, so the board point under the fingers follows them,
                    // then zoom around where the fingers are now.
                    camera.value = camera.value
                        .panBy(pan.x, pan.y)
                        .zoomAround(zoom, centroid.x, centroid.y, w, h)
                }
            }
            .semantics { contentDescription = "Board" },
    ) {
        drawRect(colors.background)
        drawDots(camera.value, colors.dot)
    }
}

private fun DrawScope.drawDots(cam: Camera, color: Color) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    // Skip every other dot when zoomed out, so the paper never turns into a gray haze.
    val minGap = 16.dp.toPx()
    var step = GRID_STEP
    while (step * cam.zoom < minGap) step *= 2f

    val left = cam.toWorldX(0f, w)
    val right = cam.toWorldX(w, w)
    val top = cam.toWorldY(0f, h)
    val bottom = cam.toWorldY(h, h)
    val startX = floor(left / step) * step
    val startY = floor(top / step) * step

    val points = ArrayList<Offset>(((right - left) / step + 2).toInt() * ((bottom - top) / step + 2).toInt())
    var wx = startX
    while (wx <= right) {
        val sx = cam.toScreenX(wx, w)
        var wy = startY
        while (wy <= bottom) {
            points += Offset(sx, cam.toScreenY(wy, h))
            wy += step
        }
        wx += step
    }
    drawPoints(points, PointMode.Points, color, strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
}
