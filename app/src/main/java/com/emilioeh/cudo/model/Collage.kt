package com.emilioeh.cudo.model

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min

/**
 * One photo in a collage cell. The photo always fills its cell; [zoom] (1 or more) shows it
 * closer, and [panX] and [panY] (-1 to 1) slide it, 0 being the middle.
 */
@Serializable
data class CollageCell(
    val src: String,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
) {
    fun reset() = copy(zoom = 1f, panX = 0f, panY = 0f)
}

/** The collage's outline: its width over its height. */
@Serializable
enum class CollageShape(val label: String, val ratio: Float) {
    Square("Square", 1f),
    Portrait("Portrait", 4f / 5f),
    Landscape("Landscape", 3f / 2f),
    Tall("Tall", 9f / 16f),
}

/**
 * How cells are laid out: each cell's left, top, right and bottom as parts of the whole (0 to 1).
 */
enum class CollageLayout(val label: String, val cells: List<FloatArray>) {
    TwoSide("2 side by side", listOf(f(0f, 0f, .5f, 1f), f(.5f, 0f, 1f, 1f))),
    TwoStacked("2 stacked", listOf(f(0f, 0f, 1f, .5f), f(0f, .5f, 1f, 1f))),
    ThreeBigLeft("3, big left", listOf(f(0f, 0f, .5f, 1f), f(.5f, 0f, 1f, .5f), f(.5f, .5f, 1f, 1f))),
    ThreeBigTop("3, big top", listOf(f(0f, 0f, 1f, .5f), f(0f, .5f, .5f, 1f), f(.5f, .5f, 1f, 1f))),
    ThreeColumns("3 in a row", listOf(f(0f, 0f, 1f / 3, 1f), f(1f / 3, 0f, 2f / 3, 1f), f(2f / 3, 0f, 1f, 1f))),
    FourGrid("4 grid", listOf(f(0f, 0f, .5f, .5f), f(.5f, 0f, 1f, .5f), f(0f, .5f, .5f, 1f), f(.5f, .5f, 1f, 1f))),
    FourBigTop("4, big top", listOf(f(0f, 0f, 1f, .6f), f(0f, .6f, 1f / 3, 1f), f(1f / 3, .6f, 2f / 3, 1f), f(2f / 3, .6f, 1f, 1f))),
    SixTall("6, 2 across", listOf(
        f(0f, 0f, .5f, 1f / 3), f(.5f, 0f, 1f, 1f / 3),
        f(0f, 1f / 3, .5f, 2f / 3), f(.5f, 1f / 3, 1f, 2f / 3),
        f(0f, 2f / 3, .5f, 1f), f(.5f, 2f / 3, 1f, 1f),
    )),
    SixWide("6, 3 across", listOf(
        f(0f, 0f, 1f / 3, .5f), f(1f / 3, 0f, 2f / 3, .5f), f(2f / 3, 0f, 1f, .5f),
        f(0f, .5f, 1f / 3, 1f), f(1f / 3, .5f, 2f / 3, 1f), f(2f / 3, .5f, 1f, 1f),
    )),
    ;

    val count get() = cells.size

    companion object {
        /** The layout to start with for this many photos. */
        fun forCount(n: Int): CollageLayout = when {
            n <= 2 -> TwoSide
            n == 3 -> ThreeBigLeft
            n <= 5 -> FourGrid
            else -> SixTall
        }
    }
}

private fun f(l: Float, t: Float, r: Float, b: Float) = floatArrayOf(l, t, r, b)

/** A collage: its photos in order, how they're laid out, and how it looks. */
@Serializable
data class Collage(
    val cells: List<CollageCell> = emptyList(),
    val layout: String = CollageLayout.TwoSide.name,
    val shape: CollageShape = CollageShape.Square,
    /** Space between and around the photos, as a part of the collage's shorter side. */
    val gap: Float = 0.02f,
    /** How round each photo's corners are, as a part of the collage's shorter side. */
    val corner: Float = 0f,
    /** The color behind the photos, as ARGB. */
    val background: Long = 0xFFFFFFFF,
) {
    val layoutKind: CollageLayout get() = CollageLayout.entries.firstOrNull { it.name == layout } ?: CollageLayout.TwoSide

    /** The photos that show: as many as the layout has cells. */
    val shown: List<CollageCell> get() = cells.take(layoutKind.count)

    companion object {
        const val MAX_GAP = 0.08f
        const val MAX_CORNER = 0.12f
        const val MAX_ZOOM = 5f

        fun of(srcs: List<String>) = Collage(
            cells = srcs.map { CollageCell(it) },
            layout = CollageLayout.forCount(srcs.size).name,
            shape = if (srcs.size >= 6) CollageShape.Portrait else CollageShape.Square,
        )
    }
}

/** The arithmetic behind a collage, shared by the screen that edits it and the picture it makes. */
object CollageMath {
    /** The size of a collage [shape] whose longer side is [long]. */
    fun size(shape: CollageShape, long: Float): Pair<Float, Float> =
        if (shape.ratio >= 1f) long to long / shape.ratio else long * shape.ratio to long

    /**
     * Where each cell of [layout] sits in a [w] by [h] collage, as left, top, right, bottom,
     * with [gap] (a part of the shorter side) between the cells and around the edge.
     */
    fun cells(layout: CollageLayout, w: Float, h: Float, gap: Float): List<FloatArray> {
        val g = gap * min(w, h)
        return layout.cells.map { c ->
            // Outside edges get a whole gap; edges shared with another cell get half each.
            fun edge(v: Float) = if (v <= 0.0001f || v >= 0.9999f) g else g / 2
            floatArrayOf(
                c[0] * w + edge(c[0]),
                c[1] * h + edge(c[1]),
                c[2] * w - edge(c[2]),
                c[3] * h - edge(c[3]),
            )
        }
    }

    /**
     * The part of a [pw] by [ph] photo that shows in a cell [cw] by [ch], as left, top, right,
     * bottom parts of the photo (0 to 1). The photo fills the cell, then [cell]'s zoom and pan apply.
     */
    fun source(cell: CollageCell, pw: Float, ph: Float, cw: Float, ch: Float): FloatArray {
        if (pw <= 0f || ph <= 0f || cw <= 0f || ch <= 0f) return floatArrayOf(0f, 0f, 1f, 1f)
        val s = max(cw / pw, ch / ph) * cell.zoom.coerceIn(1f, Collage.MAX_ZOOM)
        // How much of the photo shows, as parts of it.
        val sw = (cw / s / pw).coerceAtMost(1f)
        val sh = (ch / s / ph).coerceAtMost(1f)
        val l = (1f - sw) * (cell.panX.coerceIn(-1f, 1f) + 1f) / 2f
        val t = (1f - sh) * (cell.panY.coerceIn(-1f, 1f) + 1f) / 2f
        return floatArrayOf(l, t, l + sw, t + sh)
    }

    /**
     * The cell after a finger slides it by [dx], [dy] screen pixels and pinches by [zoomBy], for a
     * [pw] by [ph] photo in a cell [cw] by [ch] pixels on screen. The photo follows the finger.
     */
    fun moved(cell: CollageCell, pw: Float, ph: Float, cw: Float, ch: Float, dx: Float, dy: Float, zoomBy: Float): CollageCell {
        val zoom = (cell.zoom * zoomBy).coerceIn(1f, Collage.MAX_ZOOM)
        val s = max(cw / pw, ch / ph) * zoom
        // The photo's spare room past the cell on each axis, in screen pixels.
        val ex = pw * s - cw
        val ey = ph * s - ch
        // A pan of 2 moves across all the spare room; dragging right shows more of the left.
        val px = if (ex > 0.5f) (cell.panX - 2f * dx / ex).coerceIn(-1f, 1f) else 0f
        val py = if (ey > 0.5f) (cell.panY - 2f * dy / ey).coerceIn(-1f, 1f) else 0f
        return cell.copy(zoom = zoom, panX = px, panY = py)
    }

    /** The cell of [layout] at the point [x], [y] in a [w] by [h] collage, or null in a gap. */
    fun cellAt(layout: CollageLayout, w: Float, h: Float, gap: Float, x: Float, y: Float): Int? =
        cells(layout, w, h, gap).indexOfFirst { x >= it[0] && x <= it[2] && y >= it[1] && y <= it[3] }.takeIf { it >= 0 }
}
