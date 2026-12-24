package com.emilioeh.cudo.model

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.sin

/** The kinds of things that sit on a board. */
@Serializable
enum class ItemKind {
    Sticky, Box, Text, Photo,

    /** A named area, like a phone screen, that carries what sits on it when it moves. */
    Frame,

    /** An arrow or a plain line. Its ends can stay attached to items. */
    Line,

    /** One icon from the built-in icon set, drawn as a letter of the icon font. */
    Icon,

    /** One pencil stroke, drawn freehand. Its points are in [Item.points]. */
    Draw;

    /** Whether you can type in it. */
    val hasText get() = this == Sticky || this == Text

    /** Whether it can turn. Frames stay upright and lines turn by their ends. */
    val turns get() = this != Frame && this != Line
}

/** How a line gets from one end to the other. */
@Serializable
enum class Route { Straight, Curved, Angled }

/** How a line or border is drawn: one solid stroke, dashes or dots. */
@Serializable
enum class Dash { Solid, Dashed, Dotted }

/** What a box item looks like: a box, a box with round corners, a circle or a diamond. */
@Serializable
enum class Shape(val label: String, val short: String) {
    Box("Box", "Box"),
    Circle("Circle", "Circle"),
    Diamond("Diamond", "Diamond"),
    Triangle("Triangle", "Triangle"),

    /** Only in boards from test build 0.1.17. Opens as a box with round corners. */
    Rounded("Rounded box", "Rounded"),
    ;

    /** Drawn as an outline path rather than a box. */
    val curvy get() = this == Circle || this == Diamond || this == Triangle

    companion object {
        /** The shapes offered in menus. */
        val picks = listOf(Box, Circle, Diamond, Triangle)
    }
}

/** Screen sizes a new frame can take, in board units (dp). */
enum class Device(val label: String, val w: Float, val h: Float) {
    FoldCover("Fold cover screen", 412f, 960f),
    FoldInner("Fold inner screen", 750f, 832f),
    Android("Android phone", 412f, 915f),
    IPhone("iPhone", 393f, 852f),
    Tablet("Tablet", 800f, 1280f),
    Computer("Computer", 1440f, 900f),
}

/** The part of a photo that shows, as fractions of the whole picture (0 to 1). */
@Serializable
data class Crop(val l: Float = 0f, val t: Float = 0f, val r: Float = 1f, val b: Float = 1f) {
    val width get() = r - l
    val height get() = b - t
    val isFull get() = l <= 0f && t <= 0f && r >= 1f && b >= 1f

    companion object {
        val FULL = Crop()
        /** The smallest part of a picture a crop keeps, on each side. */
        const val MIN = 0.04f
    }
}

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
    /** Inside color as ARGB, [Look.NONE] for none, or [Look.AUTO] to follow [color] and [filled]. */
    val fillArgb: Long = Look.AUTO,
    /** Border color as ARGB, [Look.NONE] for none, or [Look.AUTO]. */
    val strokeArgb: Long = Look.AUTO,
    /** Border thickness in board units, or below 0 to follow the kind's default. */
    val strokeWidth: Float = -1f,
    /** Text color as ARGB, or [Look.AUTO]: stickies pick black or white to read on their fill. */
    val textArgb: Long = Look.AUTO,
    /** Index into [Look.fonts]. */
    val font: Int = 0,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    /** 0 left, 1 center, 2 right, or below 0 for the kind's default. */
    val align: Int = -1,
    /** Stickies: true shrinks the text to fit, false uses [fontSize]. */
    val autoFit: Boolean = true,
    /** Photos: the picture's file name in the board's photos folder. */
    val src: String = "",
    /** Photos: the part of the picture that shows. */
    val crop: Crop = Crop.FULL,
    /** Items with the same group id are picked, moved and sized together. Empty for none. */
    val group: String = "",
    /** Lines: the item the start is attached to, or empty. */
    val fromId: String = "",
    /** Lines: the item the end is attached to, or empty. */
    val toId: String = "",
    /** Lines: an arrowhead at the start. */
    val startHead: Boolean = false,
    /** Lines: an arrowhead at the end. */
    val endHead: Boolean = true,
    /** Frames: the name shown above it. */
    val title: String = "",
    /** Frames: how big the name is, in board units. */
    val titleSize: Float = Defaults.FRAME_TITLE_SIZE,
    /** Frames: the name's color as ARGB, or [Look.AUTO] for gray. */
    val titleArgb: Long = Look.AUTO,
    /** Lines: straight, curved or angled. */
    val route: Route = Route.Straight,
    /** Lines and borders: solid, dashed or dotted. */
    val dash: Dash = Dash.Solid,
    /** Boxes: box, rounded box, circle or diamond. */
    val shape: Shape = Shape.Box,
    /** How round the corners are, on the board's scale. Below 0 means the kind's usual corners. */
    val corner: Float = Defaults.CORNER_AUTO,
    /**
     * Curved and angled lines attached to an item: true when they leave and arrive up or down,
     * false when they leave and arrive from the side. Kept up to date by [routeLines].
     */
    val vertical: Boolean = false,
    /** Resizing keeps the item's proportions, so a square stays square and a circle stays round. */
    val keepShape: Boolean = false,
    /** Text: a Google font by its family name, or empty to use [font]. */
    val fontName: String = "",
    /** Icons: the icon's name, like "home". Its letter in the icon font is in [text]. */
    val glyph: String = "",
    /** Photos made by stitching screenshots: the screenshots and their trims, so it can be changed later. */
    val stitch: List<StitchPart> = emptyList(),
    /** Whether the stitch runs across, side by side, instead of down. */
    val stitchAcross: Boolean = false,
    /** Photos made as a collage: its photos and layout, so it can be changed later. */
    val collage: Collage? = null,
    /**
     * Pencil strokes: the points the finger went through, as x, y pairs, each a share of the
     * item's width or height measured from its middle (-0.5 to 0.5), so the stroke sizes with it.
     */
    val points: List<Float> = emptyList(),
    /** Frames: a screen that hides whatever spills past its edge, rather than a labeled area. */
    val clip: Boolean = false,
    /** Kept but not shown or picked on the board; the layers list still has it. */
    val hidden: Boolean = false,
    /**
     * Shapes: their corners as x, y pairs, each a share of the width or height from the middle
     * (-0.5 to 0.5), once one has been moved. Empty for the shape's usual corners.
     */
    val vertices: List<Float> = emptyList(),
    /** Shapes: each corner's own roundness, in the order of [polygon]; below 0 follows [corner]. */
    val vertexRound: List<Float> = emptyList(),
    /** Frames and photos: who chose [title]: [NameBy.STOCK], [NameBy.HELPER] or [NameBy.YOU]. */
    val nameBy: Int = NameBy.STOCK,
) {
    val isLine get() = kind == ItemKind.Line
    val isDraw get() = kind == ItemKind.Draw

    /** Notes: whether it's a wide one rather than square. */
    val isWideNote get() = kind == ItemKind.Sticky && w > h * 1.3f
    val isStitch get() = kind == ItemKind.Photo && stitch.isNotEmpty()
    val isCollage get() = kind == ItemKind.Photo && collage != null

    /** The inside color as ARGB, or [Look.NONE]. */
    val fillColor: Long
        get() = when {
            fillArgb != Look.AUTO -> fillArgb
            kind == ItemKind.Sticky -> Palette.argb[Palette.index(color)]
            kind == ItemKind.Box && filled -> Palette.argb[Palette.index(color)]
            kind == ItemKind.Frame -> Palette.argb[Palette.WHITE]
            else -> Look.NONE
        }

    /** The border color as ARGB, or [Look.NONE]. */
    val strokeColor: Long
        get() = when {
            strokeArgb != Look.AUTO -> strokeArgb
            kind == ItemKind.Box && !filled -> Palette.argb[Palette.index(color)]
            kind == ItemKind.Line || kind == ItemKind.Draw -> Palette.argb[Palette.index(color)]
            kind == ItemKind.Frame -> Look.FRAME_EDGE
            else -> Look.NONE
        }

    /** Border thickness, 0 when there is no border. */
    val borderWidth: Float
        get() = when {
            strokeColor == Look.NONE -> 0f
            strokeWidth >= 0f -> strokeWidth
            kind == ItemKind.Box || kind == ItemKind.Photo -> Defaults.BOX_STROKE
            kind == ItemKind.Line -> Defaults.LINE_STROKE
            kind == ItemKind.Draw -> Defaults.PEN_WIDTH
            kind == ItemKind.Frame -> Defaults.FRAME_BORDER
            else -> Defaults.STICKY_BORDER
        }

    /** The text color as ARGB. */
    val inkColor: Long
        get() = when {
            textArgb != Look.AUTO -> textArgb
            kind == ItemKind.Sticky -> Look.readableOn(fillColor)
            else -> Palette.argb[Palette.index(color)]
        }

    /** 0 left, 1 center, 2 right. */
    val textAlign: Int get() = if (align in 0..2) align else if (kind == ItemKind.Sticky) 1 else 0

    val hasFill: Boolean get() = fillColor != Look.NONE

    /**
     * The color the one-tap colors change: the inside of stickies and filled boxes, the border of
     * outline boxes and the letters of text.
     */
    val mainColor: Long
        get() = when (kind) {
            ItemKind.Sticky -> fillColor
            ItemKind.Box -> if (hasFill) fillColor else strokeColor
            ItemKind.Text, ItemKind.Icon -> inkColor
            ItemKind.Photo, ItemKind.Line, ItemKind.Draw -> strokeColor
            ItemKind.Frame -> fillColor
        }

    /** Sets [mainColor]. */
    fun withMainColor(argb: Long): Item = when (kind) {
        ItemKind.Sticky -> copy(fillArgb = argb)
        ItemKind.Box -> if (hasFill) copy(fillArgb = argb) else copy(strokeArgb = argb, strokeWidth = borderWidthOr(Defaults.BOX_STROKE))
        ItemKind.Text, ItemKind.Icon -> copy(textArgb = argb)
        ItemKind.Photo -> copy(strokeArgb = argb, strokeWidth = borderWidthOr(Defaults.BOX_STROKE))
        ItemKind.Line, ItemKind.Draw -> copy(strokeArgb = argb)
        ItemKind.Frame -> copy(fillArgb = argb)
    }

    private fun borderWidthOr(fallback: Float) = if (strokeWidth >= 0f && strokeWidth > 0f) strokeWidth else fallback

    /** A box that only outlines: no inside, a border in its main color. */
    fun asOutline(): Item = if (!hasFill) this else copy(
        fillArgb = Look.NONE,
        strokeArgb = if (strokeColor == Look.NONE) fillColor else strokeColor,
        strokeWidth = borderWidthOr(Defaults.BOX_STROKE),
    )

    /** A box that hides what's under it: filled with its main color, no border. */
    fun asFilled(): Item = if (hasFill) this else copy(
        fillArgb = if (strokeColor == Look.NONE) Palette.argb[Palette.BLACK] else strokeColor,
        strokeArgb = Look.NONE,
    )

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
        if (isLine) {
            if (route == Route.Straight) return abs(lx) <= w / 2 + slop && abs(ly) <= borderWidth / 2 + slop + Defaults.LINE_TOUCH
            return distanceToLine(px, py) <= borderWidth / 2 + slop + Defaults.LINE_TOUCH
        }
        if (isDraw) return distanceToStroke(px, py) <= borderWidth / 2 + slop + Defaults.LINE_TOUCH
        if (kind == ItemKind.Frame) {
            // A frame is picked up by its name or its edge, so what sits on it stays easy to reach.
            val onTitle = lx >= -w / 2 - slop && lx <= -w / 2 + titleWidth() + slop &&
                ly >= -h / 2 - titleSpace() - slop && ly <= -h / 2
            if (onTitle) return true
            val edge = slop + Defaults.FRAME_EDGE_TOUCH
            val near = abs(lx) <= w / 2 + edge && abs(ly) <= h / 2 + edge
            val inside = abs(lx) < w / 2 - edge && abs(ly) < h / 2 - edge
            return near && !inside
        }
        if (kind == ItemKind.Box && (shape.curvy || customPoly)) {
            val inShape = shapeHas(lx, ly, w / 2 + slop, h / 2 + slop)
            if (!inShape) return false
            if (hasFill) return true
            val edge = slop + max(borderWidth, Defaults.BOX_STROKE) * 2
            val iw = w / 2 - edge
            val ih = h / 2 - edge
            return iw <= 0f || ih <= 0f || !shapeHas(lx, ly, iw, ih)
        }
        val outside = abs(lx) > w / 2 + slop || abs(ly) > h / 2 + slop
        if (outside) return false
        // An outline box is only touchable near its edge, so you can reach what it highlights.
        if (kind == ItemKind.Box && !hasFill) {
            val edge = slop + max(borderWidth, Defaults.BOX_STROKE) * 2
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
        val cs = if (isLine) lineSamples() else corners()
        return floatArrayOf(cs.minOf { it.first }, cs.minOf { it.second }, cs.maxOf { it.first }, cs.maxOf { it.second })
    }

    fun moveBy(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy)

    /** About how wide a frame's name is, for touching it. */
    fun titleWidth(): Float = minOf(w, max(80f, frameTitle().length * titleSize * 0.6f + 16f))

    /** Room above a frame for its name. */
    fun titleSpace(): Float = titleSize + 11f

    fun frameTitle() = title.ifBlank { "Frame" }

    /** True for a frame or photo still called what Cudo first called it, like "Frame 5" or "Photo". */
    fun hasStockName(): Boolean = nameBy == NameBy.STOCK && when (kind) {
        ItemKind.Frame -> title.isBlank() || STOCK_FRAME.matches(title.trim())
        ItemKind.Photo -> title.isBlank()
        else -> false
    }

    /** True while the helper's name is still on it. */
    val helperNamed get() = nameBy == NameBy.HELPER && title.isNotBlank()

    /** True when the whole rectangle of the item, inside included, covers the board point. */
    fun covers(px: Float, py: Float, slop: Float = 0f): Boolean {
        if (isLine) return false
        val (lx, ly) = toLocal(px, py)
        return abs(lx) <= w / 2 + slop && abs(ly) <= h / 2 + slop
    }

    /** Lines: where the start is on the board. */
    fun lineStart(): Pair<Float, Float> = toWorld(-w / 2, 0f)

    /** Lines: where the end is on the board. */
    fun lineEnd(): Pair<Float, Float> = toWorld(w / 2, 0f)

    /**
     * Lines: whether a curved or angled line leaves and arrives up or down. Unattached lines
     * go by their own shape; attached ones by the sides they're attached to.
     */
    fun runsVertical(): Boolean {
        if (fromId.isEmpty() && toId.isEmpty()) {
            val (ax, ay) = lineStart()
            val (bx, by) = lineEnd()
            return abs(by - ay) > abs(bx - ax)
        }
        return vertical
    }

    /**
     * Lines: the points that shape the line on the board, start first. Straight lines give their
     * two ends, angled lines the corners between, and curved lines the four points of one curve.
     */
    fun linePoints(): List<Pair<Float, Float>> {
        val a = lineStart()
        val b = lineEnd()
        val (ax, ay) = a
        val (bx, by) = b
        val down = runsVertical()
        return when (route) {
            Route.Straight -> listOf(a, b)
            Route.Angled -> if (down) {
                if (abs(bx - ax) < 0.5f) listOf(a, b) else ((ay + by) / 2).let { m -> listOf(a, ax to m, bx to m, b) }
            } else {
                if (abs(by - ay) < 0.5f) listOf(a, b) else ((ax + bx) / 2).let { m -> listOf(a, m to ay, m to by, b) }
            }
            Route.Curved -> if (down) {
                val k = (by - ay) / 2
                listOf(a, ax to ay + k, bx to by - k, b)
            } else {
                val k = (bx - ax) / 2
                listOf(a, ax + k to ay, bx - k to by, b)
            }
        }
    }

    /** Lines: points along the line close enough together to stand in for it, start first. */
    fun lineSamples(): List<Pair<Float, Float>> {
        val p = linePoints()
        if (route != Route.Curved) return p
        val n = 24
        return (0..n).map { i ->
            val t = i / n.toFloat()
            val u = 1 - t
            val x = u * u * u * p[0].first + 3 * u * u * t * p[1].first + 3 * u * t * t * p[2].first + t * t * t * p[3].first
            val y = u * u * u * p[0].second + 3 * u * u * t * p[1].second + 3 * u * t * t * p[2].second + t * t * t * p[3].second
            x to y
        }
    }

    /** Lines: how far the board point is from the line. */
    fun distanceToLine(px: Float, py: Float): Float {
        val s = lineSamples()
        var best = Float.MAX_VALUE
        for (i in 0 until s.size - 1) best = min(best, segmentDistance(px, py, s[i], s[i + 1]))
        return if (s.size == 1) hypot(px - s[0].first, py - s[0].second) else best
    }

    /** Pencil strokes: the points the stroke runs through, on the board. */
    fun strokePoints(): List<Pair<Float, Float>> {
        val out = ArrayList<Pair<Float, Float>>(points.size / 2)
        var i = 0
        while (i + 1 < points.size) {
            out += toWorld(points[i] * w, points[i + 1] * h)
            i += 2
        }
        return out
    }

    /** Pencil strokes: how far the board point is from the stroke's middle line. */
    fun distanceToStroke(px: Float, py: Float): Float {
        val s = strokePoints()
        if (s.isEmpty()) return hypot(px - x, py - y)
        if (s.size == 1) return hypot(px - s[0].first, py - s[0].second)
        var best = Float.MAX_VALUE
        for (i in 0 until s.size - 1) best = min(best, segmentDistance(px, py, s[i], s[i + 1]))
        return best
    }

    /** Lines: the same line running from ([ax], [ay]) to ([bx], [by]). */
    fun withEnds(ax: Float, ay: Float, bx: Float, by: Float): Item {
        val len = hypot(bx - ax, by - ay)
        val deg = if (len < 0.001f) rotation else Math.toDegrees(atan2((by - ay).toDouble(), (bx - ax).toDouble())).toFloat()
        return copy(x = (ax + bx) / 2, y = (ay + by) / 2, w = len, h = 0f, rotation = deg)
    }

    /**
     * Where a line coming from the board point ([px], [py]) meets this item's edge, a little
     * gap outside it. The middle of the item when the point is inside it.
     */
    fun edgeToward(px: Float, py: Float, gap: Float = Defaults.ATTACH_GAP): Pair<Float, Float> {
        val (lx, ly) = toLocal(px, py)
        val hw = w / 2
        val hh = h / 2
        val inside = if (kind == ItemKind.Box) shapeHas(lx, ly, hw, hh) else abs(lx) <= hw && abs(ly) <= hh
        if (inside) return x to y
        val tx = if (abs(lx) > 0.0001f) hw / abs(lx) else Float.MAX_VALUE
        val ty = if (abs(ly) > 0.0001f) hh / abs(ly) else Float.MAX_VALUE
        val t = when {
            kind == ItemKind.Box && shape == Shape.Circle -> 1f / sqrt((lx / hw) * (lx / hw) + (ly / hh) * (ly / hh))
            kind == ItemKind.Box && shape == Shape.Diamond -> 1f / (abs(lx) / hw + abs(ly) / hh)
            kind == ItemKind.Box && customPoly -> polygonReach(lx, ly, hw, hh)
            kind == ItemKind.Box && shape == Shape.Triangle -> triangleReach(lx, ly, hw, hh)
            else -> min(tx, ty)
        }
        val len = hypot(lx, ly)
        val ex = lx * t + lx / len * gap
        val ey = ly * t + ly / len * gap
        return toWorld(ex, ey)
    }

    /** How far along (lx, ly) from the middle the triangle's edge is, as a multiple of (lx, ly). */
    private fun triangleReach(lx: Float, ly: Float, hw: Float, hh: Float): Float {
        var t = Float.MAX_VALUE
        if (ly > 0.0001f) t = min(t, hh / ly)
        val side = abs(lx) - hw * ly / (2 * hh)
        if (side > 0.0001f) t = min(t, (hw / 2) / side)
        return t
    }

    /** Whether its corners can be moved and rounded one by one: boxes, diamonds and triangles. */
    val hasPoints get() = kind == ItemKind.Box && shape != Shape.Circle

    /** Drawn from [polygon] with each corner's own roundness, rather than as a plain box. */
    val customPoly get() = hasPoints && (vertices.size >= 6 || vertexRound.any { it >= 0f })

    /** The shape's corners, as shares of its size from the middle, clockwise from the top. */
    fun polygon(): List<Pair<Float, Float>> {
        if (vertices.size >= 6) return vertices.chunked(2) { it[0] to it[1] }
        return when (shape) {
            Shape.Triangle -> listOf(0f to -0.5f, 0.5f to 0.5f, -0.5f to 0.5f)
            Shape.Diamond -> listOf(0f to -0.5f, 0.5f to 0f, 0f to 0.5f, -0.5f to 0f)
            else -> listOf(-0.5f to -0.5f, 0.5f to -0.5f, 0.5f to 0.5f, -0.5f to 0.5f)
        }
    }

    /** How round corner [i] of [polygon] is, on the board's scale. */
    fun roundAt(i: Int): Float = vertexRound.getOrNull(i)?.takeIf { it >= 0f } ?: cornerRadius()

    /** Each corner's roundness, in the order of [polygon]. */
    fun polygonRounds(): List<Float> = polygon().indices.map { roundAt(it) }

    /** Corner [i] of [polygon] on the board. */
    fun vertexWorld(i: Int): Pair<Float, Float> {
        val (u, v) = polygon()[i]
        return toWorld(u * w, v * h)
    }

    /**
     * Moves corner [i] to the board point ([px], [py]). The item's box grows or shrinks to hold
     * all the corners again, so the others stay where they are on the board.
     */
    fun withVertexAt(i: Int, px: Float, py: Float): Item {
        val local = polygon().map { (u, v) -> u * w to v * h }.toMutableList()
        local[i] = toLocal(px, py)
        val minX = local.minOf { it.first }
        val maxX = local.maxOf { it.first }
        val minY = local.minOf { it.second }
        val maxY = local.maxOf { it.second }
        val nw = max(maxX - minX, 1f)
        val nh = max(maxY - minY, 1f)
        val (cx, cy) = toWorld((minX + maxX) / 2, (minY + maxY) / 2)
        val norm = local.flatMap { (x, y) -> listOf((x - (minX + maxX) / 2) / nw, (y - (minY + maxY) / 2) / nh) }
        val rounds = if (vertexRound.isEmpty()) emptyList() else vertexRound
        return copy(x = cx, y = cy, w = nw, h = nh, vertices = norm, vertexRound = rounds)
    }

    /** Sets corner [i]'s own roundness; below 0 has it follow [corner] again. */
    fun withRoundAt(i: Int, r: Float): Item {
        val n = polygon().size
        val list = MutableList(n) { vertexRound.getOrNull(it) ?: -1f }
        list[i] = r
        return copy(vertexRound = if (list.all { it < 0f }) emptyList() else list)
    }

    /** Whether the normalized point (u, v) is inside the polygon of normalized corners [pts]. */
    private fun inPolygon(u: Float, v: Float, pts: List<Pair<Float, Float>>): Boolean {
        var inside = false
        var j = pts.size - 1
        for (k in pts.indices) {
            val (xi, yi) = pts[k]
            val (xj, yj) = pts[j]
            if ((yi > v) != (yj > v) && u < (xj - xi) * (v - yi) / (yj - yi) + xi) inside = !inside
            j = k
        }
        return inside
    }

    /** How far along (lx, ly) from the middle the moved-corner shape's edge is, as a multiple of (lx, ly). */
    private fun polygonReach(lx: Float, ly: Float, hw: Float, hh: Float): Float {
        val pts = polygon().map { (u, v) -> u * 2 * hw to v * 2 * hh }
        var best = Float.MAX_VALUE
        for (k in pts.indices) {
            val (ax, ay) = pts[k]
            val (bx, by) = pts[(k + 1) % pts.size]
            val ex = bx - ax
            val ey = by - ay
            val den = lx * ey - ly * ex
            if (abs(den) < 1e-6f) continue
            val t = (ax * ey - ay * ex) / den
            val s = (ax * ly - ay * lx) / den
            if (t > 0f && s >= 0f && s <= 1f) best = min(best, t)
        }
        return best
    }

    /** Whether it has corners to round. Lines and circles don't. */
    val hasCorners get() = !isLine && kind != ItemKind.Icon && kind != ItemKind.Draw && !(kind == ItemKind.Box && shape == Shape.Circle)

    /** The corners a kind gets until they're changed: slightly soft on notes, boxes and text, sharp on photos and frames. */
    private fun usualCorner(): Float = when (kind) {
        ItemKind.Sticky -> 4f
        ItemKind.Box, ItemKind.Text -> Defaults.BOX_CORNER
        else -> 0f
    }

    /** The corner radius it is drawn with, kept small enough to fit. */
    fun cornerRadius(): Float = (if (corner < 0f) usualCorner() else corner).coerceIn(0f, min(w, h) / 2)

    /** Whether a point (in the item's own frame) is inside a circle or diamond of half sizes [hw], [hh]. */
    private fun shapeHas(lx: Float, ly: Float, hw: Float, hh: Float): Boolean = if (customPoly) {
        hw > 0f && hh > 0f && inPolygon(lx / (2 * hw), ly / (2 * hh), polygon())
    } else when (shape) {
        Shape.Circle -> (lx / hw) * (lx / hw) + (ly / hh) * (ly / hh) <= 1f
        Shape.Diamond -> abs(lx) / hw + abs(ly) / hh <= 1f
        // Point at the top middle, base along the bottom.
        Shape.Triangle -> ly <= hh && ly >= -hh && abs(lx) <= hw * (ly + hh) / (2 * hh)
        else -> abs(lx) <= hw && abs(ly) <= hh
    }

    /**
     * True when the whole item sits inside the box (left, top, right, bottom). Whole items only,
     * so a box drawn over notes on a photo doesn't pick up the photo underneath.
     */
    fun insideOf(box: FloatArray): Boolean {
        val b = bounds()
        return b[0] >= box[0] && b[2] <= box[2] && b[1] >= box[1] && b[3] <= box[3]
    }

    /**
     * Drags the corner with signs ([sx], [sy]) (each -1 or 1) to the board point ([px], [py]),
     * keeping the opposite corner where it is. Text only gets wider or narrower and wraps.
     */
    fun resizeCorner(sx: Int, sy: Int, px: Float, py: Float): Item {
        val (ox, oy) = toWorld(-sx * w / 2, -sy * h / 2)
        val c = cos(-rad).toFloat()
        val s = sin(-rad).toFloat()
        val vx = (px - ox) * c - (py - oy) * s
        val vy = (px - ox) * s + (py - oy) * c
        var nw = max(Defaults.MIN_ITEM, sx * vx)
        var nh = max(Defaults.MIN_ITEM, sy * vy)
        if (kind == ItemKind.Text) {
            // Text changes only its width and wraps inside it; its size lives in Style.
            // The height follows the wrapped text, so the editor fits it afterwards.
            nw = max(nw, max(Defaults.MIN_ITEM, fontSize))
            nh = h
        } else if ((kind == ItemKind.Photo || kind == ItemKind.Icon || keepShape) && w > 0f && h > 0f) {
            // Photos, and items with their shape locked, keep their proportions.
            val scale = max(max(nw / w, nh / h), Defaults.MIN_ITEM / minOf(w, h))
            nw = w * scale
            nh = h * scale
        } else if (snapsSquare) {
            val (a, b) = squareSnap(nw, nh)
            nw = a
            nh = b
        }
        val moved = copy(w = nw, h = nh, x = ox, y = oy)
        val (cx, cy) = moved.toWorld(sx * nw / 2, sy * nh / 2)
        return moved.copy(x = cx, y = cy)
    }

    /**
     * The item made [s] times bigger around the board point ([ax], [ay]), as when a group is
     * sized: it keeps its shape and its place in the group, and its text grows with it.
     */
    fun scaledFrom(ax: Float, ay: Float, s: Float): Item = copy(
        x = ax + (x - ax) * s,
        y = ay + (y - ay) * s,
        w = w * s,
        h = h * s,
        fontSize = (fontSize * s).coerceIn(Defaults.MIN_TEXT, Defaults.MAX_TEXT),
        titleSize = titleSize * s,
        corner = if (corner > 0f) corner * s else corner,
    )

    /**
     * The whole picture behind a photo, in the photo's own coordinates: left, top, width, height.
     * Only the [crop] part of it shows.
     */
    fun fullPicture(): FloatArray {
        val fw = w / crop.width
        val fh = h / crop.height
        return floatArrayOf(-w / 2 - crop.l * fw, -h / 2 - crop.t * fh, fw, fh)
    }

    /** Shows another part of the picture. What stays visible stays where it is on the board. */
    fun withCrop(next: Crop): Item {
        if (next == crop) return this
        val (fl, ft, fw, fh) = fullPicture().let { listOf(it[0], it[1], it[2], it[3]) }
        val cx = fl + (next.l + next.r) / 2 * fw
        val cy = ft + (next.t + next.b) / 2 * fh
        val (nx, ny) = toWorld(cx, cy)
        return copy(x = nx, y = ny, w = next.width * fw, h = next.height * fh, crop = next)
    }

    /** Turns the item so its top points at the board point, snapping to straight angles nearby. */
    fun rotateToward(px: Float, py: Float): Item {
        if (!kind.turns) return this
        val deg = Math.toDegrees(atan2((py - y).toDouble(), (px - x).toDouble())).toFloat() + 90f
        return copy(rotation = Angles.snap(deg))
    }

    /** Shapes that pull to a true square when drawn or sized close to one. */
    val snapsSquare get() = kind == ItemKind.Box || kind == ItemKind.Sticky || kind == ItemKind.Frame

    /** True when the item is a true square (or circle), as near as the eye can tell. */
    val isSquare get() = w > 0f && h > 0f && abs(w - h) <= 0.005f * max(w, h)

    /** This item turned by [deg] more, landing exactly on a standard angle when close to one. */
    fun turnedBy(deg: Float): Item = if (!kind.turns) this else copy(rotation = Angles.snap(rotation + deg))

    /** This item made a true square around its middle, using the longer side. */
    fun squared(): Item {
        if (!snapsSquare) return this
        val side = max(w, h)
        return copy(w = side, h = side)
    }
}

private fun segmentDistance(px: Float, py: Float, a: Pair<Float, Float>, b: Pair<Float, Float>): Float {
    val dx = b.first - a.first
    val dy = b.second - a.second
    val len2 = dx * dx + dy * dy
    val t = if (len2 < 0.0001f) 0f else (((px - a.first) * dx + (py - a.second) * dy) / len2).coerceIn(0f, 1f)
    return hypot(px - (a.first + t * dx), py - (a.second + t * dy))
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
    /** The smallest an item can be sized to, in board units. */
    const val MIN_ITEM = 2f
    /** Width and height closer than this share of the longer side pull to a true square. */
    const val SQUARE_PULL = 0.06f
    const val BOX_STROKE = 4f
    const val BOX_CORNER = 3f
    const val CORNER_AUTO = -1f
    const val MAX_CORNER = 60f
    const val STICKY_PADDING = 14f
    const val STICKY_TEXT = 22f
    const val STICKY_BORDER = 3f
    const val MAX_BORDER = 24f
    /** New photos fit in a square this big. */
    const val PHOTO_SIZE = 360f
    /** A new icon's width and height. */
    const val ICON_SIZE = 96f
    const val PHOTO_GAP = 24f
    /** How wide a new stitch is on the board: about a phone screen. */
    const val STITCH_WIDTH = 200f
    /** How wide a new collage is on the board. */
    const val COLLAGE_WIDTH = 320f
    /** How tall a new stitch across starts on the board. */
    const val STITCH_HEIGHT = 400f
    const val FRAME_BORDER = 1.5f
    const val FRAME_TITLE_SIZE = 15f
    const val MIN_TITLE = 10f
    const val MAX_TITLE = 72f
    /** Room left around what sits on a frame when it fits itself to it. */
    const val FIT_PAD = 24f
    const val FRAME_EDGE_TOUCH = 10f
    const val LINE_STROKE = 3f
    /** How thick new pencil strokes are, until another thickness is picked. */
    const val PEN_WIDTH = 4f
    /** A free-form frame made with a tap instead of a drag. */
    const val FREE_FRAME_W = 400f
    const val FREE_FRAME_H = 300f
    /** Extra room around a line for a finger. */
    const val LINE_TOUCH = 10f
    /** A tap with the arrow tool makes one this long. */
    const val LINE_LENGTH = 160f
    /** Space between an attached end and the item's edge. */
    const val ATTACH_GAP = 6f
}

/** Style values shared by items: color sentinels and the font list. */
object Look {
    /** Follow the item's older color settings. Not a real color: its alpha is 0. */
    const val AUTO = 1L
    /** No color at all. */
    const val NONE = 0L
    /** The thin gray edge around frames. */
    const val FRAME_EDGE = 0xFFC9C6D6

    val fonts = listOf("Sans", "Serif", "Mono", "Script")
    val alignNames = listOf("Left", "Center", "Right")

    /** Black or white, whichever reads better on [argb]. */
    fun readableOn(argb: Long): Long {
        if (argb == NONE) return Palette.argb[Palette.BLACK]
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        fun lin(c: Double) = if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        val lum = 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
        return if (lum < 0.45) 0xFFFFFFFF else Palette.argb[Palette.BLACK]
    }

    /** "#RRGGBB" for an opaque color. */
    fun hex(argb: Long) = "#%06X".format(argb and 0xFFFFFF)

    /** Reads "RRGGBB" or "#RRGGBB" as an opaque color, or null. */
    fun parseHex(text: String): Long? {
        val t = text.trim().removePrefix("#")
        if (t.length != 6 || t.any { it.lowercaseChar() !in "0123456789abcdef" }) return null
        return 0xFF000000L or t.toLong(16)
    }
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
        ItemKind.Photo -> WHITE
        ItemKind.Frame -> WHITE
        ItemKind.Line -> BLACK
        ItemKind.Icon -> BLACK
        ItemKind.Draw -> BLACK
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

/**
 * Puts every attached line end back on the edge of the item it's attached to, aimed at the
 * other end. An end whose item is gone stays where it is and lets go.
 */
fun routeLines(items: List<Item>): List<Item> {
    if (items.none { it.isLine && (it.fromId.isNotEmpty() || it.toId.isNotEmpty()) }) return items
    val targets = HashMap<String, Item>(items.size)
    for (it in items) if (!it.isLine) targets[it.id] = it
    return items.map { line ->
        if (!line.isLine || (line.fromId.isEmpty() && line.toId.isEmpty())) return@map line
        val from = targets[line.fromId]
        val to = targets[line.toId]
        var (ax, ay) = line.lineStart()
        var (bx, by) = line.lineEnd()
        var vertical = line.vertical
        if (line.route == Route.Straight) {
            when {
                from != null && to != null -> {
                    val a = from.edgeToward(to.x, to.y)
                    val b = to.edgeToward(from.x, from.y)
                    ax = a.first; ay = a.second; bx = b.first; by = b.second
                }
                from != null -> from.edgeToward(bx, by).let { ax = it.first; ay = it.second }
                to != null -> to.edgeToward(ax, ay).let { bx = it.first; by = it.second }
            }
        } else if (from != null || to != null) {
            // Curved and angled lines leave and arrive at the middle of the sides that face each other.
            val fb = from?.bounds() ?: floatArrayOf(ax, ay, ax, ay)
            val tb = to?.bounds() ?: floatArrayOf(bx, by, bx, by)
            val gapX = max(tb[0] - fb[2], fb[0] - tb[2])
            val gapY = max(tb[1] - fb[3], fb[1] - tb[3])
            vertical = gapY > gapX
            if (from != null) sideMiddle(fb, tb, vertical).let { ax = it.first; ay = it.second }
            if (to != null) sideMiddle(tb, fb, vertical).let { bx = it.first; by = it.second }
        }
        val moved = line.withEnds(ax, ay, bx, by)
        moved.copy(fromId = if (from == null) "" else line.fromId, toId = if (to == null) "" else line.toId, vertical = vertical)
    }
}

/** The middle of the side of [b] (left, top, right, bottom) that faces [other], a little gap outside it. */
private fun sideMiddle(b: FloatArray, other: FloatArray, vertical: Boolean): Pair<Float, Float> {
    val cx = (b[0] + b[2]) / 2
    val cy = (b[1] + b[3]) / 2
    val ox = (other[0] + other[2]) / 2
    val oy = (other[1] + other[3]) / 2
    val gap = Defaults.ATTACH_GAP
    return if (vertical) {
        cx to if (oy >= cy) b[3] + gap else b[1] - gap
    } else {
        (if (ox >= cx) b[2] + gap else b[0] - gap) to cy
    }
}

/** What an export takes in, in board units (left, top, right, bottom): the items and frame names. */
fun exportBounds(items: List<Item>, pad: Float = 32f): FloatArray? {
    val b = itemsBounds(items) ?: return null
    for (it in items) if (it.kind == ItemKind.Frame) b[1] = min(b[1], it.y - it.h / 2 - it.titleSpace())
    return floatArrayOf(b[0] - pad, b[1] - pad, b[2] + pad, b[3] + pad)
}

/** [w] and [h] made equal (the longer side) when they're within [Defaults.SQUARE_PULL] of each other. */
fun squareSnap(w: Float, h: Float): Pair<Float, Float> {
    val big = max(w, h)
    return if (big > 0f && abs(w - h) <= Defaults.SQUARE_PULL * big) big to big else w to h
}

/**
 * A pencil stroke through the board points [pts], [width] thick, in [argb]. The item's box is
 * the points' bounds with half the thickness around them, so the round ends fit inside it.
 */
fun strokeItem(id: String, pts: List<Pair<Float, Float>>, argb: Long, width: Float): Item {
    val l = pts.minOf { it.first }
    val t = pts.minOf { it.second }
    val r = pts.maxOf { it.first }
    val b = pts.maxOf { it.second }
    val w = (r - l) + width
    val h = (b - t) + width
    val cx = (l + r) / 2
    val cy = (t + b) / 2
    val norm = ArrayList<Float>(pts.size * 2)
    for ((px, py) in pts) {
        norm += (px - cx) / w
        norm += (py - cy) / h
    }
    return Item(
        id = id, kind = ItemKind.Draw, x = cx, y = cy, w = w, h = h,
        color = Palette.BLACK, strokeArgb = argb, strokeWidth = width, points = norm,
    )
}


/**
 * What sits inside [frame]: the items in front of it with their middle on it. Lines attached to
 * items follow their items instead.
 */
fun insideFrame(frame: Item, list: List<Item>): List<Item> {
    if (frame.kind != ItemKind.Frame) return emptyList()
    val at = list.indexOfFirst { it.id == frame.id }
    if (at < 0) return emptyList()
    return list.drop(at + 1).filter {
        frame.covers(it.x, it.y) && !(it.isLine && (it.fromId.isNotEmpty() || it.toId.isNotEmpty()))
    }
}

/**
 * For each item inside a clipped frame, the board area it shows in (left, top, right, bottom):
 * the frame's edges, or where nested clipped frames overlap. Empty when nothing clips.
 */
fun clipAreas(list: List<Item>): Map<String, FloatArray> {
    if (list.none { it.kind == ItemKind.Frame && it.clip }) return emptyMap()
    val out = HashMap<String, FloatArray>()
    for (f in list) {
        if (f.kind != ItemKind.Frame || !f.clip) continue
        val r = floatArrayOf(f.x - f.w / 2, f.y - f.h / 2, f.x + f.w / 2, f.y + f.h / 2)
        for (c in insideFrame(f, list)) {
            val was = out[c.id]
            out[c.id] = if (was == null) r.copyOf() else floatArrayOf(maxOf(was[0], r[0]), maxOf(was[1], r[1]), minOf(was[2], r[2]), minOf(was[3], r[3]))
        }
    }
    return out
}

/** Items not shown: hidden ones, and whatever sits inside a hidden frame. */
fun hiddenIds(list: List<Item>): Set<String> {
    if (list.none { it.hidden }) return emptySet()
    val out = HashSet<String>()
    for (it in list) if (it.hidden) {
        out += it.id
        if (it.kind == ItemKind.Frame) insideFrame(it, list).forEach { c -> out += c.id }
    }
    return out
}


/** Who named a frame or photo. */
object NameBy {
    /** Cudo's own name, like "Frame 5". */
    const val STOCK = 0
    /** The helper chose it; a sparkle shows beside it until you rename it. */
    const val HELPER = 1
    /** You typed or picked it; the helper never changes it. */
    const val YOU = 2
}

private val STOCK_FRAME = Regex("Frame( \\d+)?")
