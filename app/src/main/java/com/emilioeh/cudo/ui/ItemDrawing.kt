package com.emilioeh.cudo.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.edit.Handles
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.clipAreas
import com.emilioeh.cudo.model.hiddenIds
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.Shape
import androidx.compose.ui.graphics.StrokeJoin
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

fun paletteColor(i: Int) = Color(Palette.argb[Palette.index(i)])

fun argbColor(argb: Long) = Color(argb)

/** The font an item's text is drawn in: its Google font, or one of the phone's own. */
fun fontFamilyOf(item: Item): FontFamily = if (item.fontName.isNotEmpty()) Fonts.family(item.fontName) else fontFamilyOf(item.font)

/** The font family for an index into [com.emilioeh.cudo.model.Look.fonts]. */
fun fontFamilyOf(i: Int): FontFamily = when (i) {
    1 -> FontFamily.Serif
    2 -> FontFamily.Monospace
    3 -> FontFamily.Cursive
    else -> FontFamily.SansSerif
}

private val InkBlack = Palette.argb[Palette.BLACK]

/** How many laid-out texts the painter keeps between frames. */
private const val MAX_LAYOUTS = 800

/** Text smaller than this many screen pixels is skipped while the board is drawn: it would only be a smudge. */
private const val MIN_TEXT_PX = 3f

/** The stroke for a line or border of width [bw] in the item's dash style. */
fun strokeFor(dash: Dash, bw: Float, join: StrokeJoin = StrokeJoin.Miter): Stroke = when (dash) {
    Dash.Solid -> Stroke(bw, join = join)
    Dash.Dashed -> Stroke(bw, join = join, pathEffect = PathEffect.dashPathEffect(floatArrayOf(bw * 3f + 6f, bw * 2f + 5f)))
    // Round caps turn tiny dashes into dots.
    Dash.Dotted -> Stroke(bw, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.01f, bw * 2f + 3f)))
}

/**
 * Lays out and draws items. Text is laid out in board units (1 unit is 1 pixel at density 1)
 * and then scaled with the board, so it wraps the same way at every zoom.
 */
class ItemPainter(private var measurer: TextMeasurer) : TextHeight {
    /** Swaps in a new text cache, for when a downloaded font has arrived. */
    fun useMeasurer(m: TextMeasurer) {
        if (m === measurer) return
        measurer = m
        fitCache.clear()
        layouts.clear()
    }

    /**
     * Keeps laid-out text between frames, so moving around a board with hundreds of notes
     * doesn't lay every note out again on every frame. Off only to measure the difference.
     */
    var cacheText = true

    /**
     * While the board is drawn: skip what's too small to see, like text a few pixels tall when
     * zoomed far out. Exports always draw everything.
     */
    private var thin = false

    /** Turns on skipping what's too small to see; [drawBoard] does this. Off only to measure. */
    var skipTiny = true

    private data class LayoutKey(
        val text: String, val fontSize: Float, val width: Int, val font: Int, val fontName: String,
        val bold: Boolean, val italic: Boolean, val underline: Boolean, val align: Int, val sticky: Boolean, val color: Int,
    )

    private val layouts = object : LinkedHashMap<LayoutKey, TextLayoutResult>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<LayoutKey, TextLayoutResult>?) = size > MAX_LAYOUTS
    }

    /** Pencil strokes' smoothed paths, kept while the stroke stays the same. */
    private val strokePaths = HashMap<String, Pair<Item, Path>>()

    /** On a dark board, black ink is drawn light so text and outlines stay visible. */
    var dark: Boolean = false

    /** Where photos come from. Without one, photos show as gray placeholders. */
    var photos: PhotoSource? = null

    /** Screen pixels per board unit while the board is drawn, so photos load at the size they show. */
    var viewScale = 1f

    /** The color to draw lines and letters of [argb] in. */
    fun ink(argb: Long): Color = if (dark && argb == InkBlack) Color(0xFFECEAF4) else Color(argb)

    /** Letters on a filled note keep their own color; only letters on the bare board are lightened. */
    fun textInk(item: Item): Color = if (item.hasFill) Color(item.inkColor) else ink(item.inkColor)

    private val unit = Density(1f, 1f)
    private val fitCache = object : LinkedHashMap<StickyKey, Float>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<StickyKey, Float>?) = size > 200
    }

    private data class StickyKey(
        val text: String, val w: Float, val h: Float, val font: Int, val bold: Boolean, val italic: Boolean,
        val fontName: String,
    )

    fun textStyle(item: Item, fontSize: Float, color: Color) = TextStyle(
        fontFamily = fontFamilyOf(item),
        fontWeight = when {
            item.bold -> FontWeight.Bold
            item.kind == ItemKind.Sticky -> FontWeight.Medium
            else -> FontWeight.Normal
        },
        fontStyle = if (item.italic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (item.underline) TextDecoration.Underline else TextDecoration.None,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.25f).sp,
        color = color,
        textAlign = when (item.textAlign) {
            1 -> TextAlign.Center
            2 -> TextAlign.End
            else -> TextAlign.Start
        },
    )

    private fun layout(item: Item, text: String, fontSize: Float, width: Float, color: Color): TextLayoutResult {
        if (!cacheText) return measure(item, text, fontSize, width, color)
        val key = LayoutKey(
            text, fontSize, max(1, width.toInt()), item.font, item.fontName, item.bold, item.italic, item.underline,
            item.textAlign, item.kind == ItemKind.Sticky, color.hashCode(),
        )
        return layouts.getOrPut(key) { measure(item, text, fontSize, width, color) }
    }

    private fun measure(item: Item, text: String, fontSize: Float, width: Float, color: Color): TextLayoutResult =
        measurer.measure(
            text = text,
            style = textStyle(item, fontSize, color),
            // The full width, so Left, Center and Right line the text up inside the box.
            constraints = Constraints.fixedWidth(max(1, width.toInt())),
            density = unit,
        )

    override fun of(item: Item): Float =
        ceil(layout(item, item.text, item.fontSize, item.w, Color.Black).size.height.toFloat())

    /** The sticky's font size: its own size, or the biggest that fits its text inside it. */
    fun stickyFont(item: Item): Float {
        if (!item.autoFit) return item.fontSize
        val key = StickyKey(item.text, item.w, item.h, item.font, item.bold, item.italic, item.fontName)
        fitCache[key]?.let { return it }
        val pad = Defaults.STICKY_PADDING
        val innerW = item.w - 2 * pad
        val innerH = item.h - 2 * pad
        var size = Defaults.STICKY_TEXT * (item.w / Defaults.STICKY_SIZE).coerceIn(0.6f, 3f)
        while (size > Defaults.MIN_TEXT) {
            val l = layout(item, item.text.ifEmpty { " " }, size, innerW, Color.Black)
            if (l.size.height <= innerH && !l.didOverflowWidth) break
            size -= 1f
        }
        fitCache[key] = size
        return size
    }

    /** A circle or diamond filling the item's box, pulled in by [inset] on every side. */
    private fun shapePath(item: Item, left: Float, top: Float, inset: Float): Path = Path().apply {
        if (item.customPoly) {
            // Moved or one-by-one rounded corners: the corners as they are, pulled in toward the middle.
            val cx = left + item.w / 2
            val cy = top + item.h / 2
            val sx = max(0f, item.w - 2 * inset)
            val sy = max(0f, item.h - 2 * inset)
            roundedPolygon(item.polygon().map { (u, v) -> Offset(cx + u * sx, cy + v * sy) }, item.polygonRounds())
            return@apply
        }
        val l = left + inset
        val t = top + inset
        val r = left + item.w - inset
        val b = top + item.h - inset
        if (item.shape == Shape.Circle) {
            addOval(androidx.compose.ui.geometry.Rect(l, t, max(l, r), max(t, b)))
        } else if (item.shape == Shape.Triangle) {
            // Pulled in from the slanted sides as well, so a thick border stays inside the box.
            val cx = (left + left + item.w) / 2
            val a = item.w / 2
            val side = hypot(a, item.h)
            val topY = top + inset * side / a
            val baseY = top + item.h - inset
            val halfBase = max(0f, (a * (item.h - inset) - inset * side) / item.h)
            roundedPolygon(listOf(Offset(cx, min(topY, baseY)), Offset(cx + halfBase, baseY), Offset(cx - halfBase, baseY)), item.cornerRadius())
        } else {
            val cx = (l + r) / 2
            val cy = (t + b) / 2
            roundedPolygon(listOf(Offset(cx, t), Offset(r, cy), Offset(cx, b), Offset(l, cy)), item.cornerRadius())
        }
    }

    /** Joins the points into a closed shape, each corner rounded to [radius] where the sides are long enough. */
    private fun Path.roundedPolygon(points: List<Offset>, radius: Float) = roundedPolygon(points, List(points.size) { radius })

    /** Joins the points into a closed shape, each corner rounded to its own radius in [radii]. */
    private fun Path.roundedPolygon(points: List<Offset>, radii: List<Float>) {
        val n = points.size
        for (i in 0 until n) {
            val radius = radii.getOrElse(i) { 0f }
            val v = points[i]
            val p = points[(i + n - 1) % n]
            val q = points[(i + 1) % n]
            val toP = p - v
            val toQ = q - v
            val lp = toP.getDistance()
            val lq = toQ.getDistance()
            var cut = 0f
            if (radius > 0f && lp > 0f && lq > 0f) {
                val cos = ((toP.x * toQ.x + toP.y * toQ.y) / (lp * lq)).coerceIn(-1f, 1f)
                val half = kotlin.math.acos(cos) / 2
                cut = min(radius / kotlin.math.tan(half), min(lp, lq) / 2)
            }
            val a = if (lp > 0f) v + toP * (cut / lp) else v
            val b = if (lq > 0f) v + toQ * (cut / lq) else v
            if (i == 0) moveTo(a.x, a.y) else lineTo(a.x, a.y)
            if (cut > 0f) quadraticTo(v.x, v.y, b.x, b.y)
        }
        close()
    }

    private fun DrawScope.fillAndBorder(item: Item, left: Float, top: Float) {
        if (item.kind == ItemKind.Box && (item.shape.curvy || item.customPoly)) {
            fillAndBorderShape(item, left, top)
            return
        }
        fillAndBorderRect(item, left, top, item.cornerRadius())
    }

    private fun DrawScope.fillAndBorderShape(item: Item, left: Float, top: Float) {
        if (item.hasFill) drawPath(shapePath(item, left, top, 0f), argbColor(item.fillColor))
        val bw = item.borderWidth
        if (bw > 0f) {
            // Round joins keep a thick diamond's points from poking out past its box.
            drawPath(shapePath(item, left, top, bw / 2), ink(item.strokeColor), style = strokeFor(item.dash, bw, StrokeJoin.Round))
        } else if (item.hasFill && (item.fillColor == 0xFFFFFFFF || (dark && item.fillColor == InkBlack))) {
            val faint = if (item.fillColor == 0xFFFFFFFF) Color(0x221C1B29) else Color(0x33FFFFFF)
            drawPath(shapePath(item, left, top, 0f), faint, style = Stroke(1.5f))
        }
    }

    private fun DrawScope.fillAndBorderRect(item: Item, left: Float, top: Float, radius: Float) {
        val size = Size(item.w, item.h)
        if (item.hasFill) {
            drawRoundRect(argbColor(item.fillColor), topLeft = Offset(left, top), size = size, cornerRadius = CornerRadius(radius))
        }
        val bw = item.borderWidth
        if (bw > 0f) {
            drawRoundRect(
                ink(item.strokeColor),
                topLeft = Offset(left + bw / 2, top + bw / 2),
                size = Size(max(0f, item.w - bw), max(0f, item.h - bw)),
                cornerRadius = CornerRadius(radius + bw / 2),
                style = strokeFor(item.dash, bw),
            )
        } else if (item.hasFill) {
            // A faint edge so white on a light board, or black on a dark one, doesn't vanish.
            val faint = when {
                item.fillColor == 0xFFFFFFFF -> Color(0x221C1B29)
                dark && item.fillColor == InkBlack -> Color(0x33FFFFFF)
                else -> null
            }
            if (faint != null) {
                drawRoundRect(faint, topLeft = Offset(left, top), size = size, cornerRadius = CornerRadius(radius), style = Stroke(1.5f))
            }
        }
    }

    private fun DrawScope.drawPhoto(item: Item, left: Float, top: Float, alpha: Float, border: Boolean) {
        val shows = max(item.w / item.crop.width.coerceAtLeast(0.01f), item.h / item.crop.height.coerceAtLeast(0.01f)) * viewScale
        val image = photos?.bitmap(item.src, ceil(shows).toInt().coerceAtLeast(1))
        val radius = item.cornerRadius()
        if (image == null) {
            drawRoundRect(Color(0xFF8A879A).copy(alpha = 0.25f * alpha), topLeft = Offset(left, top), size = Size(item.w, item.h), cornerRadius = CornerRadius(radius))
        } else if (radius > 0f) {
            val round = Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(left, top, left + item.w, top + item.h, CornerRadius(radius)))
            }
            clipPath(round) { drawPhotoImage(item, image, left, top, alpha) }
        } else {
            drawPhotoImage(item, image, left, top, alpha)
        }
        if (border) fillAndBorder(item, left, top)
    }

    private fun DrawScope.drawPhotoImage(item: Item, image: androidx.compose.ui.graphics.ImageBitmap, left: Float, top: Float, alpha: Float) {
        run {
            val c = item.crop
            val sx = (c.l * image.width).toInt().coerceIn(0, image.width - 1)
            val sy = (c.t * image.height).toInt().coerceIn(0, image.height - 1)
            val sw = (c.width * image.width).toInt().coerceIn(1, image.width - sx)
            val sh = (c.height * image.height).toInt().coerceIn(1, image.height - sy)
            withTransform({
                translate(left, top)
                scale(item.w / sw, item.h / sh, pivot = Offset.Zero)
            }) {
                drawImage(
                    image,
                    srcOffset = IntOffset(sx, sy),
                    srcSize = IntSize(sw, sh),
                    dstSize = IntSize(sw, sh),
                    alpha = alpha,
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
    }

    private fun DrawScope.drawFrame(item: Item, left: Float, top: Float) {
        if (item.hasFill) {
            drawRoundRect(Color.Black.copy(alpha = 0.06f), topLeft = Offset(left, top + 3f), size = Size(item.w, item.h), cornerRadius = CornerRadius(item.cornerRadius()))
        }
        fillAndBorder(item, left, top)
        val l = measurer.measure(
            text = item.frameTitle(),
            style = TextStyle(
                fontSize = item.titleSize.sp,
                fontWeight = FontWeight.Medium,
                color = when {
                    item.titleArgb != Look.AUTO -> ink(item.titleArgb)
                    dark -> Color(0xFFB9B6C8)
                    else -> Color(0xFF6B6880)
                },
            ),
            constraints = Constraints(maxWidth = max(1, item.w.toInt())),
            density = unit,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        drawText(l, topLeft = Offset(left, top - 6f - l.size.height))
    }

    /**
     * A line on the board: straight, curved or angled, with arrowheads that point out of its
     * ends along the way the line runs there.
     */
    private fun DrawScope.drawLineItem(item: Item) {
        val color = ink(item.strokeColor)
        val bw = max(1f, item.borderWidth)
        val head = 8f + bw * 3f
        val pts = item.linePoints().toMutableList()
        if (item.w <= 0f && pts.size == 2) return
        val curved = item.route == Route.Curved
        // Which way each end points: from the point before it.
        fun dirAt(end: Boolean): Pair<Float, Float> {
            val tip = if (end) pts.last() else pts.first()
            val candidates = if (end) pts.asReversed().drop(1) else pts.drop(1)
            val from = candidates.firstOrNull { abs(it.first - tip.first) + abs(it.second - tip.second) > 0.01f } ?: return 1f to 0f
            val dx = tip.first - from.first
            val dy = tip.second - from.second
            val len = hypot(dx, dy)
            return dx / len to dy / len
        }
        val endDir = dirAt(true)
        val startDir = dirAt(false)
        val endTip = pts.last()
        val startTip = pts.first()
        // Stop the line under the arrowhead, so its end doesn't poke out of the point.
        val pull = minOf(head * 0.8f, item.w / 2)
        if (item.endHead) pts[pts.size - 1] = (endTip.first - endDir.first * pull) to (endTip.second - endDir.second * pull)
        if (item.startHead) pts[0] = (startTip.first - startDir.first * pull) to (startTip.second - startDir.second * pull)
        val path = Path().apply {
            moveTo(pts[0].first, pts[0].second)
            if (curved && pts.size == 4) {
                cubicTo(pts[1].first, pts[1].second, pts[2].first, pts[2].second, pts[3].first, pts[3].second)
            } else {
                for (i in 1 until pts.size) lineTo(pts[i].first, pts[i].second)
            }
        }
        val stroke = strokeFor(item.dash, bw, StrokeJoin.Round).let {
            if (item.dash == Dash.Solid) Stroke(bw, cap = StrokeCap.Round, join = StrokeJoin.Round) else it
        }
        drawPath(path, color, style = stroke)
        fun arrow(tip: Pair<Float, Float>, d: Pair<Float, Float>) {
            val len = minOf(head, item.w)
            val bx = tip.first - d.first * len
            val by = tip.second - d.second * len
            val nx = -d.second * head * 0.5f
            val ny = d.first * head * 0.5f
            val tri = Path().apply {
                moveTo(tip.first, tip.second)
                lineTo(bx + nx, by + ny)
                lineTo(bx - nx, by - ny)
                close()
            }
            drawPath(tri, color)
        }
        if (item.endHead && item.w > 0f) arrow(endTip, endDir)
        if (item.startHead && item.w > 0f) arrow(startTip, startDir)
    }

    /** A pencil stroke: a smooth path through its points, with round ends; one point is a dot. */
    private fun DrawScope.drawStroke(item: Item) {
        val c = item.strokeColor
        if (c == Look.NONE) return
        val color = ink(c)
        val pts = item.strokePoints()
        val bw = item.borderWidth
        if (pts.isEmpty()) return
        if (pts.size == 1) {
            drawCircle(color, bw / 2f, Offset(pts[0].first, pts[0].second))
            return
        }
        val kept = strokePaths[item.id]
        if (kept != null && kept.first === item) {
            drawPath(kept.second, color, style = Stroke(bw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            return
        }
        val path = Path().apply {
            moveTo(pts[0].first, pts[0].second)
            // Curves through the middles between points, with each point as the bend, smooth out the finger's steps.
            for (i in 1 until pts.size - 1) {
                val (ax, ay) = pts[i]
                val (bx, by) = pts[i + 1]
                quadraticTo(ax, ay, (ax + bx) / 2f, (ay + by) / 2f)
            }
            lineTo(pts.last().first, pts.last().second)
        }
        if (strokePaths.size > MAX_LAYOUTS * 4) strokePaths.clear()
        strokePaths[item.id] = item to path
        drawPath(path, color, style = Stroke(bw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    /** Whether text [fontSize] board units tall is too small to read right now. */
    private fun tooSmall(fontSize: Float) = thin && fontSize * viewScale < MIN_TEXT_PX

    fun DrawScope.drawItem(item: Item, showText: Boolean = true, alpha: Float = 1f, border: Boolean = true) {
        if (item.isLine) {
            drawLineItem(item)
            return
        }
        if (item.isDraw) {
            drawStroke(item)
            return
        }
        val left = item.x - item.w / 2
        val top = item.y - item.h / 2
        rotate(item.rotation, pivot = Offset(item.x, item.y)) {
            when (item.kind) {
                ItemKind.Sticky -> {
                    if (item.hasFill) {
                        drawRoundRect(
                            Color.Black.copy(alpha = 0.10f),
                            topLeft = Offset(left + 1f, top + 4f),
                            size = Size(item.w, item.h),
                            cornerRadius = CornerRadius(item.cornerRadius()),
                        )
                    }
                    fillAndBorder(item, left, top)
                    val noteFont = if (showText && item.text.isNotEmpty()) stickyFont(item) else 0f
                    if (noteFont > 0f && !tooSmall(noteFont)) {
                        val pad = Defaults.STICKY_PADDING
                        val l = layout(item, item.text, noteFont, item.w - 2 * pad, textInk(item))
                        clipRect(left, top, left + item.w, top + item.h) {
                            drawText(l, topLeft = Offset(left + pad, item.y - l.size.height / 2f))
                        }
                    }
                }
                ItemKind.Box -> fillAndBorder(item, left, top)
                ItemKind.Photo -> drawPhoto(item, left, top, alpha, border)
                ItemKind.Frame -> drawFrame(item, left, top)
                ItemKind.Line, ItemKind.Draw -> Unit
                ItemKind.Icon -> drawIcon(item, left, top)
                ItemKind.Text -> {
                    fillAndBorder(item, left, top)
                    if (showText && item.text.isNotEmpty() && !tooSmall(item.fontSize)) {
                        val l = layout(item, item.text, item.fontSize, item.w, textInk(item))
                        drawText(l, topLeft = Offset(left, top))
                    }
                }
            }
        }
    }

    /** Draws [item], cut to its clipped frame's edges when it sits in one. */
    fun DrawScope.drawClipped(item: Item, clips: Map<String, FloatArray>, showText: Boolean = true) {
        val c = clips[item.id]
        if (c == null) drawItem(item, showText) else if (c[2] > c[0] && c[3] > c[1]) clipRect(c[0], c[1], c[2], c[3]) { drawItem(item, showText) }
    }

    /** Draws [item] in the air: a little bigger over a longer shadow, and stretched the way it's going. */
    private fun DrawScope.drawLifted(item: Item, fly: FlyPose) {
        val pivot = Offset(fly.pivotX, fly.pivotY)
        val deg = Math.toDegrees(fly.along.toDouble()).toFloat()
        val grow = 1f + fly.lift * 0.05f
        withTransform({
            scale(grow, grow, pivot)
            rotate(deg, pivot)
            scale(kotlin.math.exp(fly.stretch), kotlin.math.exp(-fly.stretch), pivot)
            rotate(-deg, pivot)
        }) {
            if (item.kind == ItemKind.Sticky || item.kind == ItemKind.Photo) {
                rotate(item.rotation, pivot = Offset(item.x, item.y)) {
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.12f * fly.lift),
                        topLeft = Offset(item.x - item.w / 2 + fly.lift * 3f, item.y - item.h / 2 + 4f + fly.lift * 9f),
                        size = Size(item.w, item.h),
                        cornerRadius = CornerRadius(item.cornerRadius()),
                    )
                }
            }
            drawItem(item)
        }
    }

    /** An icon fills the smaller side of its box, in the middle. */
    private fun DrawScope.drawIcon(item: Item, left: Float, top: Float) {
        if (item.text.isEmpty()) return
        val side = min(item.w, item.h)
        if (side <= 0f) return
        val color = ink(item.inkColor)
        val key = LayoutKey(item.text, side, ceil(side).toInt(), if (item.filled) 1 else 0, "\u0000icon", false, false, false, 1, false, color.hashCode())
        val l = (if (cacheText) layouts[key] else null) ?: measurer.measure(
            text = item.text,
            style = TextStyle(
                fontFamily = Symbols.family(item.filled),
                fontSize = side.sp,
                lineHeight = side.sp,
                color = color,
                textAlign = TextAlign.Center,
            ),
            constraints = Constraints.fixedWidth(max(1, ceil(side).toInt())),
            density = unit,
        ).also { if (cacheText) layouts[key] = it }
        drawText(
            l,
            topLeft = Offset(left + (item.w - side) / 2f, top + (item.h - l.size.height) / 2f),
        )
    }

    /** Whether any part of [item], with its shadow, outline and name, falls in the board area given. */
    private fun onScreen(item: Item, l: Float, t: Float, r: Float, b: Float): Boolean {
        val box = item.bounds()
        // Room for borders, shadows and arrowheads that reach past the item's own edges.
        val pad = 12f + item.borderWidth + (if (item.isLine) item.borderWidth * 4f + 12f else 0f)
        val above = if (item.kind == ItemKind.Frame) item.titleSpace() + 4f else 0f
        return box[2] + pad >= l && box[0] - pad <= r && box[3] + pad >= t && box[1] - pad - above <= b
    }

    /** Draws the items as seen through [camera] on a canvas with the given pixel [density]. */
    fun DrawScope.drawBoard(
        items: List<Item>,
        camera: Camera,
        density: Float,
        hideTextOf: String? = null,
        crop: Pair<Item, Item>? = null,
        croppingId: String? = null,
        /** Items on their way somewhere, stretched and lifted as they go. */
        flying: Map<String, FlyPose> = emptyMap(),
    ) {
        val s = camera.zoom * density
        viewScale = s
        thin = skipTiny
        // The part of the board on screen. Items wholly outside it are skipped, so a big board
        // draws only what you can see and loads no photos you can't see.
        val viewL = camera.centerX - size.width / 2f / s
        val viewR = camera.centerX + size.width / 2f / s
        val viewT = camera.centerY - size.height / 2f / s
        val viewB = camera.centerY + size.height / 2f / s
        withTransform({
            translate(size.width / 2f, size.height / 2f)
            scale(s, s, pivot = Offset.Zero)
            translate(-camera.centerX, -camera.centerY)
        }) {
            val hid = hiddenIds(items)
            val clips = clipAreas(items)
            for (item in items) {
                if (item.id == croppingId || item.id in hid || !onScreen(item, viewL, viewT, viewR, viewB)) continue
                val fly = flying[item.id]
                if (fly == null || (fly.lift < 0.001f && kotlin.math.abs(fly.stretch) < 0.0005f)) {
                    drawClipped(item, clips, showText = item.id != hideTextOf)
                } else {
                    drawLifted(item, fly)
                }
            }
            // While cropping, the whole picture shows faintly in front of everything, the kept part clearly.
            if (crop != null) {
                drawItem(crop.first, alpha = 0.35f, border = false)
                drawItem(crop.second, border = false)
            }
        }
        thin = false
    }
}

private val SelectionColor = Color(0xFF5B4BFF)

/** The crop outline with its corner and edge handles, drawn in screen pixels. */
fun DrawScope.drawCropFrame(corners: List<Pair<Float, Float>>, handles: List<Pair<Float, Float>>) {
    val outline = Path().apply {
        moveTo(corners[0].first, corners[0].second)
        for (i in 1..3) lineTo(corners[i].first, corners[i].second)
        close()
    }
    drawPath(outline, Color.Black.copy(alpha = 0.35f), style = Stroke(4.dp.toPx()))
    drawPath(outline, Color.White, style = Stroke(2.dp.toPx()))
    val r = 8.dp.toPx()
    for ((x, y) in handles) {
        drawCircle(Color.White, r, Offset(x, y))
        drawCircle(SelectionColor, r, Offset(x, y), style = Stroke(2.5.dp.toPx()))
    }
}

/** The outline and handles around the selected item, drawn in screen pixels. */
fun DrawScope.drawSelection(item: Item, corners: List<Pair<Float, Float>>, handles: Handles?, fitCorner: Boolean = false) {
    // A line's outline follows the line itself: [corners] are points along it.
    val outline = Path().apply {
        moveTo(corners[0].first, corners[0].second)
        for (i in 1 until corners.size) lineTo(corners[i].first, corners[i].second)
        if (!item.isLine) close()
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
    val rotate = handles.rotate
    if (rotate != null) {
        val (tx, ty) = handles.topMiddle
        drawLine(SelectionColor, Offset(tx, ty), Offset(rotate.first, rotate.second), strokeWidth = 1.5.dp.toPx())
    }
    val r = 7.dp.toPx()
    for ((x, y) in handles.corners + listOfNotNull(rotate)) {
        drawCircle(Color.White, r, Offset(x, y))
        drawCircle(SelectionColor, r, Offset(x, y), style = Stroke(2.dp.toPx()))
    }
    if (fitCorner && handles.corners.size == 4) {
        // A frame's bottom-right corner is filled in: a double tap there fits it to what sits on it.
        val (x, y) = handles.corners[2]
        drawCircle(SelectionColor, r, Offset(x, y))
        val a = 3.dp.toPx()
        val w = 1.5.dp.toPx()
        drawLine(Color.White, Offset(x - a, y - a), Offset(x + a, y + a), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(x - a, y + a), Offset(x - a, y + a - a * 0.9f), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(x - a, y + a), Offset(x - a + a * 0.9f, y + a), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(x + a, y - a), Offset(x + a, y - a + a * 0.9f), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(x + a, y - a), Offset(x + a - a * 0.9f, y - a), strokeWidth = w, cap = StrokeCap.Round)
    }
}

/** Small + dots outside each side of the picked item: drag one to join it to another with an arrow. */
fun DrawScope.drawConnectDots(dots: List<Pair<Float, Float>>) {
    val r = 6.dp.toPx()
    val a = 2.6.dp.toPx()
    val w = 1.5.dp.toPx()
    for ((x, y) in dots) {
        drawCircle(Color.White, r + 1.dp.toPx(), Offset(x, y))
        drawCircle(SelectionColor, r, Offset(x, y))
        drawLine(Color.White, Offset(x - a, y), Offset(x + a, y), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(x, y - a), Offset(x, y + a), strokeWidth = w, cap = StrokeCap.Round)
    }
}

/** A dot on each corner of a shape whose corners move one at a time; the picked corner gets a ring. */
fun DrawScope.drawVertexDots(dots: List<Pair<Float, Float>>, picked: Int) {
    val r = 8.dp.toPx()
    dots.forEachIndexed { i, (x, y) ->
        if (i == picked) drawCircle(SelectionColor, r + 5.dp.toPx(), Offset(x, y), style = Stroke(2.dp.toPx()))
        drawCircle(SelectionColor, r, Offset(x, y))
        drawCircle(Color.White, r, Offset(x, y), style = Stroke(2.dp.toPx()))
    }
}

/**
 * The outline around several picked items: dashed for a loose pick, solid for a group, with
 * [corners] to size the group by.
 */
fun DrawScope.drawGroupBox(
    l: Float, t: Float, r: Float, b: Float,
    grouped: Boolean = false,
    corners: List<Pair<Float, Float>>? = null,
) {
    val pad = 6.dp.toPx()
    drawRect(
        SelectionColor,
        topLeft = Offset(l - pad, t - pad),
        size = Size(r - l + 2 * pad, b - t + 2 * pad),
        style = if (grouped) {
            Stroke(2.dp.toPx())
        } else {
            Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())))
        },
    )
    val r0 = 7.dp.toPx()
    for ((x, y) in corners.orEmpty()) {
        drawCircle(Color.White, r0, Offset(x, y))
        drawCircle(SelectionColor, r0, Offset(x, y), style = Stroke(2.dp.toPx()))
    }
}

/** The selection box while a finger draws it. */
fun DrawScope.drawSelectBox(l: Float, t: Float, r: Float, b: Float) {
    drawRect(SelectionColor.copy(alpha = 0.10f), topLeft = Offset(l, t), size = Size(r - l, b - t))
    drawRect(SelectionColor, topLeft = Offset(l, t), size = Size(r - l, b - t), style = Stroke(1.5.dp.toPx()))
}

/** The outline of the item a line end will attach to when the finger lets go. */
fun DrawScope.drawAttachTarget(corners: List<Pair<Float, Float>>) {
    val outline = Path().apply {
        moveTo(corners[0].first, corners[0].second)
        for (i in 1..3) lineTo(corners[i].first, corners[i].second)
        close()
    }
    drawPath(outline, SelectionColor.copy(alpha = 0.25f), style = Stroke(6.dp.toPx()))
    drawPath(outline, SelectionColor, style = Stroke(2.dp.toPx()))
}
