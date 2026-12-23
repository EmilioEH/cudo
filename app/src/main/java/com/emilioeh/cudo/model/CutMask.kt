package com.emilioeh.cudo.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What's being taken out of a photo in Cut out, one flag per pixel of a working copy [w] by [h].
 * [pixels] are that copy's colors (ARGB). [parts] names the part each pixel belongs to, as the
 * subject finder saw it: 0 for the background, 1 and up for each person, pet or object it found.
 * Without parts, a tap takes the patch of like colors around it instead.
 */
class CutMask(val w: Int, val h: Int, private val pixels: IntArray, private val parts: IntArray? = null) {
    /** True where the pixel is taken out. */
    var removed = BooleanArray(w * h)
        private set
    private val undos = ArrayDeque<BooleanArray>()
    private val redos = ArrayDeque<BooleanArray>()
    /** Counts every change, so a screen knows to draw again. */
    var version = 0
        private set

    val canUndo get() = undos.isNotEmpty()
    val canRedo get() = redos.isNotEmpty()
    val anythingRemoved get() = removed.any { it }
    val everythingRemoved get() = removed.all { it }
    val hasParts get() = parts != null

    private fun save() {
        undos.addLast(removed.copyOf())
        if (undos.size > MAX_UNDO) undos.removeFirst()
        redos.clear()
    }

    private fun changed() {
        version++
    }

    fun undo() {
        val last = undos.removeLastOrNull() ?: return
        redos.addLast(removed)
        removed = last
        changed()
    }

    fun redo() {
        val next = redos.removeLastOrNull() ?: return
        undos.addLast(removed)
        removed = next
        changed()
    }

    /**
     * A tap at pixel ([x], [y]): takes out the whole part there, or brings it back when it's
     * mostly out already. Returns what happened, or null when the tap missed the photo.
     */
    fun tap(x: Int, y: Int): Tap? {
        if (x !in 0 until w || y !in 0 until h) return null
        val region = regionAt(x, y)
        if (region.isEmpty()) return null
        val out = region.count { removed[it] }
        val bringBack = out * 2 > region.size
        save()
        for (i in region) removed[i] = !bringBack
        changed()
        val part = parts?.get(y * w + x)
        return Tap(bringBack, background = part == 0)
    }

    /** What a tap did: [broughtBack] when it put a part back, and whether that part was the [background]. */
    data class Tap(val broughtBack: Boolean, val background: Boolean)

    /** The pixels a tap at ([x], [y]) acts on. */
    private fun regionAt(x: Int, y: Int): IntArray {
        val p = parts
        if (p != null) {
            val label = p[y * w + x]
            return (0 until w * h).filter { p[it] == label }.toIntArray()
        }
        return flood(x, y)
    }

    /** The patch of like colors joined to ([x], [y]). */
    private fun flood(x: Int, y: Int): IntArray {
        val seed = pixels[y * w + x]
        val seen = BooleanArray(w * h)
        val out = ArrayList<Int>()
        val stack = IntArray(w * h)
        var top = 0
        stack[top++] = y * w + x
        seen[y * w + x] = true
        while (top > 0) {
            val i = stack[--top]
            out += i
            val px = i % w
            val py = i / w
            fun visit(j: Int) {
                if (!seen[j] && colorDistance(pixels[j], seed) <= FLOOD_TOLERANCE) {
                    seen[j] = true
                    stack[top++] = j
                }
            }
            if (px > 0) visit(i - 1)
            if (px < w - 1) visit(i + 1)
            if (py > 0) visit(i - w)
            if (py < h - 1) visit(i + w)
        }
        return out.toIntArray()
    }

    /**
     * A loop drawn around something, in pixels: takes out what's inside it that stands apart
     * from the colors the loop ran over, so it hugs the edges of what was circled. A part the
     * finder found that sits mostly inside the loop goes whole.
     */
    fun lasso(loop: List<Pair<Float, Float>>): Int {
        if (loop.size < 3) return 0
        val minX = max(0, loop.minOf { it.first }.toInt())
        val maxX = min(w - 1, loop.maxOf { it.first }.toInt() + 1)
        val minY = max(0, loop.minOf { it.second }.toInt())
        val maxY = min(h - 1, loop.maxOf { it.second }.toInt() + 1)
        if (minX > maxX || minY > maxY) return 0
        // The colors along the loop: what was around the thing circled, where it still shows.
        val edge = ArrayList<Int>()
        for (k in loop.indices) {
            val (ax, ay) = loop[k]
            val (bx, by) = loop[(k + 1) % loop.size]
            val steps = max(1, max(abs(bx - ax), abs(by - ay)).toInt())
            var s = 0
            while (s <= steps) {
                val px = (ax + (bx - ax) * s / steps).roundToInt()
                val py = (ay + (by - ay) * s / steps).roundToInt()
                if (px in 0 until w && py in 0 until h) {
                    val i = py * w + px
                    if (!removed[i]) edge += pixels[i]
                }
                s += 2
            }
        }
        val samples = if (edge.size > MAX_EDGE_SAMPLES) edge.filterIndexed { i, _ -> i % (edge.size / MAX_EDGE_SAMPLES + 1) == 0 } else edge
        val inside = ArrayList<Int>()
        for (y in minY..maxY) for (x in minX..maxX) if (inLoop(x + 0.5f, y + 0.5f, loop)) inside += y * w + x
        if (inside.isEmpty()) return 0
        val take = BooleanArray(w * h)
        var n = 0
        for (i in inside) {
            if (removed[i]) continue
            val apart = samples.isEmpty() || samples.all { colorDistance(pixels[i], it) > LASSO_TOLERANCE }
            if (apart) {
                take[i] = true
                n++
            }
        }
        // Parts the finder found that sit mostly in the loop go whole, edges and all.
        val p = parts
        if (p != null) {
            val inCount = HashMap<Int, Int>()
            for (i in inside) if (p[i] != 0) inCount[p[i]] = (inCount[p[i]] ?: 0) + 1
            for ((label, c) in inCount) {
                val total = p.count { it == label }
                if (total > 0 && c >= total * 0.7f) for (i in p.indices) if (p[i] == label && !removed[i] && !take[i]) { take[i] = true; n++ }
            }
        }
        if (n == 0) return 0
        save()
        for (i in take.indices) if (take[i]) removed[i] = true
        changed()
        return n
    }

    private fun inLoop(px: Float, py: Float, loop: List<Pair<Float, Float>>): Boolean {
        var inside = false
        var j = loop.size - 1
        for (k in loop.indices) {
            val (xi, yi) = loop[k]
            val (xj, yj) = loop[j]
            if ((yi > py) != (yj > py) && px < (xj - xi) * (py - yi) / (yj - yi) + xi) inside = !inside
            j = k
        }
        return inside
    }

    private var stroking = false

    /** Starts a brush stroke; [brush] calls until [endStroke] undo as one. */
    fun startStroke() {
        save()
        stroking = true
    }

    /** Paints a dot of [radius] pixels at ([x], [y]): takes out, or brings back when [bringBack]. */
    fun brush(x: Float, y: Float, radius: Float, bringBack: Boolean) {
        if (!stroking) startStroke()
        val r2 = radius * radius
        val x0 = max(0, (x - radius).toInt())
        val x1 = min(w - 1, (x + radius).toInt() + 1)
        val y0 = max(0, (y - radius).toInt())
        val y1 = min(h - 1, (y + radius).toInt() + 1)
        var any = false
        for (py in y0..y1) for (px in x0..x1) {
            val dx = px + 0.5f - x
            val dy = py + 0.5f - y
            if (dx * dx + dy * dy <= r2) {
                val i = py * w + px
                if (removed[i] == bringBack) {
                    removed[i] = !bringBack
                    any = true
                }
            }
        }
        if (any) changed()
    }

    /** Paints along from ([ax], [ay]) to ([bx], [by]), so a quick swipe leaves no gaps. */
    fun brushLine(ax: Float, ay: Float, bx: Float, by: Float, radius: Float, bringBack: Boolean) {
        val len = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay))
        val n = max(1, (len / max(1f, radius / 2)).toInt())
        for (k in 1..n) brush(ax + (bx - ax) * k / n, ay + (by - ay) * k / n, radius, bringBack)
    }

    fun endStroke() {
        stroking = false
        // A stroke that changed nothing leaves nothing to undo.
        val last = undos.lastOrNull()
        if (last != null && last.contentEquals(removed)) undos.removeLast()
    }

    /** The working copy's colors with what's taken out made clear. */
    fun shown(into: IntArray = IntArray(w * h)): IntArray {
        for (i in into.indices) into[i] = if (removed[i]) 0 else pixels[i]
        return into
    }

    companion object {
        private const val MAX_UNDO = 30
        /** How alike two colors are for a tap to spread across them, as a distance in RGB. */
        const val FLOOD_TOLERANCE = 48
        /** How unlike the loop's colors a color has to be for a loop to take it. */
        const val LASSO_TOLERANCE = 60
        private const val MAX_EDGE_SAMPLES = 96

        fun colorDistance(a: Int, b: Int): Int {
            val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
            val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
            val db = (a and 0xFF) - (b and 0xFF)
            return sqrt((dr * dr + dg * dg + db * db).toFloat()).toInt()
        }
    }
}
