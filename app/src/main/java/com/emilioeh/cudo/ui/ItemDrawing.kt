package com.emilioeh.cudo.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.edit.Handles
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import kotlin.math.ceil
import kotlin.math.max

fun paletteColor(i: Int) = Color(Palette.argb[Palette.index(i)])

/** Text color that reads on a fill of palette color [i]. */
fun inkOn(i: Int) = if (Palette.darkFill(i)) Color.White else Color(0xFF1C1B29)

/**
 * Lays out and draws items. Text is laid out in board units (1 unit is 1 pixel at density 1)
 * and then scaled with the board, so it wraps the same way at every zoom.
 */
class ItemPainter(private val measurer: TextMeasurer) : TextHeight {
    /** On a dark board, black ink is drawn light so text and outlines stay visible. */
    var dark: Boolean = false

    fun ink(i: Int): Color =
        if (dark && Palette.index(i) == Palette.BLACK) Color(0xFFECEAF4) else paletteColor(i)

    /** A faint edge so a black fill doesn't vanish into a dark board. */
    private fun DrawScope.darkEdge(item: Item, left: Float, top: Float, radius: Float) {
        if (dark && Palette.index(item.color) == Palette.BLACK) {
            drawRoundRect(
                Color(0x33FFFFFF),
                topLeft = Offset(left, top),
                size = Size(item.w, item.h),
                cornerRadius = CornerRadius(radius),
                style = Stroke(1.5f),
            )
        }
    }
    private val unit = Density(1f, 1f)
    private val fitCache = object : LinkedHashMap<StickyKey, Float>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<StickyKey, Float>?) = size > 200
    }

    private data class StickyKey(val text: String, val w: Float, val h: Float)

    fun textStyle(kind: ItemKind, fontSize: Float, color: Color) = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = if (kind == ItemKind.Sticky) FontWeight.Medium else FontWeight.Normal,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.25f).sp,
        color = color,
        textAlign = if (kind == ItemKind.Sticky) TextAlign.Center else TextAlign.Start,
    )

    private fun layout(text: String, kind: ItemKind, fontSize: Float, width: Float, color: Color): TextLayoutResult =
        measurer.measure(
            text = text,
            style = textStyle(kind, fontSize, color),
            constraints = Constraints(maxWidth = max(1, width.toInt())),
            density = unit,
        )

    override fun of(text: String, fontSize: Float, width: Float): Float =
        ceil(layout(text, ItemKind.Text, fontSize, width, Color.Black).size.height.toFloat())

    /** The biggest font, up to the usual sticky size, that fits the sticky's text inside it. */
    fun stickyFont(item: Item): Float {
        val key = StickyKey(item.text, item.w, item.h)
        fitCache[key]?.let { return it }
        val pad = Defaults.STICKY_PADDING
        val innerW = item.w - 2 * pad
        val innerH = item.h - 2 * pad
        var size = Defaults.STICKY_TEXT * (item.w / Defaults.STICKY_SIZE).coerceIn(0.6f, 3f)
        while (size > Defaults.MIN_TEXT) {
            val l = layout(item.text.ifEmpty { " " }, ItemKind.Sticky, size, innerW, Color.Black)
            if (l.size.height <= innerH && !l.didOverflowWidth) break
            size -= 1f
        }
        fitCache[key] = size
        return size
    }

    fun DrawScope.drawItem(item: Item, showText: Boolean = true) {
        val left = item.x - item.w / 2
        val top = item.y - item.h / 2
        rotate(item.rotation, pivot = Offset(item.x, item.y)) {
            when (item.kind) {
                ItemKind.Sticky -> {
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.10f),
                        topLeft = Offset(left + 1f, top + 4f),
                        size = Size(item.w, item.h),
                        cornerRadius = CornerRadius(4f),
                    )
                    drawRoundRect(
                        paletteColor(item.color),
                        topLeft = Offset(left, top),
                        size = Size(item.w, item.h),
                        cornerRadius = CornerRadius(4f),
                    )
                    darkEdge(item, left, top, 4f)
                    if (item.color == Palette.WHITE) {
                        drawRoundRect(
                            Color(0x221C1B29),
                            topLeft = Offset(left, top),
                            size = Size(item.w, item.h),
                            cornerRadius = CornerRadius(4f),
                            style = Stroke(1f),
                        )
                    }
                    if (showText && item.text.isNotEmpty()) {
                        val pad = Defaults.STICKY_PADDING
                        val l = layout(item.text, ItemKind.Sticky, stickyFont(item), item.w - 2 * pad, inkOn(item.color))
                        drawText(
                            l,
                            topLeft = Offset(left + pad, item.y - l.size.height / 2f),
                        )
                    }
                }
                ItemKind.Box -> {
                    if (item.filled) {
                        drawRoundRect(
                            paletteColor(item.color),
                            topLeft = Offset(left, top),
                            size = Size(item.w, item.h),
                            cornerRadius = CornerRadius(3f),
                        )
                        darkEdge(item, left, top, 3f)
                    } else {
                        val s = Defaults.BOX_STROKE
                        drawRoundRect(
                            ink(item.color),
                            topLeft = Offset(left + s / 2, top + s / 2),
                            size = Size(max(0f, item.w - s), max(0f, item.h - s)),
                            cornerRadius = CornerRadius(5f),
                            style = Stroke(s),
                        )
                    }
                }
                ItemKind.Text -> if (showText && item.text.isNotEmpty()) {
                    val l = layout(item.text, ItemKind.Text, item.fontSize, item.w, ink(item.color))
                    drawText(l, topLeft = Offset(left, top))
                }
            }
        }
    }

    /** Draws the items as seen through [camera] on a canvas with the given pixel [density]. */
    fun DrawScope.drawBoard(items: List<Item>, camera: Camera, density: Float, hideTextOf: String? = null) {
        val s = camera.zoom * density
        withTransform({
            translate(size.width / 2f, size.height / 2f)
            scale(s, s, pivot = Offset.Zero)
            translate(-camera.centerX, -camera.centerY)
        }) {
            for (item in items) drawItem(item, showText = item.id != hideTextOf)
        }
    }
}

private val SelectionColor = Color(0xFF5B4BFF)

/** The outline and handles around the selected item, drawn in screen pixels. */
fun DrawScope.drawSelection(item: Item, corners: List<Pair<Float, Float>>, handles: Handles?) {
    val outline = Path().apply {
        moveTo(corners[0].first, corners[0].second)
        for (i in 1..3) lineTo(corners[i].first, corners[i].second)
        close()
    }
    if (item.locked) {
        drawPath(
            outline,
            Color(0xFF8A879A),
            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
        )
        return
    }
    drawPath(outline, SelectionColor, style = Stroke(1.5.dp.toPx()))
    if (handles == null) return
    val (tx, ty) = handles.topMiddle
    val (rx, ry) = handles.rotate
    drawLine(SelectionColor, Offset(tx, ty), Offset(rx, ry), strokeWidth = 1.5.dp.toPx())
    val r = 7.dp.toPx()
    for ((x, y) in handles.corners + listOf(handles.rotate)) {
        drawCircle(Color.White, r, Offset(x, y))
        drawCircle(SelectionColor, r, Offset(x, y), style = Stroke(2.dp.toPx()))
    }
}
