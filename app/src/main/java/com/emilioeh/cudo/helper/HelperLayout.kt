package com.emilioeh.cudo.helper

import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Where the helper's results land on the board. Plain arithmetic on items, so it can be checked. */
object HelperLayout {
    /** One light tint per sorted area, the same tints a frame's Fill offers. */
    val TINTS = listOf(0xFFE3ECFFL, 0xFFFFF4D6L, 0xFFEDE7FFL, 0xFFE9E8EEL, 0xFFE4F4E8L)

    private const val GAP = 16f
    private const val PAD = 20f
    private const val AREA_GAP = 32f
    private const val TITLE_ROOM = 40f
    private const val FRAME_PAD = 30f

    /**
     * The board after sorting: each group becomes a tinted area, named, with its notes in a tidy
     * grid inside, all where the notes were and inside the frame that held them, which grows to fit.
     * Returns the new items and the ids of the new areas.
     */
    fun sort(items: List<Item>, groups: List<Pair<String, List<String>>>, newId: () -> String): Pair<List<Item>, List<String>> {
        val byId = items.associateBy { it.id }
        val notes = groups.flatMap { it.second }.mapNotNull { byId[it] }
        if (notes.isEmpty()) return items to emptyList()
        val noteIds = notes.mapTo(HashSet()) { it.id }
        val cellW = notes.maxOf { it.w }
        val cellH = notes.maxOf { it.h }
        val bl = notes.minOf { it.bounds()[0] }
        val bt = notes.minOf { it.bounds()[1] }
        val br = notes.maxOf { it.bounds()[2] }
        // The frame that holds every note, the smallest if there are several.
        val parent = items.filter { f -> f.kind == ItemKind.Frame && f.id !in noteIds && notes.all { f.covers(it.x, it.y) } }
            .minByOrNull { it.w * it.h }
        val left = parent?.let { it.x - it.w / 2 + FRAME_PAD } ?: bl
        val top = (parent?.let { it.y - it.h / 2 + TITLE_ROOM + 10f } ?: bt) + 4f
        // Up to three areas side by side, so the frame grows wider rather than very tall.
        val widths = groups.map { (_, ids) ->
            val n = ids.count { it in byId }
            val cols = min(3, max(1, ceil(sqrt(n.toDouble())).toInt()))
            PAD * 2 + cols * cellW + (cols - 1) * GAP
        }
        val three = widths.take(3).sum() + AREA_GAP * (minOf(3, widths.size) - 1)
        val rowWidth = max(max(parent?.w?.minus(2 * FRAME_PAD) ?: 0f, br - bl), three)

        val areas = ArrayList<Item>()
        val moved = HashMap<String, Item>()
        var x = left
        var y = top
        var rowH = 0f
        groups.forEachIndexed { gi, (name, ids) ->
            val members = ids.mapNotNull { byId[it] }
            if (members.isEmpty()) return@forEachIndexed
            val cols = min(3, max(1, ceil(sqrt(members.size.toDouble())).toInt()))
            val rows = (members.size + cols - 1) / cols
            val w = PAD * 2 + cols * cellW + (cols - 1) * GAP
            val h = PAD * 2 + rows * cellH + (rows - 1) * GAP
            if (x > left && x + w > left + rowWidth) {
                x = left
                y += rowH + AREA_GAP + TITLE_ROOM
                rowH = 0f
            }
            areas += Item(
                id = newId(), kind = ItemKind.Frame, x = x + w / 2, y = y + h / 2, w = w, h = h,
                title = name, fillArgb = TINTS[gi % TINTS.size], clip = false,
            )
            members.forEachIndexed { k, n ->
                val cx = x + PAD + (k % cols) * (cellW + GAP) + cellW / 2
                val cy = y + PAD + (k / cols) * (cellH + GAP) + cellH / 2
                moved[n.id] = n.copy(x = cx, y = cy, rotation = 0f, group = "")
            }
            x += w + AREA_GAP
            rowH = max(rowH, h)
        }
        val areaR = areas.maxOf { it.x + it.w / 2 }
        val areaB = areas.maxOf { it.y + it.h / 2 }
        // The notes leave their old places and come back in front of their new areas.
        val firstNote = items.indexOfFirst { it.id in noteIds }
        val out = ArrayList<Item>(items.size + areas.size)
        items.forEachIndexed { i, it ->
            if (i == firstNote) {
                out += areas
                out += groups.flatMap { g -> g.second }.mapNotNull { id -> moved[id] }
            }
            if (it.id in noteIds) return@forEachIndexed
            if (parent != null && it.id == parent.id) {
                val l = it.x - it.w / 2
                val t = it.y - it.h / 2
                val r = max(it.x + it.w / 2, areaR + FRAME_PAD)
                val b = max(it.y + it.h / 2, areaB + FRAME_PAD)
                out += it.copy(x = (l + r) / 2, y = (t + b) / 2, w = r - l, h = b - t)
            } else out += it
        }
        return out to areas.map { it.id }
    }

    /** A yellow sticky holding [text], to the right of the board area [b] (left, top, right, bottom). */
    fun summarySticky(text: String, b: FloatArray, id: String): Item {
        val w = 240f
        val lines = text.split('\n').sumOf { line -> max(1, ceil(line.length / 30.0).toInt()) }
        val h = max(180f, 28f + lines * 19f)
        return Item(
            id = id, kind = ItemKind.Sticky, x = b[2] + 40f + w / 2, y = b[1] + h / 2, w = w, h = h,
            color = Palette.YELLOW, text = text, autoFit = false, fontSize = 13f, align = 0,
        )
    }

    /** Text items in reading order: top to bottom, then left to right. */
    fun readingOrder(items: List<Item>): List<Item> = items.sortedWith(compareBy({ ((it.y - it.h / 2) / 24f).toInt() }, { it.x }))
}
