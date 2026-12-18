package com.emilioeh.cudo.model

import kotlin.math.max
import kotlin.math.roundToInt

/** Choosing what goes into an export, kept apart from drawing so it can be checked on its own. */
object ExportPick {
    /**
     * The picked items in board order, back to front. A line that isn't picked comes along when
     * both its ends are attached to picked items, so arrows between them aren't lost.
     */
    fun picked(items: List<Item>, ids: Set<String>): List<Item> =
        items.filter { item ->
            item.id in ids ||
                (item.isLine && item.fromId in ids && item.toId in ids)
        }

    /** The board's frames in reading order: top row first, left to right within a row. */
    fun framesInOrder(items: List<Item>): List<Item> {
        val frames = items.filter { it.kind == ItemKind.Frame }
        if (frames.size < 2) return frames
        val row = max(1f, frames.minOf { it.h } / 2)
        return frames.sortedWith(
            compareBy<Item> { ((it.y - it.h / 2) / row).roundToInt() }.thenBy { it.x - it.w / 2 },
        )
    }

    /** Each frame's edges as left, top, right, bottom, in reading order: one PDF page each. */
    fun framePages(items: List<Item>): List<FloatArray> =
        framesInOrder(items).map { floatArrayOf(it.x - it.w / 2, it.y - it.h / 2, it.x + it.w / 2, it.y + it.h / 2) }
}
