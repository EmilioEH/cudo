package com.emilioeh.cudo.helper

import com.emilioeh.cudo.model.Collage
import com.emilioeh.cudo.model.CollageCell
import com.emilioeh.cudo.model.CollageLayout
import com.emilioeh.cudo.model.CollageMath
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max

/** What Cudo knows about one collage photo: its size, where the faces are (parts of the photo) and its average color. */
data class PhotoInfo(val w: Int, val h: Int, val faces: List<FloatArray> = emptyList(), val color: Long = 0xFF808080) {
    val ratio get() = if (h > 0) w.toFloat() / h else 1f
}

/** A suggested collage: the layout and order the model picked, faces kept in view, a background to match. */
object CollageSuggest {
    /** Layouts that use every photo, or as many as can be shown. */
    fun candidates(n: Int): List<CollageLayout> {
        val exact = CollageLayout.entries.filter { it.count == n }
        if (exact.isNotEmpty()) return exact
        val most = CollageLayout.entries.filter { it.count <= n }.maxOfOrNull { it.count } ?: return listOf(CollageLayout.TwoSide)
        return CollageLayout.entries.filter { it.count == most }
    }

    private fun cellSizes(layout: CollageLayout, c: Collage): List<Pair<Float, Float>> {
        val (w, h) = CollageMath.size(c.shape, 1000f)
        return CollageMath.cells(layout, w, h, c.gap).map { (it[2] - it[0]) to (it[3] - it[1]) }
    }

    /** Plain words for each space of [layout], for the model: wide, tall or square, big or small. */
    fun describe(layout: CollageLayout, c: Collage): String {
        val sizes = cellSizes(layout, c)
        val biggest = sizes.maxOf { it.first * it.second }
        return sizes.joinToString(", ") { (w, h) ->
            val r = w / h
            val form = when { r > 1.25f -> "wide"; r < 0.8f -> "tall"; else -> "square" }
            val size = if (w * h > biggest * 0.7f) "big" else "small"
            "$size $form"
        }
    }

    fun facts(infos: List<PhotoInfo>): List<String> = infos.map { p ->
        val form = when { p.ratio > 1.2f -> "wide"; p.ratio < 0.85f -> "tall"; else -> "square" }
        val faces = when (p.faces.size) { 0 -> "no faces"; 1 -> "1 face"; else -> "${p.faces.size} faces" }
        "$form photo, $faces"
    }

    /** How badly [order] of photos fits [layout]: tall photos in wide spaces cost most, faces count double. */
    fun cost(layout: CollageLayout, c: Collage, infos: List<PhotoInfo>, order: List<Int>): Float {
        val sizes = cellSizes(layout, c)
        val total = sizes.sumOf { (it.first * it.second).toDouble() }.toFloat()
        var cost = 0f
        sizes.forEachIndexed { k, (w, h) ->
            val p = infos.getOrNull(order.getOrNull(k) ?: return@forEachIndexed) ?: return@forEachIndexed
            val weight = (w * h / total) * (if (p.faces.isNotEmpty()) 2f else 1f)
            cost += abs(ln(w / h) - ln(p.ratio)) * weight
        }
        return cost
    }

    private fun perms(n: Int): List<List<Int>> {
        if (n <= 1) return listOf((0 until n).toList())
        val out = ArrayList<List<Int>>()
        fun go(rest: List<Int>, acc: List<Int>) {
            if (rest.isEmpty()) out += acc else for (r in rest) go(rest - r, acc + r)
        }
        go((0 until n).toList(), emptyList())
        return out
    }

    /** The best layout and order by shape alone, skipping ones already offered. */
    fun bestFit(c: Collage, infos: List<PhotoInfo>, skip: Set<String> = emptySet()): Pair<CollageLayout, List<Int>> {
        val n = infos.size
        var best: Triple<CollageLayout, List<Int>, Float>? = null
        for (layout in candidates(n)) {
            val orders = if (n <= 6) perms(n) else listOf((0 until n).toList())
            for (o in orders) {
                if (key(layout.name, o) in skip) continue
                val s = cost(layout, c, infos, o)
                if (best == null || s < best.third) best = Triple(layout, o, s)
            }
        }
        val b = best ?: return candidates(n).first() to (0 until n).toList()
        return b.first to b.second
    }

    fun key(layout: String, order: List<Int>) = layout + order.joinToString(",")

    /**
     * The collage laid out as [layout] with the photos in [order], each photo slid so its faces
     * stay in its space, and the background from [backgrounds] that goes best with the photos.
     */
    fun apply(c: Collage, layout: CollageLayout, order: List<Int>, infos: List<PhotoInfo>, backgrounds: List<Long>): Collage {
        val cells = order.mapNotNull { c.cells.getOrNull(it) } + c.cells.filterIndexed { i, _ -> i !in order }
        val sizes = cellSizes(layout, c)
        val placed = cells.mapIndexed { k, cell ->
            val info = infos.getOrNull(c.cells.indexOf(cell))
            val size = sizes.getOrNull(k)
            if (info == null || size == null) cell.reset() else focus(cell.reset(), info, size.first, size.second)
        }
        return c.copy(cells = placed, layout = layout.name, background = background(infos, backgrounds, c.background))
    }

    /** Slides a photo filling a [cw] by [ch] space so the middle of its faces shows. */
    fun focus(cell: CollageCell, p: PhotoInfo, cw: Float, ch: Float): CollageCell {
        if (p.faces.isEmpty() || p.w <= 0 || p.h <= 0) return cell
        val l = p.faces.minOf { it[0] }
        val t = p.faces.minOf { it[1] }
        val r = p.faces.maxOf { it[2] }
        val b = p.faces.maxOf { it[3] }
        val s = max(cw / p.w, ch / p.h)
        val sw = (cw / s / p.w).coerceAtMost(1f)
        val sh = (ch / s / p.h).coerceAtMost(1f)
        fun pan(center: Float, shown: Float): Float {
            if (1f - shown < 0.001f) return 0f
            val start = (center - shown / 2).coerceIn(0f, 1f - shown)
            return (start / (1f - shown) * 2f - 1f).coerceIn(-1f, 1f)
        }
        // A little above the faces' middle, so heads keep some room on top.
        return cell.copy(panX = pan((l + r) / 2, sw), panY = pan((t + b) / 2 - (b - t) * 0.15f, sh))
    }

    /** A background that goes with the photos: dark for dark photos, otherwise a light tint near their colors. */
    fun background(infos: List<PhotoInfo>, choices: List<Long>, fallback: Long): Long {
        if (infos.isEmpty() || choices.isEmpty()) return fallback
        fun ch(c: Long, shift: Int) = ((c shr shift) and 0xFF).toFloat()
        val r = infos.map { ch(it.color, 16) }.average().toFloat()
        val g = infos.map { ch(it.color, 8) }.average().toFloat()
        val b = infos.map { ch(it.color, 0) }.average().toFloat()
        val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        val light = choices.filter { (0.299f * ch(it, 16) + 0.587f * ch(it, 8) + 0.114f * ch(it, 0)) / 255f > 0.6f }
        val dark = choices.filter { it !in light }
        if (lum < 0.3f && dark.isNotEmpty()) return dark.first()
        // Aim for the photos' colors mixed mostly with white.
        val tr = r * 0.3f + 255f * 0.7f
        val tg = g * 0.3f + 255f * 0.7f
        val tb = b * 0.3f + 255f * 0.7f
        return light.minByOrNull { (ch(it, 16) - tr).let { d -> d * d } + (ch(it, 8) - tg).let { d -> d * d } + (ch(it, 0) - tb).let { d -> d * d } } ?: fallback
    }
}
