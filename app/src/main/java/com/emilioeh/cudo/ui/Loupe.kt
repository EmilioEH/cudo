package com.emilioeh.cudo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * A round magnifier that shows what's under the finger while it drags something small or exact,
 * like a corner handle, an arrow end or a crop edge, so the finger doesn't hide it.
 */
object Loupe {
    const val RADIUS_DP = 58f
    const val ZOOM = 2f
    /** Room between the finger and the circle's edge. */
    const val GAP_DP = 44f
    /** On the board, the top bar floats over this much of the screen, so the circle stays below it. */
    const val TOP_ROOM_DP = 96f

    /**
     * Where the circle's center goes for a finger at [fx], [fy] in an area [w] by [h], all in pixels.
     * It sits above the finger. Near the top it moves to the side, left of the finger unless
     * that runs off the edge, since the hand usually comes from the lower right.
     */
    fun place(fx: Float, fy: Float, w: Float, h: Float, density: Float, top: Float = 0f): Offset {
        val r = RADIUS_DP * density
        val away = r + GAP_DP * density
        val margin = 8f * density
        fun clampX(x: Float) = x.coerceIn(r + margin, (w - r - margin).coerceAtLeast(r + margin))
        fun clampY(y: Float) = y.coerceIn(top + r + margin, (h - r - margin).coerceAtLeast(top + r + margin))
        if (fy - away - r >= top + margin) return Offset(clampX(fx), fy - away)
        val left = fx - away
        val x = if (left - r >= margin) left else fx + away
        return Offset(clampX(x), clampY(fy))
    }
}

/**
 * Draws the magnifier: [content] drawn again, [Loupe.ZOOM] times bigger, inside a circle at
 * [center], with [target] (the exact point being moved) under a cross in the middle.
 */
fun DrawScope.drawLoupe(target: Offset, center: Offset, background: Color, content: DrawScope.() -> Unit) {
    val r = Loupe.RADIUS_DP * density
    val circle = Path().apply { addOval(Rect(center, r)) }
    // A soft shadow so the circle lifts off the board.
    drawCircle(Color.Black.copy(alpha = 0.18f), radius = r + 3f * density, center = center + Offset(0f, 2f * density))
    clipPath(circle) {
        drawCircle(background, radius = r, center = center)
        withTransform({
            translate(center.x - target.x * Loupe.ZOOM, center.y - target.y * Loupe.ZOOM)
            scale(Loupe.ZOOM, Loupe.ZOOM, pivot = Offset.Zero)
        }) {
            content()
        }
    }
    drawCircle(Color.White, radius = r, center = center, style = Stroke(3f * density))
    drawCircle(Color(0xFF55536A), radius = r + 1.5f * density, center = center, style = Stroke(1f * density))
    // The cross: dark with a light edge, so it shows on any color.
    val arm = 10f * density
    for ((a, b) in listOf(
        Offset(center.x - arm, center.y) to Offset(center.x + arm, center.y),
        Offset(center.x, center.y - arm) to Offset(center.x, center.y + arm),
    )) {
        drawLine(Color.White, a, b, strokeWidth = 3.5f * density)
        drawLine(Color(0xFF1E1C2B), a, b, strokeWidth = 1.5f * density)
    }
}

/**
 * A small dark label with [text], like a size or an angle, centered at [center]. With the
 * magnifier showing, [below] is its radius, and the label sits just under the circle, or just
 * over it when there's no room under it.
 */
fun DrawScope.drawReadout(measurer: TextMeasurer, text: String, center: Offset, below: Float, top: Float) {
    val layout = measurer.measure(text, TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium))
    val padX = 10f * density
    val padY = 5f * density
    val w = layout.size.width + padX * 2
    val h = layout.size.height + padY * 2
    val gap = 8f * density
    var cy = center.y
    if (below > 0f) {
        cy = center.y + below + gap + h / 2
        if (cy + h / 2 > size.height - gap) cy = center.y - below - gap - h / 2
    }
    cy = cy.coerceIn(top + h / 2 + gap, (size.height - h / 2 - gap).coerceAtLeast(top + h / 2 + gap))
    val cx = center.x.coerceIn(w / 2 + gap, (size.width - w / 2 - gap).coerceAtLeast(w / 2 + gap))
    drawRoundRect(
        Color(0xE61E1C2B),
        topLeft = Offset(cx - w / 2, cy - h / 2),
        size = Size(w, h),
        cornerRadius = CornerRadius(h / 2, h / 2),
    )
    drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f))
}
