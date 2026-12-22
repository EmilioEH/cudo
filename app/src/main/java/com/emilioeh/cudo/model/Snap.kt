package com.emilioeh.cudo.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A red line showing that an edge or middle lines up with another item's, in board units. */
data class Guide(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

/**
 * A measured distance between two edges, in board units. [equal] marks gaps that match another
 * gap beside them, which show pink instead of red.
 */
data class Gap(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val equal: Boolean = false) {
    val length: Float get() = abs(x2 - x1) + abs(y2 - y1)
    val label: String get() = length.roundToInt().toString()
}

/** What shows over the board while something is dragged or measured. */
data class SnapView(
    val guides: List<Guide> = emptyList(),
    val gaps: List<Gap> = emptyList(),
    /** The item being measured to, outlined in red, as [left, top, right, bottom]. */
    val target: List<Float>? = null,
) {
    val isEmpty: Boolean get() = guides.isEmpty() && gaps.isEmpty()
}

/** Where a moved box ends up once it has snapped, and what lined it up. */
data class Snapped(val dx: Float, val dy: Float, val guides: List<Guide>)

/**
 * Lining items up while they move. A box is [left, top, right, bottom] on the board. Nearby items'
 * edges and middles win over the dot grid; the grid takes the box's top-left corner.
 */
object Snap {
    private fun xs(b: FloatArray) = floatArrayOf(b[0], (b[0] + b[2]) / 2f, b[2])
    private fun ys(b: FloatArray) = floatArrayOf(b[1], (b[1] + b[3]) / 2f, b[3])

    /** Where [box] would snap to among [others], within [reach] board units, else to the [grid]. */
    fun move(box: FloatArray, others: List<FloatArray>, grid: Float, reach: Float): Snapped {
        val dx = toItems(xs(box), others.map { xs(it) }, reach)
            ?: equalGap(box, others, reach, horizontal = true)
            ?: toGrid(box[0], grid)
        val dy = toItems(ys(box), others.map { ys(it) }, reach)
            ?: equalGap(box, others, reach, horizontal = false)
            ?: toGrid(box[1], grid)
        val moved = floatArrayOf(box[0] + dx, box[1] + dy, box[2] + dx, box[3] + dy)
        return Snapped(dx, dy, guides(moved, others))
    }

    /** Where a dragged edge at [at] snaps: to other items' edges or middles on the same axis, else the grid. */
    fun edge(at: Float, others: List<FloatArray>, grid: Float, reach: Float, horizontal: Boolean): Float {
        val lines = others.flatMap { (if (horizontal) xs(it) else ys(it)).toList() }
        val near = lines.minByOrNull { abs(it - at) }
        if (near != null && abs(near - at) <= reach) return near
        return if (grid > 0f) (at / grid).roundToInt() * grid else at
    }

    private fun toItems(mine: FloatArray, theirs: List<FloatArray>, reach: Float): Float? {
        var best: Float? = null
        for (t in theirs) for (a in mine) for (b in t) {
            val d = b - a
            if (abs(d) <= reach && (best == null || abs(d) < abs(best))) best = d
        }
        return best
    }

    private fun toGrid(at: Float, grid: Float): Float = if (grid > 0f) (at / grid).roundToInt() * grid - at else 0f

    /** Centers [box] between its two nearest neighbours on one axis when their gaps nearly match. */
    private fun equalGap(box: FloatArray, others: List<FloatArray>, reach: Float, horizontal: Boolean): Float? {
        val (before, after) = neighbours(box, others, horizontal)
        if (before == null || after == null) return null
        val g1 = if (horizontal) box[0] - before[2] else box[1] - before[3]
        val g2 = if (horizontal) after[0] - box[2] else after[1] - box[3]
        val d = (g2 - g1) / 2f
        return if (abs(d) <= reach) d else null
    }

    /** The nearest items before and after [box] on one axis that overlap it on the other. */
    private fun neighbours(box: FloatArray, others: List<FloatArray>, horizontal: Boolean): Pair<FloatArray?, FloatArray?> {
        fun overlaps(o: FloatArray) = if (horizontal) o[1] < box[3] && o[3] > box[1] else o[0] < box[2] && o[2] > box[0]
        val near = others.filter { overlaps(it) }
        val before = near.filter { if (horizontal) it[2] <= box[0] else it[3] <= box[1] }
            .maxByOrNull { if (horizontal) it[2] else it[3] }
        val after = near.filter { if (horizontal) it[0] >= box[2] else it[1] >= box[3] }
            .minByOrNull { if (horizontal) it[0] else it[1] }
        return before to after
    }

    /**
     * Red lines for every edge or middle of [box] that lines up exactly with one of [others]. An
     * edge line runs the whole way along the items; a middle line only crosses the gaps between
     * them, so it never runs through what's written on them.
     */
    fun guides(box: FloatArray, others: List<FloatArray>): List<Guide> {
        val out = ArrayList<Guide>()
        val bx = xs(box)
        for ((k, a) in bx.withIndex()) {
            val hits = others.filter { o -> xs(o).any { abs(it - a) < 0.5f } }
            if (hits.isEmpty()) continue
            val boxes = (hits + listOf(box)).sortedBy { it[1] }
            if (k == 1) {
                for (i in 0 until boxes.size - 1) {
                    val from = boxes[i][3]
                    val to = boxes[i + 1][1]
                    if (to > from) out += Guide(a, from, a, to)
                }
            } else {
                out += Guide(a, boxes.minOf { it[1] }, a, boxes.maxOf { it[3] })
            }
        }
        val by = ys(box)
        for ((k, a) in by.withIndex()) {
            val hits = others.filter { o -> ys(o).any { abs(it - a) < 0.5f } }
            if (hits.isEmpty()) continue
            val boxes = (hits + listOf(box)).sortedBy { it[0] }
            if (k == 1) {
                for (i in 0 until boxes.size - 1) {
                    val from = boxes[i][2]
                    val to = boxes[i + 1][0]
                    if (to > from) out += Guide(from, a, to, a)
                }
            } else {
                out += Guide(boxes.minOf { it[0] }, a, boxes.maxOf { it[2] }, a)
            }
        }
        return out
    }

    /**
     * The gaps from [box] to the nearest item on each side, or to the inside of the [frame] it sits
     * on where no item is nearer. Gaps that match the one across from them are [Gap.equal].
     */
    fun gaps(box: FloatArray, others: List<FloatArray>, frame: FloatArray? = null): List<Gap> {
        val (left, right) = neighbours(box, others, horizontal = true)
        val (above, below) = neighbours(box, others, horizontal = false)
        val midY = { o: FloatArray -> (max(box[1], o[1]) + min(box[3], o[3])) / 2f }
        val midX = { o: FloatArray -> (max(box[0], o[0]) + min(box[2], o[2])) / 2f }
        val cy = (box[1] + box[3]) / 2f
        val cx = (box[0] + box[2]) / 2f
        val l = left?.let { Gap(it[2], midY(it), box[0], midY(it)) } ?: frame?.let { Gap(it[0], cy, box[0], cy) }
        val r = right?.let { Gap(box[2], midY(it), it[0], midY(it)) } ?: frame?.let { Gap(box[2], cy, it[2], cy) }
        val t = above?.let { Gap(midX(it), it[3], midX(it), box[1]) } ?: frame?.let { Gap(cx, it[1], cx, box[1]) }
        val b = below?.let { Gap(midX(it), box[3], midX(it), it[1]) } ?: frame?.let { Gap(cx, box[3], cx, it[3]) }
        fun same(a: Gap?, c: Gap?) = a != null && c != null && abs(a.length - c.length) < 0.5f
        val eqX = same(l, r)
        val eqY = same(t, b)
        return listOfNotNull(
            l?.copy(equal = eqX), r?.copy(equal = eqX),
            t?.copy(equal = eqY), b?.copy(equal = eqY),
        ).filter { it.length >= 0.5f }
    }

    /** The distances between two items: across, down, or both when they sit corner to corner. */
    fun measure(a: FloatArray, b: FloatArray): List<Gap> {
        val out = ArrayList<Gap>()
        val overlapY = a[1] < b[3] && a[3] > b[1]
        val overlapX = a[0] < b[2] && a[2] > b[0]
        val y = if (overlapY) (max(a[1], b[1]) + min(a[3], b[3])) / 2f else (a[1] + a[3]) / 2f
        val x = if (overlapX) (max(a[0], b[0]) + min(a[2], b[2])) / 2f else (a[0] + a[2]) / 2f
        when {
            b[0] >= a[2] -> out += Gap(a[2], y, b[0], y)
            a[0] >= b[2] -> out += Gap(b[2], y, a[0], y)
        }
        when {
            b[1] >= a[3] -> out += Gap(x, a[3], x, b[1])
            a[1] >= b[3] -> out += Gap(x, b[3], x, a[1])
        }
        return out
    }
}
