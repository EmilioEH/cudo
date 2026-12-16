package com.emilioeh.cudo.edit

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.History
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.Palette
import java.util.UUID
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** How tall an item's wrapped text is, in board units, at its font, size and width. */
fun interface TextHeight {
    fun of(item: Item): Float
}

/** What a one-finger drag is doing. */
sealed interface Drag {
    data class Move(val id: String, val lastX: Float, val lastY: Float) : Drag
    data class Resize(val id: String, val sx: Int, val sy: Int) : Drag
    data class Rotate(val id: String) : Drag
    data class DrawBox(val id: String, val startX: Float, val startY: Float) : Drag
    data object Pan : Drag
}

/**
 * Everything that happens on an open board: its items, what's selected or being typed in,
 * the tool in hand, and undo. Screen positions are in pixels; [viewport] says how big the
 * board area is and how many pixels make a dp.
 */
@Stable
class BoardEditor(
    initial: List<Item>,
    val camera: MutableState<Camera>,
    private val textHeight: TextHeight,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    var items by mutableStateOf(initial)
        private set
    var selectedId by mutableStateOf<String?>(null)
        private set
    var editingId by mutableStateOf<String?>(null)
        private set

    /** The kind of item the next tap places, or null for the select tool. */
    var placing by mutableStateOf<ItemKind?>(null)

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    private val history = History()
    private var liveBefore: List<Item>? = null
    private var editBefore: List<Item>? = null
    private var drag: Drag? = null

    var width = 1f
        private set
    var height = 1f
        private set
    var density = 1f
        private set

    fun viewport(width: Float, height: Float, density: Float) {
        this.width = max(1f, width)
        this.height = max(1f, height)
        this.density = max(0.1f, density)
    }

    val selected: Item? get() = selectedId?.let { id -> items.firstOrNull { it.id == id } }
    val editing: Item? get() = editingId?.let { id -> items.firstOrNull { it.id == id } }

    // ---- coordinates

    private val cam get() = camera.value
    fun worldX(sx: Float) = cam.toWorldX(sx, width, density)
    fun worldY(sy: Float) = cam.toWorldY(sy, height, density)
    fun screenX(wx: Float) = cam.toScreenX(wx, width, density)
    fun screenY(wy: Float) = cam.toScreenY(wy, height, density)

    /** Board units per screen pixel. */
    private val unitsPerPx get() = 1f / (cam.zoom * density)

    // ---- changes

    private fun commit(before: List<Item>, after: List<Item>) {
        items = after
        if (before != after) history.record(before)
        flags()
    }

    private fun flags() {
        canUndo = history.canUndo
        canRedo = history.canRedo
        if (selectedId != null && items.none { it.id == selectedId }) selectedId = null
        if (editingId != null && items.none { it.id == editingId }) editingId = null
    }

    private fun change(block: (List<Item>) -> List<Item>) {
        if (liveBefore != null) return // a drag owns the items right now
        commit(items, block(items))
    }

    private fun updateItem(id: String, block: (Item) -> Item) = change { list -> list.map { if (it.id == id) block(it) else it } }

    private fun live(block: (List<Item>) -> List<Item>) {
        if (liveBefore == null) liveBefore = items
        items = block(items)
    }

    private fun endLive() {
        val before = liveBefore ?: return
        liveBefore = null
        commit(before, items)
    }

    // ---- hit testing

    /** The front-most item under the screen point. Locked items count only when asked. */
    fun itemAt(sx: Float, sy: Float, includeLocked: Boolean = false): Item? {
        val wx = worldX(sx)
        val wy = worldY(sy)
        val slop = 6f * unitsPerPx * density
        return items.lastOrNull { (includeLocked || !it.locked) && it.contains(wx, wy, slop) }
    }

    /** Where the selected item's handles are on screen. */
    fun handles(): Handles? {
        val item = selected ?: return null
        if (item.locked || editingId == item.id) return null
        val corners = item.corners().map { (x, y) -> screenX(x) to screenY(y) }
        val (tx, ty) = item.toWorld(0f, -item.h / 2)
        val (ux, uy) = item.toWorld(0f, -item.h / 2 - 1f)
        val len = hypot((screenX(ux) - screenX(tx)).toDouble(), (screenY(uy) - screenY(ty)).toDouble()).toFloat().coerceAtLeast(0.0001f)
        val reach = ROTATE_REACH_DP * density
        val rx = screenX(tx) + (screenX(ux) - screenX(tx)) / len * reach
        val ry = screenY(ty) + (screenY(uy) - screenY(ty)) / len * reach
        return Handles(corners, screenX(tx) to screenY(ty), rx to ry)
    }

    private fun handleAt(sx: Float, sy: Float): Drag? {
        val item = selected ?: return null
        val h = handles() ?: return null
        val touch = HANDLE_TOUCH_DP * density
        fun near(p: Pair<Float, Float>) = hypot(p.first - sx, p.second - sy) <= touch
        if (near(h.rotate)) return Drag.Rotate(item.id)
        val signs = listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1)
        val best = h.corners.indices.filter { near(h.corners[it]) }
            .minByOrNull { hypot(h.corners[it].first - sx, h.corners[it].second - sy) } ?: return null
        return Drag.Resize(item.id, signs[best].first, signs[best].second)
    }

    // ---- gestures (screen pixels)

    fun tap(sx: Float, sy: Float) {
        if (editingId != null) {
            finishEditing()
            selectedId = null
            return
        }
        val kind = placing
        if (kind != null) {
            place(kind, worldX(sx), worldY(sy))
            return
        }
        val hit = itemAt(sx, sy)
        when {
            hit == null -> selectedId = null
            hit.id == selectedId && hit.kind != ItemKind.Box -> startEditing(hit.id)
            else -> selectedId = hit.id
        }
    }

    fun longPress(sx: Float, sy: Float) {
        if (editingId != null) finishEditing()
        val hit = itemAt(sx, sy, includeLocked = true) ?: return
        placing = null
        selectedId = hit.id
    }

    fun dragStart(sx: Float, sy: Float) {
        if (editingId != null) finishEditing()
        val wx = worldX(sx)
        val wy = worldY(sy)
        drag = when {
            placing == ItemKind.Box -> {
                val box = newItem(ItemKind.Box, wx, wy).copy(w = 1f, h = 1f)
                live { it + box }
                selectedId = box.id
                Drag.DrawBox(box.id, wx, wy)
            }
            placing != null -> Drag.Pan
            else -> handleAt(sx, sy) ?: itemAt(sx, sy)?.let {
                selectedId = it.id
                Drag.Move(it.id, wx, wy)
            } ?: Drag.Pan
        }
    }

    fun dragTo(sx: Float, sy: Float, dx: Float, dy: Float) {
        val wx = worldX(sx)
        val wy = worldY(sy)
        when (val d = drag) {
            is Drag.Move -> {
                live { list -> list.map { if (it.id == d.id) it.moveBy(wx - d.lastX, wy - d.lastY) else it } }
                drag = d.copy(lastX = wx, lastY = wy)
            }
            is Drag.Resize -> live { list ->
                list.map { if (it.id == d.id) fitText(it.resizeCorner(d.sx, d.sy, wx, wy)) else it }
            }
            is Drag.Rotate -> live { list -> list.map { if (it.id == d.id) it.rotateToward(wx, wy) else it } }
            is Drag.DrawBox -> live { list ->
                list.map {
                    if (it.id != d.id) {
                        it
                    } else {
                        it.copy(
                            x = (d.startX + wx) / 2f,
                            y = (d.startY + wy) / 2f,
                            w = abs(wx - d.startX),
                            h = abs(wy - d.startY),
                        )
                    }
                }
            }
            Drag.Pan -> camera.value = cam.panBy(dx, dy, density)
            null -> Unit
        }
    }

    fun dragEnd() {
        val d = drag
        drag = null
        if (d is Drag.DrawBox) {
            // A box too small to see becomes a standard one where the finger started.
            live { list ->
                list.map {
                    if (it.id == d.id && (it.w < Defaults.MIN_SIZE || it.h < Defaults.MIN_SIZE)) {
                        it.copy(x = d.startX, y = d.startY, w = Defaults.BOX_W, h = Defaults.BOX_H)
                    } else {
                        it
                    }
                }
            }
            placing = null
        }
        endLive()
    }

    /** Two fingers: move and zoom the board. Ends any one-finger drag first. */
    fun transform(cx: Float, cy: Float, panX: Float, panY: Float, zoom: Float) {
        if (drag != null) dragEnd()
        camera.value = cam.panBy(panX, panY, density).zoomAround(zoom, cx, cy, width, height, density)
    }

    // ---- items

    private fun newItem(kind: ItemKind, wx: Float, wy: Float): Item {
        val base = Item(id = newId(), kind = kind, x = wx, y = wy, w = 0f, h = 0f, color = Palette.defaultFor(kind))
        return when (kind) {
            ItemKind.Sticky -> base.copy(w = Defaults.STICKY_SIZE, h = Defaults.STICKY_SIZE)
            ItemKind.Box -> base.copy(w = Defaults.BOX_W, h = Defaults.BOX_H)
            ItemKind.Text -> fitText(base.copy(w = Defaults.TEXT_W, h = Defaults.TEXT_SIZE))
        }
    }

    /** Puts a new item with its middle at the board point, selects it, and opens typing for text. */
    fun place(kind: ItemKind, wx: Float, wy: Float): Item {
        val item = newItem(kind, wx, wy)
        placing = null
        if (kind == ItemKind.Box) {
            change { it + item }
            selectedId = item.id
        } else {
            // Placing and typing count as one step, so one undo takes the new note away.
            if (editingId != null) finishEditing()
            val before = items
            items = before + item
            startEditing(item.id)
            editBefore = before
        }
        return item
    }

    /** Puts a new item in the middle of what's on screen, a step aside if something already sits there. */
    fun placeInView(kind: ItemKind): Item {
        var wx = cam.centerX
        var wy = cam.centerY
        while (items.any { abs(it.x - wx) < 4f && abs(it.y - wy) < 4f }) {
            wx += 24f
            wy += 24f
        }
        return place(kind, wx, wy)
    }

    /** Text items are as tall as their wrapped text. */
    private fun fitText(item: Item): Item {
        if (item.kind != ItemKind.Text) return item
        val h = textHeight.of(item.copy(text = item.text.ifEmpty { " " }))
        // Keep the top edge where it is when the height changes.
        val dh = h - item.h
        val (nx, ny) = item.toWorld(0f, dh / 2f)
        return item.copy(h = h, x = nx, y = ny)
    }

    fun select(id: String?) {
        if (editingId != null && editingId != id) finishEditing()
        selectedId = id
    }

    fun startEditing(id: String) {
        val item = items.firstOrNull { it.id == id } ?: return
        if (item.kind == ItemKind.Box || item.locked) return
        if (editingId == id) return
        if (editingId != null) finishEditing()
        editBefore = items
        selectedId = id
        editingId = id
        placing = null
        bringIntoTypingView(item)
    }

    fun setText(text: String) {
        val id = editingId ?: return
        items = items.map { if (it.id == id) fitText(it.copy(text = text)) else it }
    }

    fun finishEditing() {
        val id = editingId ?: return
        editingId = null
        val before = editBefore ?: items
        editBefore = null
        // Empty text goes away. An empty sticky stays: it's still a note to fill in later.
        val after = items.filterNot { it.id == id && it.kind == ItemKind.Text && it.text.isBlank() }
        commit(before, after)
    }

    /** Scrolls the board so the item being typed in sits in the top part, above the keyboard. */
    private fun bringIntoTypingView(item: Item) {
        val top = item.bounds()[1]
        val sy = screenY(top)
        val goal = height * 0.18f
        if (sy > height * 0.35f || sy < 0f) camera.value = cam.panBy(0f, goal - sy, density)
    }

    /** Sets the color the one-tap colors change (see [Item.mainColor]). */
    fun setMainColor(argb: Long) = restyle { it.withMainColor(argb) }

    fun setFilled(filled: Boolean) = restyle { if (filled) it.asFilled() else it.asOutline() }

    /** Changes the selected item's look as one undo step. Text is measured again. */
    fun restyle(block: (Item) -> Item) {
        val id = selectedId ?: return
        updateItem(id) { fitText(block(it)) }
    }

    /** Changes the selected item's look while a slider moves; [restyleDone] makes it one undo step. */
    fun restyleLive(block: (Item) -> Item) {
        val id = selectedId ?: return
        live { list -> list.map { if (it.id == id) fitText(block(it)) else it } }
    }

    fun restyleDone() = endLive()

    /** Colors on this board that aren't one-tap colors, newest first, for picking again. */
    fun colorsInUse(limit: Int = 6): List<Long> {
        val presets = Palette.argb.toSet()
        val out = LinkedHashSet<Long>()
        for (item in items.asReversed()) {
            for (c in listOf(item.fillColor, item.strokeColor, item.inkColor)) {
                if (c != Look.NONE && c != Look.AUTO && c !in presets) out += c
            }
            if (out.size >= limit) break
        }
        return out.take(limit)
    }

    fun toggleLock() {
        val id = selectedId ?: return
        if (editingId == id) finishEditing()
        updateItem(id) { it.copy(locked = !it.locked) }
    }

    fun bringToFront() {
        val item = selected ?: return
        change { list -> list.filterNot { it.id == item.id } + list.first { it.id == item.id } }
    }

    fun sendToBack() {
        val item = selected ?: return
        change { list -> listOf(list.first { it.id == item.id }) + list.filterNot { it.id == item.id } }
    }

    fun duplicate() {
        if (editingId != null) finishEditing()
        val item = selected ?: return
        val step = 24f
        val copy = item.copy(id = newId(), x = item.x + step, y = item.y + step, locked = false)
        change { list ->
            val at = list.indexOfFirst { it.id == item.id }
            list.toMutableList().apply { add(at + 1, copy) }
        }
        selectedId = copy.id
    }

    fun delete() {
        val id = selectedId ?: return
        if (editingId == id) finishEditing()
        change { list -> list.filterNot { it.id == id } }
        selectedId = null
    }

    fun undo() {
        if (editingId != null) finishEditing()
        if (liveBefore != null) return
        items = history.undo(items) ?: return
        flags()
    }

    fun redo() {
        if (editingId != null) finishEditing()
        if (liveBefore != null) return
        items = history.redo(items) ?: return
        flags()
    }

    /** Back: stop typing, then let go of the selection, then leave the board. True if handled. */
    fun back(): Boolean = when {
        editingId != null -> {
            finishEditing()
            true
        }
        placing != null -> {
            placing = null
            true
        }
        selectedId != null -> {
            selectedId = null
            true
        }
        else -> false
    }

    /** The view that shows everything on the board, or null if it's empty. */
    fun extent(): FloatArray? = com.emilioeh.cudo.model.itemsBounds(items)

    companion object {
        const val HANDLE_TOUCH_DP = 24f
        const val ROTATE_REACH_DP = 30f
    }
}

/** Screen positions of the selection handles: corners (TL, TR, BR, BL), the top middle, and the turn handle. */
data class Handles(
    val corners: List<Pair<Float, Float>>,
    val topMiddle: Pair<Float, Float>,
    val rotate: Pair<Float, Float>,
)

