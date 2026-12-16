package com.emilioeh.cudo.model

import kotlinx.serialization.Serializable

/**
 * One screenshot in a stitch: its picture in the board's photos folder, and how much of it is
 * kept along the stitch, from [start] (0) to [end] (1). For a stitch down that's from its top to
 * its bottom; for a stitch across, from its left to its right. Trimming hides the bits that
 * repeat between screenshots, like the status bar and a header.
 */
@Serializable
data class StitchPart(
    val src: String,
    val start: Float = 0f,
    val end: Float = 1f,
    /** Quarter turns clockwise, so a screenshot can be stitched the way it should face. */
    val turns: Int = 0,
) {
    val kept get() = end - start

    /** Turned another quarter clockwise. Trims start over, since the sides have moved. */
    fun turnedOnce() = copy(turns = (turns + 1) % 4, start = 0f, end = 1f)

    /** A picture [w] by [h] as this part faces it: sideways turns swap the sides. */
    fun facing(w: Int, h: Int) = if (turns % 2 == 1) h to w else w to h

    /** Moves the start trim, keeping at least [MIN_KEEP] of the picture. */
    fun withStart(s: Float) = copy(start = s.coerceIn(0f, end - MIN_KEEP))

    /** Moves the end trim, keeping at least [MIN_KEEP] of the picture. */
    fun withEnd(e: Float) = copy(end = e.coerceIn(start + MIN_KEEP, 1f))

    /** No trims. */
    fun untrimmed() = copy(start = 0f, end = 1f)

    companion object {
        const val MIN_KEEP = 0.05f
    }
}

/**
 * How the pictures of a stitch fit together. Down, they're all as wide as each other, one under
 * the next. Across, they're all as tall as each other, one beside the next.
 */
object StitchMath {
    /**
     * Each part's kept length along the stitch, in pixels, once its other side is [side]: its
     * height when [across] is false and every part is [side] wide, else its width when every
     * part is [side] tall.
     */
    fun lengths(parts: List<StitchPart>, sizes: List<Pair<Int, Int>>, side: Int, across: Boolean = false): List<Int> =
        parts.zip(sizes) { p, (w, h) ->
            val along = if (across) w else h
            val other = if (across) h else w
            val scaled = along.toDouble() * side / other.coerceAtLeast(1)
            (scaled * p.kept).toInt().coerceAtLeast(1)
        }

    /**
     * The stitched picture's side that all parts share (width down, height across): as big as the
     * biggest screenshot's, but smaller if the whole thing would be more than [maxPixels] pixels.
     */
    fun side(parts: List<StitchPart>, sizes: List<Pair<Int, Int>>, maxPixels: Long, across: Boolean = false): Int {
        var side = sizes.maxOfOrNull { if (across) it.second else it.first }?.coerceAtLeast(1) ?: 1
        while (side > 64) {
            val total = lengths(parts, sizes, side, across).sum().toLong() * side
            if (total <= maxPixels) break
            side = (side * 0.9f).toInt()
        }
        return side
    }

    /** The order for photos picked on the board: top to bottom then left to right, or the other way across. */
    fun order(items: List<Item>, across: Boolean = false): List<Item> =
        if (across) {
            items.sortedWith(compareBy({ it.x - it.w / 2 }, { it.y }))
        } else {
            items.sortedWith(compareBy({ it.y - it.h / 2 }, { it.x }))
        }

    /** Whether photos laid out like [items] read across (side by side) rather than down. */
    fun looksAcross(items: List<Item>): Boolean {
        if (items.size < 2) return false
        val xs = items.map { it.x }
        val ys = items.map { it.y }
        val spreadX = (xs.max() - xs.min()) / items.maxOf { it.w }.coerceAtLeast(1f)
        val spreadY = (ys.max() - ys.min()) / items.maxOf { it.h }.coerceAtLeast(1f)
        return spreadX > spreadY
    }
}
