package com.emilioeh.cudo.model

import kotlinx.serialization.Serializable

/**
 * One screenshot in a stitch: its picture in the board's photos folder, and how much of it is
 * kept, as parts of its height from the top (0) to the bottom (1). Trimming hides the bits
 * that repeat between screenshots, like the status bar and a header.
 */
@Serializable
data class StitchPart(
    val src: String,
    val top: Float = 0f,
    val bottom: Float = 1f,
) {
    val kept get() = bottom - top

    /** Moves the top trim, keeping at least [MIN_KEEP] of the picture. */
    fun withTop(t: Float) = copy(top = t.coerceIn(0f, bottom - MIN_KEEP))

    /** Moves the bottom trim, keeping at least [MIN_KEEP] of the picture. */
    fun withBottom(b: Float) = copy(bottom = b.coerceIn(top + MIN_KEEP, 1f))

    companion object {
        const val MIN_KEEP = 0.05f
    }
}

/** How the pictures of a stitch fit together: all as wide as [width], one under the next. */
object StitchMath {
    /** Each part's kept height in pixels once it's [width] wide, given its picture's size. */
    fun heights(parts: List<StitchPart>, sizes: List<Pair<Int, Int>>, width: Int): List<Int> =
        parts.zip(sizes) { p, (w, h) ->
            val scaled = h.toDouble() * width / w.coerceAtLeast(1)
            (scaled * p.kept).toInt().coerceAtLeast(1)
        }

    /**
     * How wide to make the stitched picture: as wide as the widest screenshot, but narrower if
     * the whole thing would be more than [maxPixels] pixels.
     */
    fun width(parts: List<StitchPart>, sizes: List<Pair<Int, Int>>, maxPixels: Long): Int {
        var width = sizes.maxOfOrNull { it.first }?.coerceAtLeast(1) ?: 1
        while (width > 64) {
            val total = heights(parts, sizes, width).sum().toLong() * width
            if (total <= maxPixels) break
            width = (width * 0.9f).toInt()
        }
        return width
    }

    /** The order for photos picked on the board: top to bottom, then left to right. */
    fun order(items: List<Item>): List<Item> = items.sortedWith(compareBy({ it.y - it.h / 2 }, { it.x }))
}
