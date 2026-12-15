package com.emilioeh.cudo.model

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The kinds of things that sit on a board. Frames, arrows and photos join in later test builds. */
@Serializable
enum class ItemKind { Sticky, Box, Text }

/**
 * One thing on a board. Position and size are in board units (1 unit is 1 dp at 100% zoom).
 * [x] and [y] are the middle of the item, and [rotation] (degrees, clockwise) turns it around
 * that middle. The board's item list is in drawing order: the last item is in front.
 */
@Serializable
data class Item(
    val id: String,
    val kind: ItemKind,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val rotation: Float = 0f,
    /** Index into [Palette]. */
    val color: Int = 0,
    /** Boxes: true hides what's under it, false outlines it to highlight. */
    val filled: Boolean = false,
    val text: String = "",
    /** Text items: font size in board units. Stickies fit their text by themselves. */
    val fontSize: Float = Defaults.TEXT_SIZE,
    /** Locked items stay put: a drag over them moves the board instead. */
    val locked: Boolean = false,
) {
    private val rad get() = Math.toRadians(rotation.toDouble())

    /** Turns a board point into this item's own coordinates (middle at 0,0, not rotated). */
    fun toLocal(px: Float, py: Float): Pair<Float, Float> {
        val dx = px - x
        val dy = py - y
        val c = cos(-rad).toFloat()
        val s = sin(-rad).toFloat()
        return (dx * c - dy * s) to (dx * s + dy * c)
    }

    /** Turns a point in this item's own coordinates into a board point. */
    fun toWorld(lx: Float, ly: Float): Pair<Float, Float> {
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return (x + lx * c - ly * s) to (y + lx * s + ly * c)
    }

    /** True when the board point is on the item, with [slop] board units to spare around it. */
    fun contains(px: Float, py: Float, slop: Float = 0f): Boolean {
        val (lx, ly) = toLocal(px, py)
        val outside = abs(lx) > w / 2 + slop || abs(ly) > h / 2 + slop
        if (outside) return false
        // An outline box is only touchable near its edge, so you can reach what it highlights.
        if (kind == ItemKind.Box && !filled) {
            val edge = slop + Defaults.BOX_STROKE * 2
            val inside = abs(lx) < w / 2 - edge && abs(ly) < h / 2 - edge
            return !inside
        }
        return true
    }

    /** The four corners on the board: top-left, top-right, bottom-right, bottom-left. */
    fun corners(): List<Pair<Float, Float>> = listOf(
        toWorld(-w / 2, -h / 2), toWorld(w / 2, -h / 2), toWorld(w / 2, h / 2), toWorld(-w / 2, h / 2),
    )

    /** The smallest upright rectangle around the item: left, top, right, bottom. */
    fun bounds(): FloatArray {
        val cs = corners()
        return floatArrayOf(cs.minOf { it.first }, cs.minOf { it.second }, cs.maxOf { it.first }, cs.maxOf { it.second })
    }

    fun moveBy(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy)

    /**
     * Drags the corner with signs ([sx], [sy]) (each -1 or 1) to the board point ([px], [py]),
     * keeping the opposite corner where it is. Text keeps its shape and grows its letters.
     */
    fun resizeCorner(sx: Int, sy: Int, px: Float, py: Float): Item {
        val (ox, oy) = toWorld(-sx * w / 2, -sy * h / 2)
        val c = cos(-rad).toFloat()
        val s = sin(-rad).toFloat()
        val vx = (px - ox) * c - (py - oy) * s
        val vy = (px - ox) * s + (py - oy) * c
        var nw = max(Defaults.MIN_SIZE, sx * vx)
        var nh = max(Defaults.MIN_SIZE, sy * vy)
        var font = fontSize
        if (kind == ItemKind.Text) {
            val scale = max(nw / w, nh / h).coerceIn(Defaults.MIN_TEXT / fontSize, Defaults.MAX_TEXT / fontSize)
            nw = w * scale
            nh = h * scale
            font = fontSize * scale
        }
        val moved = copy(w = nw, h = nh, fontSize = font, x = ox, y = oy)
        val (cx, cy) = moved.toWorld(sx * nw / 2, sy * nh / 2)
        return moved.copy(x = cx, y = cy)
    }


    /** Turns the item so its top points at the board point, snapping to straight angles nearby. */
    fun rotateToward(px: Float, py: Float): Item {
        var deg = Math.toDegrees(atan2((py - y).toDouble(), (px - x).toDouble())).toFloat() + 90f
        deg = ((deg % 360f) + 360f) % 360f
        for (snap in listOf(0f, 90f, 180f, 270f, 360f)) if (abs(deg - snap) < 5f) deg = snap % 360f
        return copy(rotation = deg)
    }
}

object Defaults {
    const val STICKY_SIZE = 180f
    const val BOX_W = 220f
    const val BOX_H = 140f
    const val TEXT_W = 240f
    const val TEXT_SIZE = 24f
    const val MIN_TEXT = 10f
    const val MAX_TEXT = 200f
    const val MIN_SIZE = 24f
    const val BOX_STROKE = 4f
    const val STICKY_PADDING = 14f
    const val STICKY_TEXT = 22f
}

/** The one-tap colors: red, black, yellow, blue, purple and white. */
object Palette {
    const val RED = 0
    const val BLACK = 1
    const val YELLOW = 2
    const val BLUE = 3
    const val PURPLE = 4
    const val WHITE = 5

    val argb = longArrayOf(0xFFF03E3E, 0xFF1C1B29, 0xFFFFE066, 0xFF3A8DFF, 0xFF7C5CFF, 0xFFFFFFFF)
    val names = listOf("Red", "Black", "Yellow", "Blue", "Purple", "White")
    val count get() = argb.size

    fun index(i: Int) = Math.floorMod(i, argb.size)

    /** Whether text on this color reads better in white. */
    fun darkFill(i: Int) = index(i) in setOf(RED, BLACK, BLUE, PURPLE)

    fun defaultFor(kind: ItemKind) = when (kind) {
        ItemKind.Sticky -> YELLOW
        ItemKind.Box -> RED
        ItemKind.Text -> BLACK
    }
}

/** Union of item bounds: left, top, right, bottom, or null for no items. */
fun itemsBounds(items: List<Item>): FloatArray? {
    if (items.isEmpty()) return null
    var l = Float.MAX_VALUE
    var t = Float.MAX_VALUE
    var r = -Float.MAX_VALUE
    var b = -Float.MAX_VALUE
    for (it in items) {
        val bb = it.bounds()
        l = min(l, bb[0]); t = min(t, bb[1]); r = max(r, bb[2]); b = max(b, bb[3])
    }
    return floatArrayOf(l, t, r, b)
}
