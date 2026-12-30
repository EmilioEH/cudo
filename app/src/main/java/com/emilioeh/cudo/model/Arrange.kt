package com.emilioeh.cudo.model

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The ways Cudo lays out several picked items. [Best] picks one of the others by looking at the pile. */
enum class Tidy(val label: String) {
    Best("Best fit"),
    Grid("Grid"),
    Type("By type"),
    Row("Row"),
    Column("Column"),
    Flow("Arrows"),
}

/** The kinds a mixed pick is counted by, in the order the type bar shows them. A group counts as one kind, so it stays whole. */
enum class PickKind(val one: String, val many: String) {
    Sticky("sticky note", "sticky notes"),
    Photo("photo", "photos"),
    Shape("shape", "shapes"),
    Text("text", "texts"),
    Line("arrow or line", "arrows and lines"),
    Draw("drawing", "drawings"),
    Icon("icon", "icons"),
    Frame("frame", "frames"),
    Group("group", "groups"),
    ;

    companion object {
        fun of(item: Item): PickKind = if (item.group.isNotEmpty()) Group else when (item.kind) {
            ItemKind.Sticky -> Sticky
            ItemKind.Photo -> Photo
            ItemKind.Box -> Shape
            ItemKind.Text -> Text
            ItemKind.Line -> Line
            ItemKind.Draw -> Draw
            ItemKind.Icon -> Icon
            ItemKind.Frame -> Frame
        }

        /** How many of each kind [items] holds, in bar order. The items of one group count once. */
        fun count(items: List<Item>): List<Pair<PickKind, Int>> {
            val n = IntArray(entries.size)
            val groups = HashSet<String>()
            for (it in items) if (it.group.isEmpty() || groups.add(it.group)) n[of(it).ordinal]++
            return entries.filter { n[it.ordinal] > 0 }.map { it to n[it.ordinal] }
        }
    }
}

/**
 * Laying out several picked items. Plain arithmetic: nothing changes size, nothing leaves its
 * frame, and each piece lands close to where it was.
 */
object Arrange {
    /** Something turned less than this, in degrees, is straightened; more was on purpose. */
    const val SLIGHT_TILT = 15f

    /** Room kept inside a frame's edge. */
    const val FRAME_ROOM = 20f
    private const val SNAP = 8f

    /** How many of the things around a block are weighed when it looks for a clear place. */
    private const val MOST_OTHERS = 60

    /** Pencil strokes this close together are one drawing, like the letters of a word. */
    private const val INK_GAP = 16f

    /** The least room given to the blocks of [Tidy.Type] before they wrap, and the most on a tall screen. */
    private const val MIN_ROOM = 360f
    private const val TALL_ROOM = 440f

    /** What moves as one piece: a loose item with what sits on it, a whole group, or a frame with what's on it. */
    class Piece(val kind: PickKind, val lead: Item, val items: List<Item>, val turn: Float, box: FloatArray) {
        val l = box[0]
        val t = box[1]
        val r = box[2]
        val b = box[3]
        val w = r - l
        val h = b - t
        val cx = (l + r) / 2
        val cy = (t + b) / 2
    }

    /** The board after arranging. [leads] says, for each moved item, which item it moves with. */
    class Result(val items: List<Item>, val how: Tidy, val across: Int, val leads: Map<String, String>)

    private class Laid(val w: Float, val h: Float, val across: Int, val at: List<Triple<Piece, Float, Float>>)

    private fun attached(it: Item) = it.isLine && (it.fromId.isNotEmpty() || it.toId.isNotEmpty())

    /** Whether [it] is the sort of thing you put on [on], like a word on a box or a pencil circle on a photo. */
    private fun sitsOn(it: Item, on: Item): Boolean {
        if (on.id == it.id || on.isLine || !on.covers(it.x, it.y)) return false
        if (it.isDraw) return on.kind == ItemKind.Photo || on.kind == ItemKind.Sticky || on.kind == ItemKind.Box
        if (it.kind != ItemKind.Text && it.kind != ItemKind.Icon && it.kind != ItemKind.Box) return false
        if (on.kind != ItemKind.Box && on.kind != ItemKind.Photo) return false
        val a = it.bounds()
        val b = on.bounds()
        return a[0] >= b[0] - 1 && a[1] >= b[1] - 1 && a[2] <= b[2] + 1 && a[3] <= b[3] + 1 && it.w * it.h < on.w * on.h * 0.9f
    }

    /** The pieces [picked] makes on [list]. Lines and locked items aren't pieces: lines follow what they join. */
    fun pieces(list: List<Item>, picked: Set<String>): List<Piece> {
        val hid = hiddenIds(list)
        val stuck = list.filter { it.locked && it.group.isNotEmpty() }.mapTo(HashSet()) { it.group }
        fun free(it: Item) = !it.locked && it.id !in hid && it.group !in stuck
        val at = HashMap<String, Int>(list.size)
        list.forEachIndexed { i, it -> at[it.id] = i }

        // Picked frames take what's on them along, so that isn't a piece of its own.
        var frames = list.filter { it.id in picked && it.kind == ItemKind.Frame && free(it) && it.group.isEmpty() }
        val inFrames = HashMap<String, String>()
        for (f in frames) for (c in insideFrame(f, list)) if (free(c) && c.id !in inFrames) inFrames[c.id] = f.id
        val loose = list.filter { it.id in picked && !it.isLine && free(it) && it.id !in inFrames && it.kind != ItemKind.Frame }
        if (frames.size == 1 && loose.isEmpty() && inFrames.keys.any { it in picked }) {
            // One frame picked along with what's on it: tidy what's on it.
            frames = emptyList()
            inFrames.clear()
        }

        val lines = list.filter { it.isLine && !attached(it) && free(it) }
        val out = ArrayList<Piece>()
        for (f in frames) if (f.id !in inFrames) {
            val b = f.bounds()
            val moves = listOf(f) + list.filter { inFrames[it.id] != null && root(it.id, inFrames) == f.id }
            out += Piece(PickKind.Frame, f, moves, 0f, floatArrayOf(b[0], b[1] - f.titleSpace(), b[2], b[3]))
        }

        val single = list.filter { it.id in picked && !it.isLine && it.kind != ItemKind.Frame && free(it) && it.id !in inFrames }
        val groups = list.filter { it.id in picked && it.group.isNotEmpty() && free(it) && it.id !in inFrames }.groupBy { it.group }
        for ((g, some) in groups) {
            if (some.all { it.isLine }) continue
            val own = list.filter { it.group == g && !attached(it) }
            val on = own.filter { it.kind == ItemKind.Frame }.flatMapTo(HashSet()) { f -> insideFrame(f, list).filter { free(it) }.map { it.id } }
            val all = if (on.isEmpty()) own else list.filter { it.id in on || it.group == g && !attached(it) }
            val solid = all.filter { !it.isLine }
            val b = itemsBounds(solid.ifEmpty { all }) ?: continue
            out += Piece(PickKind.Group, solid.firstOrNull() ?: all.first(), all, 0f, b)
        }

        // A mark, a word or an icon on top of a picked item rides with it, picked or not.
        val alone = single.filter { it.group.isEmpty() }
        val riders = HashMap<String, String>()
        for (it in list) {
            if (it.isLine || it.group.isNotEmpty() || !free(it) || it.id in inFrames) continue
            val under = alone.lastOrNull { on -> at.getValue(on.id) < at.getValue(it.id) && sitsOn(it, on) } ?: continue
            riders[it.id] = under.id
        }
        val byLead = riders.keys.groupBy { root(it, riders) }
        val ink = alone.filter { it.isDraw && it.id !in riders }
        for (it in alone) {
            if (it.id in riders || it.isDraw) continue
            val turn = if (it.kind == ItemKind.Frame) 0f else slight(it.rotation)
            val ride = byLead[it.id].orEmpty().toSet()
            val straight = if (turn == 0f) it else it.copy(rotation = it.rotation + turn)
            out += Piece(PickKind.of(it), it, listOf(it) + list.filter { r -> r.id in ride }, turn, straight.bounds())
        }
        for (word in inkWords(ink)) out += Piece(PickKind.Draw, word.first(), word, 0f, itemsBounds(word) ?: continue)
        // A loose line drawn on a photo or in a box rides along too.
        if (lines.isEmpty()) return out
        return out.map { p ->
            if (p.kind == PickKind.Group || p.kind == PickKind.Frame) return@map p
            val on = lines.filter { it.group.isEmpty() && it.id !in inFrames && (p.lead.kind == ItemKind.Photo || p.lead.kind == ItemKind.Box) && at.getValue(it.id) > at.getValue(p.lead.id) && it.corners().all { (x, y) -> p.lead.covers(x, y) } }
            if (on.isEmpty()) p else Piece(p.kind, p.lead, p.items + on, p.turn, floatArrayOf(p.l, p.t, p.r, p.b))
        }
    }

    private fun root(id: String, up: Map<String, String>): String {
        var at = id
        var left = up.size
        while (left-- >= 0) at = up[at] ?: return at
        return at
    }

    private fun slight(rotation: Float): Float {
        val r = ((rotation % 360f) + 540f) % 360f - 180f
        return if (abs(r) <= SLIGHT_TILT) -r else 0f
    }

    /** Strokes near each other, together. */
    private fun inkWords(ink: List<Item>): List<List<Item>> {
        val words = ArrayList<MutableList<Item>>()
        val boxes = ink.associateWith { it.bounds() }
        fun near(a: FloatArray, b: FloatArray) = a[0] - INK_GAP <= b[2] && b[0] - INK_GAP <= a[2] && a[1] - INK_GAP <= b[3] && b[1] - INK_GAP <= a[3]
        for (s in ink) {
            val touching = words.filter { w -> w.any { near(boxes.getValue(it), boxes.getValue(s)) } }
            val into = touching.firstOrNull() ?: ArrayList<Item>().also { words += it }
            for (w in touching.drop(1)) {
                into += w
                words.removeAll { it === w }
            }
            into += s
        }
        return words
    }

    /** Which pieces each arrow joins, first to second. */
    private fun joins(list: List<Item>, ps: List<Piece>): List<Pair<Piece, Piece>> {
        val of = HashMap<String, Piece>()
        for (p in ps) for (it in p.items) of[it.id] = p
        return list.filter { it.isLine }.mapNotNull { l ->
            val a = of[l.fromId] ?: return@mapNotNull null
            val b = of[l.toId] ?: return@mapNotNull null
            // An arrow with its only head at the start points the other way.
            if (a === b) null else if (l.startHead && !l.endHead) b to a else a to b
        }
    }

    /** Whether there's anything to arrange: two pieces or more. */
    fun ready(list: List<Item>, picked: Set<String>): Boolean = picked.size > 1 && pieces(list, picked).size > 1

    /** The ways that make sense for this pick. */
    fun ways(list: List<Item>, picked: Set<String>): Set<Tidy> {
        val ps = pieces(list, picked)
        if (ps.size < 2) return emptySet()
        val out = Tidy.entries.toMutableSet()
        if (ps.distinctBy { it.kind }.size < 2) out -= Tidy.Type
        if (joins(list, ps).isEmpty()) out -= Tidy.Flow
        return out
    }

    private fun box(ps: List<Piece>) = floatArrayOf(ps.minOf { it.l }, ps.minOf { it.t }, ps.maxOf { it.r }, ps.maxOf { it.b })

    /** What [Tidy.Best] goes for: arrows first, then a line that is nearly one already, then kinds, then a grid. */
    fun best(list: List<Item>, picked: Set<String>): Tidy {
        val ps = pieces(list, picked)
        if (ps.size < 2) return Tidy.Grid
        val b = box(ps)
        return when {
            joins(list, ps).size * 2 >= ps.size -> Tidy.Flow
            b[3] - b[1] < ps.maxOf { it.h } * 1.5f -> Tidy.Row
            b[2] - b[0] < ps.maxOf { it.w } * 1.5f -> Tidy.Column
            ps.distinctBy { it.kind }.size > 1 -> Tidy.Type
            else -> Tidy.Grid
        }
    }

    // ---- the layouts

    /** Rows of near neighbors, so each piece lands close to where it was. */
    private fun reading(ps: List<Piece>, across: Int): List<Piece> =
        ps.sortedBy { it.cy }.chunked(across).flatMap { row -> row.sortedBy { it.cx } }

    /** Columns as wide as their widest piece and rows as tall as their tallest; mixed widths go in plain rows. */
    private fun grid(ps: List<Piece>, wanted: Int, gap: Float): Laid {
        val n = wanted.coerceIn(1, ps.size)
        val order = reading(ps, n)
        if (n in 2 until ps.size && ps.maxOf { it.w } > ps.minOf { it.w } * 1.25f) return shelves(order, n, gap)
        val rows = (ps.size + n - 1) / n
        val cw = FloatArray(n)
        val rh = FloatArray(rows)
        order.forEachIndexed { i, p ->
            cw[i % n] = max(cw[i % n], p.w)
            rh[i / n] = max(rh[i / n], p.h)
        }
        fun starts(sizes: FloatArray): FloatArray {
            var at = 0f
            return FloatArray(sizes.size) { i -> at.also { at += sizes[i] + gap } }
        }
        val xs = starts(cw)
        val ys = starts(rh)
        return Laid(xs.last() + cw.last(), ys.last() + rh.last(), n, order.mapIndexed { i, p -> Triple(p, xs[i % n] + cw[i % n] / 2, ys[i / n] + rh[i / n] / 2) })
    }

    /** Rows like books on a shelf, each on its own middle line, with no holes left for the widest one. */
    private fun shelves(order: List<Piece>, n: Int, gap: Float): Laid {
        val at = ArrayList<Triple<Piece, Float, Float>>()
        var y = 0f
        var wide = 0f
        for (row in order.chunked(n)) {
            val h = row.maxOf { it.h }
            var x = 0f
            for (p in row) {
                at += Triple(p, x + p.w / 2, y + h / 2)
                x += p.w + gap
            }
            wide = max(wide, x - gap)
            y += h + gap
        }
        return Laid(wide, y - gap, n, at)
    }

    /** The number across whose grid is closest to [ratio], with few holes at the end. */
    private fun bestAcross(ps: List<Piece>, gap: Float, ratio: Float, most: Int = ps.size): Int =
        (1..min(ps.size, most)).minBy { c ->
            val g = grid(ps, c, gap)
            val holes = (c * ((ps.size + c - 1) / c) - ps.size) / ps.size.toFloat()
            abs(ln(max(1f, g.w) / max(1f, g.h) / ratio)) + holes * 0.5f
        }

    /** Each kind in a block of its own, blocks side by side until [room] runs out. */
    private fun byKind(ps: List<Piece>, gap: Float, room: Float): Laid {
        val apart = max(gap * 2.5f, 24f)
        val bands = arrayListOf(ArrayList<Pair<Laid, Float>>())
        var x = 0f
        var wide = 0f
        for (kind in PickKind.entries) {
            val some = ps.filter { it.kind == kind }
            if (some.isEmpty()) continue
            val block = grid(some, bestAcross(some, gap, 1.6f, 3), gap)
            if (x > 0f && x + block.w > room) {
                bands += ArrayList<Pair<Laid, Float>>()
                x = 0f
            }
            bands.last() += block to x
            x += block.w + apart
            wide = max(wide, x - apart)
        }
        val at = ArrayList<Triple<Piece, Float, Float>>()
        var y = 0f
        for (band in bands) {
            val h = band.maxOf { it.first.h }
            for ((block, bx) in band) for ((p, cx, cy) in block.at) at += Triple(p, bx + cx, y + (h - block.h) / 2 + cy)
            y += h + apart
        }
        return Laid(wide, y - apart, 0, at)
    }

    /** Steps in the order the arrows point, each piece one step past what points at it. Pieces no arrow touches go in a grid after. */
    private fun flow(all: List<Piece>, joins: List<Pair<Piece, Piece>>, gap: Float, wide: Boolean): Laid {
        val touched = joins.flatMapTo(HashSet()) { listOf(it.first, it.second) }
        val ps = reading(all, all.size).filter { it in touched }
        val rest = all.filter { it !in touched }
        val next = joins.distinct().groupBy({ it.first }, { it.second })
        // Arrows that lead back to where they came from don't push anything further along.
        val state = HashMap<Piece, Int>()
        val order = ArrayList<Piece>()
        val back = HashSet<Pair<Piece, Piece>>()
        val into = joins.mapTo(HashSet()) { it.second }
        fun visit(start: Piece) {
            if (start in state) return
            val stack = ArrayDeque<Pair<Piece, Int>>()
            stack.addLast(start to 0)
            state[start] = 1
            while (stack.isNotEmpty()) {
                val (p, i) = stack.removeLast()
                val to = next[p].orEmpty()
                if (i >= to.size) {
                    state[p] = 2
                    order += p
                    continue
                }
                stack.addLast(p to i + 1)
                when (state[to[i]]) {
                    null -> {
                        state[to[i]] = 1
                        stack.addLast(to[i] to 0)
                    }
                    1 -> back += p to to[i]
                    else -> Unit
                }
            }
        }
        ps.filter { it !in into }.forEach(::visit)
        ps.forEach(::visit)
        val ahead = joins.distinct().filter { it !in back }
        val step = HashMap<Piece, Int>()
        for (p in order.asReversed()) {
            val s = step.getOrPut(p) { 0 }
            for ((_, b) in ahead.filter { it.first === p }) step[b] = max(step[b] ?: 0, s + 1)
        }
        val layers = ps.groupBy { step[it] ?: 0 }.toSortedMap().values.toList()

        fun along(p: Piece) = if (wide) p.w else p.h
        fun side(p: Piece) = if (wide) p.h else p.w
        fun span(l: List<Piece>) = l.sumOf { side(it).toDouble() }.toFloat() + gap * (l.size - 1)
        val place = HashMap<Piece, Float>()
        val sorted = layers.map { layer ->
            fun key(p: Piece): Float {
                val from = ahead.filter { it.second === p }.mapNotNull { place[it.first] }
                return if (from.isNotEmpty()) from.average().toFloat() else if (wide) p.cy else p.cx
            }
            val keys = layer.associateWith(::key)
            layer.sortedWith(compareBy({ keys.getValue(it) }, { if (wide) it.cy else it.cx }))
                .also { l -> l.forEachIndexed { i, p -> place[p] = i - (l.size - 1) / 2f } }
        }
        val half = sorted.maxOf(::span) / 2
        val apart = max(48f, gap * 3)
        val at = ArrayList<Triple<Piece, Float, Float>>()
        var p0 = 0f
        for (layer in sorted) {
            val deep = layer.maxOf(::along)
            var q = half - span(layer) / 2
            for (p in layer) {
                val a = p0 + deep / 2
                val b = q + side(p) / 2
                at += if (wide) Triple(p, a, b) else Triple(p, b, a)
                q += side(p) + gap
            }
            p0 += deep + apart
        }
        val long = p0 - apart
        val w = if (wide) long else half * 2
        val h = if (wide) half * 2 else long
        if (rest.isEmpty()) return Laid(w, h, 0, at)
        // What no arrow touches goes below, no wider than the steps when it can.
        var n = rest.size
        while (n > 1 && grid(rest, n, gap).w > max(w, MIN_ROOM)) n--
        val below = grid(rest, n, gap)
        val top = h + max(gap * 2.5f, 24f)
        val total = max(w, below.w)
        return Laid(
            total, top + below.h, 0,
            at.map { (p, x, y) -> Triple(p, x + (total - w) / 2, y) } + below.at.map { (p, x, y) -> Triple(p, x + (total - below.w) / 2, top + y) },
        )
    }

    // ---- putting it on the board

    /** The frame [on] sits on, when that frame isn't moving itself. */
    private fun home(on: Item, list: List<Item>, moving: Set<String>): Item? {
        var found: Item? = null
        for (f in list) {
            if (f.id == on.id) break
            if (f.kind == ItemKind.Frame && f.id !in moving && f.covers(on.x, on.y)) found = f
        }
        return found
    }

    /**
     * The nearest place to ([x], [y]) where a [w] by [h] block stays [gap] clear of [others], and
     * within [inside] when given. Null when it's clear already or there's no such place.
     */
    private fun clearSpot(x: Float, y: Float, w: Float, h: Float, others: List<FloatArray>, gap: Float, inside: FloatArray?): Pair<Float, Float>? {
        fun hits(a: Float, b: Float, o: FloatArray) = a < o[2] + gap - 0.5f && a + w > o[0] - gap + 0.5f && b < o[3] + gap - 0.5f && b + h > o[1] - gap + 0.5f
        if (others.none { hits(x, y, it) }) return null
        val cx = x + w / 2
        val cy = y + h / 2
        val near = others.sortedBy { hypot((it[0] + it[2]) / 2 - cx, (it[1] + it[3]) / 2 - cy) }.take(MOST_OTHERS)
        val xs = near.flatMap { listOf(up(it[2] + gap), down(it[0] - gap - w)) } + x
        val ys = near.flatMap { listOf(up(it[3] + gap), down(it[1] - gap - h)) } + y
        fun fits(a: Float, b: Float) = inside == null || (a >= inside[0] - 0.5f && b >= inside[1] - 0.5f && a + w <= inside[2] + 0.5f && b + h <= inside[3] + 0.5f)
        val spots = xs.distinct().flatMap { a -> ys.distinct().map { b -> a to b } }.sortedBy { (a, b) -> hypot(a - x, b - y) }
        return spots.firstOrNull { (a, b) -> fits(a, b) && others.none { hits(a, b, it) } }
    }

    private fun up(v: Float) = ceil(v / SNAP) * SNAP
    private fun down(v: Float) = floor(v / SNAP) * SNAP

    private fun snap(v: Float) = (v / SNAP).roundToInt() * SNAP

    /**
     * Lays [picked] out [how] on [list], [gap] apart. [across] is how many go side by side in a
     * grid, or 0 to choose; [tall] suits a tall screen: arrows run down and kinds wrap sooner.
     * Items on different frames are laid out on each frame by itself. Null when there's nothing to do.
     */
    fun lay(list: List<Item>, picked: Set<String>, how: Tidy, gap: Float = 16f, across: Int = 0, tall: Boolean = false): Result? {
        val all = pieces(list, picked)
        if (all.size < 2) return null
        val to = if (how == Tidy.Best) best(list, picked) else how
        val moving = all.flatMapTo(HashSet()) { p -> p.items.map { it.id } }
        val joined = joins(list, all)
        val hid = hiddenIds(list)
        val put = HashMap<String, Item>()
        val leads = HashMap<String, String>()
        var shown = 0
        var most = 1
        for ((frame, ps) in all.groupBy { home(it.lead, list, moving) }) {
            if (ps.size < 2) continue
            val pile = box(ps)
            val w = pile[2] - pile[0]
            val h = pile[3] - pile[1]
            val room = if (frame != null) max(1f, frame.w - 2 * FRAME_ROOM) else max(w, MIN_ROOM)
            var cols = if (across > 0) across else bestAcross(ps, gap, max(1f, w) / max(1f, h))
            if (frame != null && across == 0) while (cols > 1 && grid(ps, cols, gap).w > room) cols--
            val here = joined.filter { (a, b) -> a in ps && b in ps }
            val laid = when (to) {
                Tidy.Row -> grid(ps, ps.size, gap)
                Tidy.Column -> grid(ps, 1, gap)
                Tidy.Type -> byKind(ps, gap, if (tall) min(room, TALL_ROOM) else room)
                Tidy.Flow -> if (here.isEmpty()) grid(ps, cols, gap) else flow(ps, here, gap, !tall)
                else -> grid(ps, cols, gap)
            }
            var x0 = snap((pile[0] + pile[2]) / 2 - laid.w / 2)
            var y0 = snap((pile[1] + pile[3]) / 2 - laid.h / 2)
            // Set down beside what isn't being arranged, not on top of it.
            val others = list.filter { it.id !in moving && !it.isLine && it.id !in hid && it.id != frame?.id && home(it, list, moving)?.id == frame?.id }.map { it.bounds() }
                .filter { o -> !(o[0] <= pile[0] && o[1] <= pile[1] && o[2] >= pile[2] && o[3] >= pile[3]) }
            val inside = frame?.let { floatArrayOf(it.x - it.w / 2 + FRAME_ROOM, it.y - it.h / 2 + FRAME_ROOM, it.x + it.w / 2 - FRAME_ROOM, it.y + it.h / 2 - FRAME_ROOM) }
            if (inside != null) {
                x0 = max(inside[0], min(x0, inside[2] - laid.w))
                y0 = max(inside[1], min(y0, inside[3] - laid.h))
            }
            clearSpot(x0, y0, laid.w, laid.h, others, max(gap, 8f), inside)?.let { (x, y) ->
                x0 = x
                y0 = y
            }
            if (frame != null) {
                val l = frame.x - frame.w / 2
                val t = frame.y - frame.h / 2
                x0 = max(l + FRAME_ROOM, min(x0, l + frame.w - FRAME_ROOM - laid.w))
                y0 = max(t + FRAME_ROOM, min(y0, t + frame.h - FRAME_ROOM - laid.h))
                val r = max(l + frame.w, x0 + laid.w + FRAME_ROOM)
                val b = max(t + frame.h, y0 + laid.h + FRAME_ROOM)
                if (!frame.locked && (r > l + frame.w || b > t + frame.h)) {
                    put[frame.id] = frame.copy(x = (l + r) / 2, y = (t + b) / 2, w = r - l, h = b - t)
                }
            }
            for ((p, x, y) in laid.at) for (it in p.items) {
                put[it.id] = moved(it, p, x0 + x, y0 + y)
                leads[it.id] = p.lead.id
            }
            if (ps.size > most) {
                most = ps.size
                shown = laid.across.takeIf { it > 0 } ?: cols
            }
        }
        if (leads.isEmpty()) return null
        return Result(list.map { put[it.id] ?: it }, to, shown, leads)
    }

    /** [it] as part of [p] with the piece's middle at ([x], [y]), straightened with it. */
    private fun moved(it: Item, p: Piece, x: Float, y: Float): Item {
        if (p.turn == 0f) return it.moveBy(x - p.cx, y - p.cy)
        val a = Math.toRadians(p.turn.toDouble())
        val dx = it.x - p.lead.x
        val dy = it.y - p.lead.y
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        val turned = (it.rotation + p.turn).let { r -> if (abs(r) < 0.01f) 0f else r }
        return it.copy(x = x + p.lead.x - p.cx + dx * c - dy * s, y = y + p.lead.y - p.cy + dx * s + dy * c, rotation = turned)
    }
}
