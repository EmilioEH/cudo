package com.emilioeh.cudo.edit

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emilioeh.cudo.model.Arrange
import com.emilioeh.cudo.model.PickKind
import com.emilioeh.cudo.model.Tidy
import com.emilioeh.cudo.model.Angles
import com.emilioeh.cudo.model.hiddenIds
import com.emilioeh.cudo.model.insideFrame
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Crop
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Device
import com.emilioeh.cudo.model.History
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.NameBy
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.Shape
import com.emilioeh.cudo.model.StitchMath
import com.emilioeh.cudo.model.Collage
import com.emilioeh.cudo.model.StitchPart
import com.emilioeh.cudo.model.itemsBounds
import com.emilioeh.cudo.model.routeLines
import com.emilioeh.cudo.model.squareSnap
import com.emilioeh.cudo.model.strokeItem
import com.emilioeh.cudo.data.NewColors
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** How tall an item's wrapped text is, in board units, at its font, size and width. */
fun interface TextHeight {
    fun of(item: Item): Float
}

/** What a one-finger drag is doing. */
sealed interface Drag {
    /** Moves the picked items, and [carry]: what sits on a picked frame. */
    data class Move(
        val id: String,
        val lastX: Float,
        val lastY: Float,
        val carry: Set<String> = emptySet(),
        /** Where the finger started, and how far the items have been moved since, after snapping. */
        val startX: Float = lastX,
        val startY: Float = lastY,
        val movedX: Float = 0f,
        val movedY: Float = 0f,
    ) : Drag
    /** Sizes by the corner ([sx], [sy]); the corner sits ([offX], [offY]) from the finger, on the board. */
    data class Resize(val id: String, val sx: Int, val sy: Int, val offX: Float = 0f, val offY: Float = 0f) : Drag
    data class Rotate(val id: String) : Drag
    /** Sizes a picked group by its corner ([sx], [sy]), from the items and their [box] as they were. */
    data class GroupResize(val sx: Int, val sy: Int, val start: List<Item>, val box: FloatArray) : Drag
    data class DrawBox(val id: String, val startX: Float, val startY: Float) : Drag
    /** Draws a new line from where the finger went down. */
    data class DrawLine(val id: String, val startX: Float, val startY: Float) : Drag
    /** Moves one end of a line: the start when [start] is true. */
    data class LineEnd(val id: String, val start: Boolean, val offX: Float = 0f, val offY: Float = 0f) : Drag
    /** Draws a selection box from where the finger went down on empty board. */
    data class SelectBox(val startX: Float, val startY: Float) : Drag
    /** Moves a crop edge: [sx] and [sy] are -1 or 1 for the side that moves, 0 for neither. */
    data class CropSide(val sx: Int, val sy: Int) : Drag
    /** Slides the crop around the picture. */
    data class CropMove(val lastU: Float, val lastV: Float) : Drag
    data object Pan : Drag
    /** Draws a pencil stroke through the points the finger has passed, on the board. */
    class Ink(val id: String, val pts: MutableList<Pair<Float, Float>>) : Drag
    /** Rubs out pencil strokes under the finger; the last point it rubbed at, on the board. */
    data class Erase(val lastX: Float, val lastY: Float) : Drag
    /** Moves corner [index] of a shape; the corner sits ([offX], [offY]) from the finger, on the board. */
    data class Vertex(val id: String, val index: Int, val offX: Float = 0f, val offY: Float = 0f) : Drag
}

/** How one finger works on the board: see [BoardEditor.mode]. */
enum class BoardMode { Cudo, Select, Pan }

/** Ways to line up two or more picked items. */
enum class Align { Left, Center, Right, Top, Middle, Bottom }

/** A picture that was just added to the board's photos folder, with its size in pixels. */
data class NewPhoto(val src: String, val width: Int, val height: Int)

/**
 * A stitch to open: the screenshots to start from, and what it's for. [fromPhone] means pick
 * screenshots from the phone first. [replacing] are photos on the board the stitch takes the
 * place of; [editing] is a stitched photo being changed.
 */
data class StitchAsk(
    val parts: List<StitchPart>,
    val fromPhone: Boolean = false,
    val replacing: List<String> = emptyList(),
    /** Side by side instead of one under the next. */
    val across: Boolean = false,
    val editing: String? = null,
)

/**
 * A collage to open. [fromPhone] means pick photos from the phone first. [replacing] are photos
 * on the board the collage takes the place of; [editing] is a collage photo being changed.
 */
data class CollageAsk(
    val collage: Collage,
    val fromPhone: Boolean = false,
    val replacing: List<String> = emptyList(),
    val editing: String? = null,
)

/**
 * Everything that happens on an open board: its items, what's selected or being typed in,
 * the tool in hand, and undo. Screen positions are in pixels; [viewport] says how big the
 * board area is and how many pixels make a dp.
 */
@Stable
/** A rounded box from test build 0.1.17 opens as a box with round corners, which replaced it. */
internal fun upgrade(item: Item): Item =
    if (item.shape == Shape.Rounded) item.copy(shape = Shape.Box, corner = kotlin.math.min(item.w, item.h) * 0.2f) else item

private const val ZOOM_CATCH = 0.05f

class BoardEditor(
    initial: List<Item>,
    val camera: MutableState<Camera>,
    private val textHeight: TextHeight,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    var items by mutableStateOf(routeLines(initial.map(::upgrade)))
        private set
    /** Every picked item. One item is the usual case; a selection box or Select more picks several. */
    var selectedIds by mutableStateOf<Set<String>>(emptySet())
        private set
    /** The picked item when exactly one is picked. */
    val selectedId: String? get() = selectedIds.singleOrNull()

    /** Select more: taps add or remove items instead of picking just one. Goes off when nothing is picked. */
    var addMode by mutableStateOf(false)

    /** Move: one finger on empty board moves the board instead of drawing a selection box. */
    var panMode by mutableStateOf(true)

    /**
     * How one finger works on the board, from the mode button by the map. Cudo moves what it drags
     * and picks what it taps, and empty board moves the board. Select draws a pick box with any
     * drag and taps add or remove items. Pan only moves the board.
     */
    var mode by mutableStateOf(BoardMode.Cudo)
        private set

    /** Pan: one finger only moves the board, and nothing on it can be picked or moved. */
    val panOnly: Boolean get() = mode == BoardMode.Pan

    /** Changes how one finger works. Pan lets go of what's picked; Select stops any tool in hand. */
    fun switchMode(to: BoardMode) {
        if (to != BoardMode.Cudo) {
            if (editingId != null) finishEditing()
            if (croppingId != null) cancelCrop()
            placing = null
            erasing = false
            addMode = false
        }
        if (to == BoardMode.Pan) pick(null)
        mode = to
    }

    /** Switches between Pan and Cudo. Pan lets go of what's picked. */
    fun switchPan(on: Boolean) = switchMode(if (on) BoardMode.Pan else BoardMode.Cudo)

    /** The selection box being drawn, in board units: left, top, right, bottom. */
    var selectBox by mutableStateOf<FloatArray?>(null)
        private set
    var editingId by mutableStateOf<String?>(null)
        private set

    /** The photo being cropped, if any. Its crop changes only when the crop is done. */
    var croppingId by mutableStateOf<String?>(null)
        private set
    /** The crop as it's being dragged. */
    var cropDraft by mutableStateOf(Crop.FULL)
        private set
    private var cropBase: Item? = null

    /** The kind of item the next tap places, or null for the select tool. */
    var placing by mutableStateOf<ItemKind?>(null)

    /** The line tool makes arrows when true and plain lines when false. */
    var lineHeads by mutableStateOf(true)

    /** New lines are straight, curved or angled: whatever was picked last. */
    var lineRoute by mutableStateOf(Route.Straight)

    /** The shape the box tool makes. */
    var boxShape by mutableStateOf(Shape.Box)

    /** The color and shape new sticky notes come in. */
    var stickyColor by mutableStateOf(Palette.defaultFor(ItemKind.Sticky))
    var stickyWide by mutableStateOf(false)

    /** The color the last note was given, which a new note takes. Null until a note exists. */
    var stickyFill by mutableStateOf(items.lastOrNull { it.kind == ItemKind.Sticky }?.fillColor)
        private set

    /** While the pencil is out ([placing] is [ItemKind.Draw]): true when the finger rubs strokes out instead. */
    var erasing by mutableStateOf(false)

    /**
     * The pencil's color and thickness, held as a stroke with no points. While the pencil is out
     * and nothing is picked, style changes from the panel go here.
     */
    var pen by mutableStateOf(
        Item(id = "pen", kind = ItemKind.Draw, x = 0f, y = 0f, w = 0f, h = 0f, color = Palette.BLACK, strokeArgb = Palette.argb[Palette.BLACK], strokeWidth = Defaults.PEN_WIDTH),
    )
        private set

    /** The colors new items start in, from the settings. */
    var newColors by mutableStateOf(NewColors())

    /** How far apart the board's dots are, in board units. */
    var gridStep by mutableStateOf(16f)

    /** The magnet: whether moved and resized items snap to the dots and to each other. */
    var snapping by mutableStateOf(false)

    /** The red lines and gaps showing over the board while something moves or is measured. */
    var snapView by mutableStateOf<com.emilioeh.cudo.model.SnapView?>(null)

    /** Whether the pencil's color was changed on this board, so the setting no longer decides it. */
    private var penChanged = false

    /** Whether the pencil is out. */
    val drawing: Boolean get() = placing == ItemKind.Draw

    /** Takes out the pencil: one finger draws on the board until [stopDrawing]. */
    fun startDrawing() {
        if (editingId != null) finishEditing()
        if (croppingId != null) cancelCrop()
        pick(null)
        addMode = false
        erasing = false
        mode = BoardMode.Cudo
        if (!penChanged) pen = pen.copy(strokeArgb = newColors.pen)
        placing = ItemKind.Draw
    }

    /** Puts the pencil away. */
    fun stopDrawing() {
        if (placing == ItemKind.Draw) placing = null
        erasing = false
    }

    /** A stitch waiting to be opened by the screen, or null. The screen clears it. */
    var stitchAsk by mutableStateOf<StitchAsk?>(null)

    /** A collage waiting to be opened by the screen, or null. The screen clears it. */
    var collageAsk by mutableStateOf<CollageAsk?>(null)

    /** The screen size a tap with the frame tool makes. */
    var frameDevice by mutableStateOf<Device?>(null)

    /** A short message for the screen to show, such as why nothing happened. The screen clears it. */
    var note by mutableStateOf<String?>(null)

    /** A word or two the screen shows only briefly, such as "Undone" after a two-finger tap. The screen clears it. */
    var blip by mutableStateOf<String?>(null)

    /** Where on screen a long press on empty board opened the add ring, or null while it's closed. */
    var quickAdd by mutableStateOf<Pair<Float, Float>?>(null)

    /** The board point the next added item goes to, set by a long press on empty board. */
    var addAt: Pair<Float, Float>? = null

    /** The last tap on empty board, for two quick taps that add a sticky note. */
    private var lastEmptyTap: Triple<Long, Float, Float>? = null

    /**
     * What the export dialog is for: a frame or photo id, [EXPORT_BOARD] for the whole board,
     * [EXPORT_PICKED] for the picked items, or null when it's closed.
     */
    var exportTarget by mutableStateOf<String?>(null)

    private var lastCornerTap = 0L
    private var lastCornerFrame: String? = null

    /** The item a line end would attach to if the finger let go now. */
    var attachHover by mutableStateOf<String?>(null)
        private set

    /** Shows a dot on each corner of the picked shape, to move or round its corners one at a time. */
    var pointsOn by mutableStateOf(false)

    private var vertexPick by mutableStateOf(-1 to "")

    /** The corner picked by a tap on its dot while [pointsOn], or -1. */
    val pickedVertex: Int get() = vertexPick.takeIf { pointsOn && it.second == selectedId }?.first ?: -1

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    private val history = History()
    private var liveBefore: List<Item>? = null
    private var editBefore: List<Item>? = null
    private var drag: Drag? = null

    /**
     * Where the finger is, in screen pixels, while it drags something exact (a handle, an arrow
     * end, a crop edge, a new box or line, or a small item), so a magnifier can show what it covers.
     * Null the rest of the time.
     */
    var loupe by mutableStateOf<Pair<Float, Float>?>(null)
        private set

    /**
     * The exact point being moved, in screen pixels, which the magnifier centers on. It can sit a
     * little away from the finger when the finger took a handle off-center. Null with [loupe].
     */
    var loupeTarget by mutableStateOf<Pair<Float, Float>?>(null)
        private set

    /** While the eyedropper is out: how to put the picked color on the picked items. */
    var colorPick by mutableStateOf<((Item, Long) -> Item)?>(null)
        private set

    /** The color under the finger while the eyedropper drags. */
    var pickedColor by mutableStateOf<Long?>(null)
        private set

    /** Colors taken with the eyedropper, newest first. */
    var recentColors by mutableStateOf<List<Long>>(emptyList())
        private set

    /** Takes out the eyedropper; the next touch on the board picks a color for [apply]. */
    fun startColorPick(apply: (Item, Long) -> Item) {
        colorPick = apply
        pickedColor = null
    }

    /** Puts the eyedropper away without picking. */
    fun cancelColorPick() {
        colorPick = null
        pickedColor = null
        loupe = null
        loupeTarget = null
    }

    /** Shows the magnifier at the finger and the color under it, while the eyedropper drags. */
    fun colorPickAt(sx: Float, sy: Float, argb: Long) {
        loupe = sx to sy
        loupeTarget = null
        pickedColor = argb
    }

    /** The finger lifted: the color under it goes on the picked items and into the recent colors. */
    fun finishColorPick() {
        val apply = colorPick
        val c = pickedColor
        cancelColorPick()
        if (apply == null || c == null) return
        restyle { apply(it, c) }
        recentColors = (listOf(c) + recentColors.filter { it != c }).take(6)
    }

    /** A short label shown by the finger while sizing, turning or drawing: a size or an angle. */
    var readout by mutableStateOf<Readout?>(null)
        private set

    // Kept as state so things drawn from the view size, like the mini map, follow a resize.
    var width by mutableFloatStateOf(1f)
        private set
    var height by mutableFloatStateOf(1f)
        private set
    var density = 1f
        private set

    fun viewport(width: Float, height: Float, density: Float) {
        val changed = width != this.width || height != this.height
        this.width = max(1f, width)
        this.height = max(1f, height)
        this.density = max(0.1f, density)
        // Folding or unfolding while typing keeps the text you're typing in sight.
        if (changed && editingId != null) keepTypingInView()
    }

    // ---- typing room

    /** The top of the clear part of the board while typing, in pixels: below the top bar. */
    private var clearTop = 0f
    /** How far up from the bottom the keyboard and the Done button reach, in pixels. */
    private var clearBelow = 0f
    /** The view before typing moved it, to go back to when typing is done. */
    private var viewBeforeTyping: Camera? = null
    /** The view as typing last left it. If you moved the board since, it stays where you put it. */
    private var viewFromTyping: Camera? = null

    /**
     * Tells the editor which part of the board stays clear while typing: [top] pixels from the top
     * (the top bar) and [below] pixels from the bottom (the keyboard and the Done button). The
     * screen calls this as the keyboard slides in and out, so the text moves with it.
     */
    fun typingRoom(top: Float, below: Float) {
        if (top == clearTop && below == clearBelow) return
        clearTop = max(0f, top)
        clearBelow = max(0f, below)
        if (editingId != null) keepTypingInView()
    }

    /**
     * Moves the board just enough that the item being typed in sits in the clear part of the
     * screen, between the top bar and the keyboard. Text grows downward, so a text too tall to fit
     * shows its end, where you're typing; a note too tall to fit shows its middle.
     */
    private fun keepTypingInView() {
        val item = editing ?: return
        val b = item.bounds()
        val margin = 12f * density
        val roomTop = clearTop + margin
        val roomBottom = height - clearBelow - margin
        if (roomBottom - roomTop < 24f * density) return
        val top = screenY(b[1])
        val bottom = screenY(b[3])
        val dy = when {
            bottom - top > roomBottom - roomTop ->
                if (item.kind == ItemKind.Text) roomBottom - bottom else (roomTop + roomBottom) / 2f - (top + bottom) / 2f
            bottom > roomBottom -> roomBottom - bottom
            top < roomTop -> roomTop - top
            else -> 0f
        }
        val left = screenX(b[0])
        val right = screenX(b[2])
        val dx = when {
            right - left > width - 2 * margin -> 0f
            right > width - margin -> width - margin - right
            left < margin -> margin - left
            else -> 0f
        }
        if (abs(dx) < 0.5f && abs(dy) < 0.5f) return
        val moved = cam.panBy(dx, dy, density)
        camera.value = moved
        viewFromTyping = moved
    }

    /** After typing, puts the board back where it was, unless you moved it yourself meanwhile. */
    private fun restoreViewAfterTyping() {
        val before = viewBeforeTyping
        val after = viewFromTyping
        viewBeforeTyping = null
        viewFromTyping = null
        if (before != null && after != null && cam == after) camera.value = before
    }

    val selected: Item? get() = selectedId?.let { id -> items.firstOrNull { it.id == id } }
    /** Picked items, back to front. */
    val picked: List<Item> get() = selectedIds.let { ids -> if (ids.isEmpty()) emptyList() else items.filter { it.id in ids } }

    private fun pick(id: String?) = setPicked(setOfNotNull(id))

    /** Picks [ids], and the rest of any group one of them belongs to, unless [whole] is false. */
    private fun setPicked(ids: Set<String>, whole: Boolean = true) {
        selectedIds = if (whole) withGroups(ids) else ids
        if (ids.isEmpty()) addMode = false
    }

    private fun withGroups(ids: Set<String>): Set<String> {
        val groups = items.filter { it.id in ids && it.group.isNotEmpty() }.mapTo(HashSet()) { it.group }
        if (groups.isEmpty()) return ids
        return ids + items.filter { it.group in groups }.map { it.id }
    }

    /** Adds or takes away an item, with the rest of its group. */
    private fun togglePicked(id: String) {
        val all = withGroups(setOf(id))
        setPicked(if (id in selectedIds) selectedIds - all else selectedIds + all)
    }

    /** The group that is picked, when the picked items are exactly one whole group. */
    val pickedGroup: String?
        get() {
            val ids = selectedIds
            if (ids.size < 2) return null
            val g = items.firstOrNull { it.id in ids }?.group ?: return null
            if (g.isEmpty()) return null
            val members = items.filter { it.group == g }.mapTo(HashSet()) { it.id }
            return if (members == ids) g else null
        }

    /** True when two or more items are picked and they aren't already one group. */
    val canGroup: Boolean get() = selectedIds.size >= 2 && pickedGroup == null

    /** True when any picked item is in a group. */
    val canUngroup: Boolean get() = items.any { it.id in selectedIds && it.group.isNotEmpty() }

    /** Makes the picked items one group, so they're picked, moved and sized together. */
    fun group() {
        if (!canGroup) return
        if (editingId != null) finishEditing()
        val ids = selectedIds
        val g = newId()
        change { list -> list.map { if (it.id in ids) it.copy(group = g) else it } }
        setPicked(ids)
    }

    /** Puts in the helper's result as one step that undo takes back, and picks [pick]. */
    fun applyHelper(after: List<Item>, pick: Set<String>) {
        if (editingId != null) finishEditing()
        if (liveBefore != null) return
        commit(items, after)
        setPicked(pick.filterTo(LinkedHashSet()) { id -> items.any { it.id == id } }, whole = false)
    }

    /** A new id for an item the helper adds. */
    fun helperId(): String = newId()

    /** Lets the picked items go back to being picked one by one. They stay picked for now. */
    fun ungroup() {
        if (!canUngroup) return
        val ids = selectedIds
        change { list -> list.map { if (it.id in ids) it.copy(group = "") else it } }
        setPicked(ids, whole = false)
    }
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
        val routed = routeLines(after)
        items = routed
        if (before != routed) history.record(before)
        flags()
    }

    private fun flags() {
        canUndo = history.canUndo
        canRedo = history.canRedo
        if (selectedIds.isNotEmpty()) {
            val present = items.mapTo(HashSet()) { it.id }
            if (selectedIds.any { it !in present }) setPicked(selectedIds.filterTo(LinkedHashSet()) { it in present })
        }
        if (editingId != null && items.none { it.id == editingId }) editingId = null
        if (croppingId != null && items.none { it.id == croppingId }) cancelCrop()
    }

    private fun change(block: (List<Item>) -> List<Item>) {
        if (liveBefore != null) return // a drag owns the items right now
        commit(items, block(items))
    }

    private fun updateItem(id: String, block: (Item) -> Item) = change { list -> list.map { if (it.id == id) block(it) else it } }

    private fun live(block: (List<Item>) -> List<Item>) {
        if (liveBefore == null) liveBefore = items
        items = routeLines(block(items))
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
        val hid = hiddenIds(items)
        return items.lastOrNull { it.id !in hid && (includeLocked || !it.locked) && it.contains(wx, wy, slop) }
    }

    /**
     * The front-most item a line end at the board point would attach to: any item but a line,
     * locked ones too, touched anywhere inside.
     */
    fun attachTargetAt(wx: Float, wy: Float, exclude: Set<String> = emptySet()): Item? {
        val slop = 4f * unitsPerPx * density
        val hid = hiddenIds(items)
        return items.lastOrNull { it.id !in hid && !it.isLine && it.id !in exclude && it.covers(wx, wy, slop) }
    }

    /** What sits on a frame and moves with it: unlocked items in front of it with their middle on it. */
    fun frameContents(frame: Item, list: List<Item> = items): List<Item> =
        insideFrame(frame, list).filter { !it.locked }

    /** Everything on the picked frames that isn't picked itself. */
    private fun carriedBy(ids: Set<String>, list: List<Item> = items): Set<String> {
        val out = LinkedHashSet<String>()
        for (f in list) if (f.id in ids && f.kind == ItemKind.Frame && !f.locked) {
            for (c in frameContents(f, list)) if (c.id !in ids) out += c.id
        }
        return out
    }

    /** The frame whose bottom-right corner is under the screen point: the picked one first. */
    private fun frameCornerAt(sx: Float, sy: Float): Item? {
        val touch = HANDLE_TOUCH_DP * density
        fun near(f: Item): Boolean {
            val (x, y) = f.toWorld(f.w / 2, f.h / 2)
            return hypot(screenX(x) - sx, screenY(y) - sy) <= touch
        }
        selected?.let { if (it.kind == ItemKind.Frame && !it.locked && near(it)) return it }
        return items.lastOrNull { it.kind == ItemKind.Frame && !it.locked && !it.hidden && near(it) }
    }

    /**
     * Fits the frame around what sits on it, with a little room to spare. Says so when nothing
     * sits on it. True when it changed.
     */
    fun fitFrame(id: String): Boolean {
        if (editingId != null) finishEditing()
        val frame = items.firstOrNull { it.id == id && it.kind == ItemKind.Frame && !it.locked } ?: return false
        val b = itemsBounds(frameContents(frame))
        if (b == null) {
            note = "Nothing sits on this frame yet, so there's nothing to fit it to."
            return false
        }
        val pad = Defaults.FIT_PAD
        val fitted = frame.copy(
            x = (b[0] + b[2]) / 2,
            y = (b[1] + b[3]) / 2,
            w = b[2] - b[0] + 2 * pad,
            h = b[3] - b[1] + 2 * pad,
        )
        if (fitted == frame) return false
        updateItem(id) { fitted }
        return true
    }

    /** Where the selected item's handles are on screen. */
    fun handles(): Handles? {
        if (selected == null) return groupHandles()
        val item = selected ?: return null
        if (pointsItem != null) return null
        if (item.locked || editingId == item.id || croppingId != null) return null
        val spread = HANDLE_SPREAD_DP * density
        if (item.isLine) {
            var ends = listOf(item.lineStart(), item.lineEnd()).map { (x, y) -> screenX(x) to screenY(y) }
            // A short line's ends move apart on screen, so each can still be taken.
            val mx = (ends[0].first + ends[1].first) / 2
            val my = (ends[0].second + ends[1].second) / 2
            val half = hypot(ends[1].first - mx, ends[1].second - my)
            if (half < spread) {
                val (dx, dy) = if (half > 0.01f) (ends[1].first - mx) / half to (ends[1].second - my) / half else 1f to 0f
                ends = listOf(mx - dx * spread to my - dy * spread, mx + dx * spread to my + dy * spread)
            }
            return Handles(ends, ends[0], null)
        }
        // The item's own across and down directions on screen, and how many pixels a board unit is.
        val cx = screenX(item.x)
        val cy = screenY(item.y)
        val (ax, ay) = item.toWorld(1f, 0f)
        val (bx, by) = item.toWorld(0f, 1f)
        val ux = screenX(ax) - cx
        val uy = screenY(ay) - cy
        val vx = screenX(bx) - cx
        val vy = screenY(by) - cy
        val pu = hypot(ux, uy).coerceAtLeast(0.0001f)
        val pv = hypot(vx, vy).coerceAtLeast(0.0001f)
        // A small item's handles sit a little outside it, so they never pile up on each other.
        val ha = max(item.w / 2 * pu, spread)
        val hb = max(item.h / 2 * pv, spread)
        val corners = listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).map { (sx, sy) ->
            cx + sx * ha * ux / pu + sy * hb * vx / pv to cy + sx * ha * uy / pu + sy * hb * vy / pv
        }
        val tx = cx - hb * vx / pv
        val ty = cy - hb * vy / pv
        val reach = ROTATE_REACH_DP * density
        val rx = tx - vx / pv * reach
        val ry = ty - vy / pv * reach
        return Handles(corners, tx to ty, if (item.kind.turns) rx to ry else null)
    }

    /**
     * A selected item too small to touch: a finger close to its middle, but not on a handle,
     * picks it up to move it.
     */
    private fun tinyGrab(sx: Float, sy: Float): Item? {
        val item = selected ?: return null
        if (item.locked || item.isLine || editingId != null || croppingId != null) return null
        val spread = HANDLE_SPREAD_DP * density
        val b = item.bounds()
        val small = screenX(b[2]) - screenX(b[0]) < 2 * spread || screenY(b[3]) - screenY(b[1]) < 2 * spread
        return if (small && hypot(screenX(item.x) - sx, screenY(item.y) - sy) <= spread) item else null
    }

    /** A picked group gets corners on the box around it, to size the whole group. */
    private fun groupHandles(): Handles? {
        if (pickedGroup == null || editingId != null || croppingId != null) return null
        val members = picked
        if (members.any { it.locked }) return null
        val b = com.emilioeh.cudo.model.itemsBounds(members) ?: return null
        val pad = GROUP_PAD_DP * density
        val l = screenX(b[0]) - pad
        val t = screenY(b[1]) - pad
        val r = screenX(b[2]) + pad
        val bt = screenY(b[3]) + pad
        return Handles(listOf(l to t, r to t, r to bt, l to bt), (l + r) / 2 to t, null)
    }

    /** The picked shape while its corner dots show. */
    private val pointsItem: Item?
        get() = selected?.takeIf { pointsOn && picked.size == 1 && it.hasPoints && !it.locked && editingId == null && croppingId == null }

    /** Where the picked shape's corner dots are on screen, while [pointsOn]. */
    fun vertexDots(): List<Pair<Float, Float>> {
        val item = pointsItem ?: return emptyList()
        return item.polygon().indices.map { val (x, y) = item.vertexWorld(it); screenX(x) to screenY(y) }
    }

    private fun vertexAt(sx: Float, sy: Float): Int? {
        val dots = vertexDots()
        val touch = HANDLE_TOUCH_DP * density
        return dots.indices.filter { hypot(dots[it].first - sx, dots[it].second - sy) <= touch }
            .minByOrNull { hypot(dots[it].first - sx, dots[it].second - sy) }
    }

    /** Rounds corner [i] of the picked shape on its own. */
    fun setVertexRound(i: Int, r: Float) = restyle { if (it.id == selectedId && it.hasPoints) it.withRoundAt(i, r) else it }

    /** Rounds corner [i] while a slider or a held button moves. Call [restyleDone] after. */
    fun setVertexRoundLive(i: Int, r: Float) = restyleLive { if (it.id == selectedId && it.hasPoints) it.withRoundAt(i, r) else it }

    /** Puts the picked shape's corners back where its shape has them, all rounded alike. */
    fun resetPoints() = restyle { if (it.id == selectedId && it.hasPoints) it.copy(vertices = emptyList(), vertexRound = emptyList()) else it }

    /**
     * Where the picked item's connect dots are on screen: a little outside the middle of each
     * side (top, right, bottom, left). Drag one to another item to join them with an arrow.
     */
    fun connectDots(): List<Pair<Float, Float>> {
        val item = selected ?: return emptyList()
        if (picked.size != 1 || item.isLine || item.locked || editingId != null || croppingId != null) return emptyList()
        if (placing != null || panOnly || mode != BoardMode.Cudo || drag != null) return emptyList()
        if (pointsItem != null) return emptyList()
        val cx = screenX(item.x)
        val cy = screenY(item.y)
        val (ax, ay) = item.toWorld(1f, 0f)
        val (bx, by) = item.toWorld(0f, 1f)
        val ux = screenX(ax) - cx
        val uy = screenY(ay) - cy
        val vx = screenX(bx) - cx
        val vy = screenY(by) - cy
        val pu = hypot(ux, uy).coerceAtLeast(0.0001f)
        val pv = hypot(vx, vy).coerceAtLeast(0.0001f)
        val spread = HANDLE_SPREAD_DP * density
        val out = CONNECT_OUT_DP * density
        val ha = max(item.w / 2 * pu, spread) + out
        val hb = max(item.h / 2 * pv, spread) + out
        return listOf(
            cx - hb * vx / pv to cy - hb * vy / pv,
            cx + ha * ux / pu to cy + ha * uy / pu,
            cx + hb * vx / pv to cy + hb * vy / pv,
            cx - ha * ux / pu to cy - ha * uy / pu,
        )
    }

    /** The connect dot under the finger, when it's nearer than any handle there. */
    private fun connectAt(sx: Float, sy: Float): Int? {
        val dots = connectDots()
        if (dots.isEmpty()) return null
        val touch = HANDLE_TOUCH_DP * density
        fun dist(p: Pair<Float, Float>) = hypot(p.first - sx, p.second - sy)
        val best = dots.indices.filter { dist(dots[it]) <= touch }.minByOrNull { dist(dots[it]) } ?: return null
        val h = handles()
        val handleNear = h?.let { (it.corners + listOfNotNull(it.rotate)).minOfOrNull(::dist) } ?: Float.MAX_VALUE
        return if (dist(dots[best]) <= handleNear) best else null
    }

    /** Starts an arrow from connect dot [side] of the picked item, curved, with its head at the finger. */
    private fun startConnect(side: Int): Drag? {
        val item = selected ?: return null
        val (dx, dy) = connectDots().getOrNull(side) ?: return null
        val wx = worldX(dx)
        val wy = worldY(dy)
        val line = newItem(ItemKind.Line, wx, wy).withEnds(wx, wy, wx, wy)
            .copy(fromId = item.id, route = Route.Curved, startHead = false, endHead = true)
        live { it + line }
        return Drag.DrawLine(line.id, wx, wy)
    }

    private fun handleAt(sx: Float, sy: Float): Drag? {
        if (selected == null) {
            val h = groupHandles() ?: return null
            val touch = HANDLE_TOUCH_DP * density
            val signs = listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1)
            val best = h.corners.indices.filter { hypot(h.corners[it].first - sx, h.corners[it].second - sy) <= touch }
                .minByOrNull { hypot(h.corners[it].first - sx, h.corners[it].second - sy) } ?: return null
            val members = picked
            val box = com.emilioeh.cudo.model.itemsBounds(members) ?: return null
            return Drag.GroupResize(signs[best].first, signs[best].second, members, box)
        }
        val item = selected ?: return null
        val h = handles() ?: return null
        val touch = HANDLE_TOUCH_DP * density
        fun near(p: Pair<Float, Float>) = hypot(p.first - sx, p.second - sy) <= touch
        if (item.isLine) {
            val best = h.corners.indices.filter { near(h.corners[it]) }
                .minByOrNull { hypot(h.corners[it].first - sx, h.corners[it].second - sy) } ?: return null
            val (ex, ey) = if (best == 0) item.lineStart() else item.lineEnd()
            return Drag.LineEnd(item.id, start = best == 0, offX = ex - worldX(sx), offY = ey - worldY(sy))
        }
        if (h.rotate != null && near(h.rotate)) return Drag.Rotate(item.id)
        val signs = listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1)
        val best = h.corners.indices.filter { near(h.corners[it]) }
            .minByOrNull { hypot(h.corners[it].first - sx, h.corners[it].second - sy) } ?: return null
        val (rsx, rsy) = signs[best]
        val (kx, ky) = item.toWorld(rsx * item.w / 2, rsy * item.h / 2)
        return Drag.Resize(item.id, rsx, rsy, offX = kx - worldX(sx), offY = ky - worldY(sy))
    }

    // ---- gestures (screen pixels)

    fun tap(sx: Float, sy: Float) {
        addAt = null
        if (croppingId != null || panOnly) return
        if (editingId != null) {
            finishEditing()
            pick(null)
            return
        }
        // While the corner dots show, a tap on one picks that corner to round it on its own.
        vertexAt(sx, sy)?.let { i ->
            vertexPick = i to (selectedId ?: "")
            return
        }
        val kind = placing
        if (kind == ItemKind.Draw) {
            // A tap with the pencil leaves a dot; with the eraser it rubs out what's under it.
            val wx = worldX(sx)
            val wy = worldY(sy)
            if (erasing) {
                val gone = strokesNear(listOf(wx to wy))
                if (gone.isNotEmpty()) change { list -> list.filterNot { it.id in gone } }
            } else {
                val dot = strokeItem(newId(), listOf(wx to wy), pen.strokeColor, pen.borderWidth)
                change { it + dot }
            }
            return
        }
        if (kind != null) {
            place(kind, worldX(sx), worldY(sy))
            return
        }
        // Two quick taps on a frame's bottom-right corner fit it to what sits on it.
        val corner = if (addMode) null else frameCornerAt(sx, sy)
        if (corner != null) {
            val now = clock()
            if (lastCornerFrame == corner.id && now - lastCornerTap <= DOUBLE_TAP_MS) {
                lastCornerFrame = null
                pick(corner.id)
                fitFrame(corner.id)
                return
            }
            lastCornerFrame = corner.id
            lastCornerTap = now
        } else {
            lastCornerFrame = null
        }
        val hit = itemAt(sx, sy)
        if (addMode || mode == BoardMode.Select) {
            // Missing an item keeps what's picked, so a near miss doesn't undo a careful pick.
            if (hit != null) togglePicked(hit.id)
            return
        }
        if (hit != null) lastEmptyTap = null
        when {
            hit == null -> {
                // Two quick taps on the same spot of empty board add a sticky note there.
                val now = clock()
                val again = lastEmptyTap?.let { (t, x, y) ->
                    now - t <= DOUBLE_TAP_MS && hypot(sx - x, sy - y) <= DOUBLE_TAP_SLOP_DP * density
                } == true
                if (again) {
                    lastEmptyTap = null
                    stickyWide = false
                    place(ItemKind.Sticky, worldX(sx), worldY(sy))
                } else {
                    lastEmptyTap = Triple(now, sx, sy)
                    pick(null)
                }
            }
            hit.id == selectedId && hit.kind.hasText -> startEditing(hit.id)
            // A second tap on text in a picked group edits just that text.
            hit.kind.hasText && hit.group.isNotEmpty() && pickedGroup == hit.group -> startEditing(hit.id)
            else -> pick(hit.id)
        }
    }

    fun longPress(sx: Float, sy: Float) {
        if (croppingId != null || drawing || panOnly) return
        if (editingId != null) finishEditing()
        val hit = itemAt(sx, sy, includeLocked = true)
        // With something picked, a long press on another item measures the distance to it.
        if (hit != null && selectedIds.isNotEmpty() && hit.id !in selectedIds && !addMode && placing == null) {
            val from = itemsBounds(picked)
            if (from != null) {
                measuring = true
                snapView = com.emilioeh.cudo.model.SnapView(gaps = com.emilioeh.cudo.model.Snap.measure(from, hit.bounds()), target = hit.bounds().toList())
                return
            }
        }
        if (hit == null) {
            // On empty board: the add ring opens under the finger, and what's added lands there.
            if (addMode || placing != null) return
            pick(null)
            addAt = worldX(sx) to worldY(sy)
            quickAdd = sx to sy
            return
        }
        placing = null
        if (addMode) togglePicked(hit.id) else pick(hit.id)
    }

    fun dragStart(sx: Float, sy: Float) {
        addAt = null
        lastEmptyTap = null
        if (editingId != null) finishEditing()
        val wx = worldX(sx)
        val wy = worldY(sy)
        drag = when {
            croppingId != null -> cropDragAt(sx, sy, wx, wy)
            panOnly -> Drag.Pan
            // Select: any drag draws a pick box, even one that starts on an item or a frame.
            mode == BoardMode.Select && placing == null -> Drag.SelectBox(wx, wy)
            placing == ItemKind.Box || placing == ItemKind.Frame -> {
                val kind = placing!!
                val box = newItem(kind, wx, wy).copy(w = 1f, h = 1f)
                // A new frame goes behind everything, so it sits under what it will hold.
                live { if (kind == ItemKind.Frame) listOf(box) + it else it + box }
                pick(box.id)
                Drag.DrawBox(box.id, wx, wy)
            }
            placing == ItemKind.Draw && erasing -> {
                val gone = strokesNear(listOf(wx to wy))
                if (gone.isNotEmpty()) live { list -> list.filterNot { it.id in gone } }
                Drag.Erase(wx, wy)
            }
            placing == ItemKind.Draw -> {
                val pts = mutableListOf(wx to wy)
                val stroke = strokeItem(newId(), pts, pen.strokeColor, pen.borderWidth)
                live { it + stroke }
                Drag.Ink(stroke.id, pts)
            }
            placing == ItemKind.Line -> {
                val from = attachTargetAt(wx, wy)
                val line = newItem(ItemKind.Line, wx, wy).withEnds(wx, wy, wx, wy).copy(fromId = from?.id ?: "")
                live { it + line }
                pick(line.id)
                Drag.DrawLine(line.id, wx, wy)
            }
            placing != null -> Drag.Pan
            else -> vertexAt(sx, sy)?.let { i ->
                val item = pointsItem!!
                vertexPick = i to item.id
                val (vx, vy) = item.vertexWorld(i)
                Drag.Vertex(item.id, i, offX = vx - wx, offY = vy - wy)
            } ?: connectAt(sx, sy)?.let { startConnect(it) } ?: handleAt(sx, sy) ?: tinyGrab(sx, sy)?.let { startMove(it.id, wx, wy) } ?: itemAt(sx, sy)?.let {
                if (it.id !in selectedIds) {
                    if (addMode) setPicked(selectedIds + it.id) else pick(it.id)
                }
                startMove(it.id, wx, wy)
            } ?: if (panMode) Drag.Pan else Drag.SelectBox(wx, wy)
        }
        loupe = if (wantsLoupe(drag)) sx to sy else null
        loupeTarget = if (loupe != null) dragPoint(sx, sy) else null
        readout = null
    }

    /** The exact point a drag moves, on screen: the finger, or the corner or end it holds a little off-center. */
    private fun dragPoint(sx: Float, sy: Float): Pair<Float, Float> = when (val d = drag) {
        is Drag.Resize -> screenX(worldX(sx) + d.offX) to screenY(worldY(sy) + d.offY)
        is Drag.LineEnd -> screenX(worldX(sx) + d.offX) to screenY(worldY(sy) + d.offY)
        is Drag.Vertex -> screenX(worldX(sx) + d.offX) to screenY(worldY(sy) + d.offY)
        else -> sx to sy
    }

    private fun sizeLabel(item: Item): String {
        val size = "${item.w.roundToInt()} × ${item.h.roundToInt()}"
        return if (item.isSquare && (item.snapsSquare || item.keepShape)) "$size · square" else size
    }

    /** Drags that put something exact under the finger get the magnifier; big moves and panning don't. */
    private fun wantsLoupe(d: Drag?): Boolean = when (d) {
        is Drag.Resize, is Drag.GroupResize, is Drag.DrawBox, is Drag.DrawLine, is Drag.LineEnd, is Drag.CropSide, is Drag.Vertex -> true
        is Drag.Move -> {
            // Only small things: a big item is easy to see around the finger.
            val moving = items.filter { it.id == d.id || it.id in selectedIds || it.id in d.carry }
            val b = itemsBounds(moving)
            b != null && max(screenX(b[2]) - screenX(b[0]), screenY(b[3]) - screenY(b[1])) < LOUPE_SMALL_DP * density
        }
        else -> false
    }

    /**
     * Starts moving the picked items. Lines let go of items that stay behind, so a dragged
     * arrow goes where the finger takes it; frames bring what sits on them.
     */
    private fun startMove(id: String, wx: Float, wy: Float): Drag {
        val ids = selectedIds + id
        val carry = carriedBy(ids)
        val moving = ids + carry
        if (items.any { it.id in ids && it.isLine && !it.locked && ((it.fromId.isNotEmpty() && it.fromId !in moving) || (it.toId.isNotEmpty() && it.toId !in moving)) }) {
            live { list ->
                list.map {
                    if (it.id !in ids || !it.isLine || it.locked) {
                        it
                    } else {
                        it.copy(
                            fromId = if (it.fromId in moving) it.fromId else "",
                            toId = if (it.toId in moving) it.toId else "",
                        )
                    }
                }
            }
        }
        return Drag.Move(id, wx, wy, carry)
    }

    fun dragTo(sx: Float, sy: Float, dx: Float, dy: Float) {
        if (loupe != null) {
            loupe = sx to sy
            loupeTarget = dragPoint(sx, sy)
        }
        val wx = worldX(sx)
        val wy = worldY(sy)
        when (val d = drag) {
            is Drag.Move -> {
                val ids = selectedIds
                fun moves(it: Item) = (it.id == d.id || it.id in ids || it.id in d.carry) && !it.locked
                val moving = items.filter(::moves)
                val movingIds = moving.mapTo(HashSet()) { it.id }
                val now = itemsBounds(moving)
                var toX = wx - d.startX
                var toY = wy - d.startY
                var guides = emptyList<com.emilioeh.cudo.model.Guide>()
                val others = snapTargets(movingIds)
                if (now != null && snapping) {
                    // Where the items would be without snapping, then lined up from there.
                    val free = floatArrayOf(now[0] - d.movedX + toX, now[1] - d.movedY + toY, now[2] - d.movedX + toX, now[3] - d.movedY + toY)
                    val snap = com.emilioeh.cudo.model.Snap.move(free, others, gridStep, snapReach())
                    toX += snap.dx
                    toY += snap.dy
                    guides = snap.guides
                }
                val stepX = toX - d.movedX
                val stepY = toY - d.movedY
                if (stepX != 0f || stepY != 0f) live { list -> list.map { if (moves(it)) it.moveBy(stepX, stepY) else it } }
                drag = d.copy(lastX = wx, lastY = wy, movedX = toX, movedY = toY)
                if (now != null) showGaps(floatArrayOf(now[0] + stepX, now[1] + stepY, now[2] + stepX, now[3] + stepY), others, movingIds, guides)
            }
            is Drag.SelectBox -> selectBox = floatArrayOf(minOf(d.startX, wx), minOf(d.startY, wy), maxOf(d.startX, wx), maxOf(d.startY, wy))
            is Drag.Resize -> {
                val item = items.firstOrNull { it.id == d.id }
                var cx = wx + d.offX
                var cy = wy + d.offY
                val others = snapTargets(setOf(d.id))
                // The dragged edges snap to other items, then to the dots; a turned item doesn't snap.
                if (snapping && item != null && item.rotation == 0f) {
                    if (d.sx != 0) cx = com.emilioeh.cudo.model.Snap.edge(cx, others, gridStep, snapReach(), horizontal = true)
                    if (d.sy != 0) cy = com.emilioeh.cudo.model.Snap.edge(cy, others, gridStep, snapReach(), horizontal = false)
                }
                live { list ->
                    list.map { if (it.id == d.id) fitText(it.resizeCorner(d.sx, d.sy, cx, cy)) else it }
                }
                items.firstOrNull { it.id == d.id }?.let {
                    readout = Readout(sizeLabel(it), sx, sy)
                    val box = it.bounds()
                    showGaps(box, others, setOf(d.id), if (snapping) com.emilioeh.cudo.model.Snap.guides(box, others) else emptyList())
                }
            }
            is Drag.Vertex -> {
                val item = items.firstOrNull { it.id == d.id } ?: return
                val poly = item.polygon()
                val n = poly.size
                var (lx, ly) = item.toLocal(wx + d.offX, wy + d.offY)
                // The corner catches in line with the corners on either side, which makes right angles.
                val reach = VERTEX_CATCH_DP * density * unitsPerPx
                val near = listOf(poly[(d.index + n - 1) % n], poly[(d.index + 1) % n]).map { (u, v) -> u * item.w to v * item.h }
                near.map { it.first }.minByOrNull { abs(it - lx) }?.let { if (abs(it - lx) <= reach) lx = it }
                near.map { it.second }.minByOrNull { abs(it - ly) }?.let { if (abs(it - ly) <= reach) ly = it }
                val (px, py) = item.toWorld(lx, ly)
                live { list -> list.map { if (it.id == d.id) it.withVertexAt(d.index, px, py) else it } }
                // The angle at the moved corner, in whole degrees.
                val (ax, ay) = near[0]
                val (bx, by) = near[1]
                val a1 = atan2((ay - ly).toDouble(), (ax - lx).toDouble())
                val a2 = atan2((by - ly).toDouble(), (bx - lx).toDouble())
                var deg = Math.toDegrees(abs(a1 - a2)).roundToInt()
                if (deg > 180) deg = 360 - deg
                readout = Readout("$deg°", sx, sy)
            }
            is Drag.Rotate -> {
                live { list -> list.map { if (it.id == d.id) it.rotateToward(wx, wy) else it } }
                items.firstOrNull { it.id == d.id }?.let { readout = Readout(Angles.label(it.rotation), sx, sy) }
            }
            is Drag.GroupResize -> {
                val b = d.box
                // The opposite corner stays put; the group keeps its shape.
                val ax = if (d.sx > 0) b[0] else b[2]
                val ay = if (d.sy > 0) b[1] else b[3]
                val bw = (b[2] - b[0]).coerceAtLeast(1f)
                val bh = (b[3] - b[1]).coerceAtLeast(1f)
                val smallest = d.start.filterNot { it.isLine }.minOfOrNull { minOf(it.w, it.h) }?.coerceAtLeast(1f) ?: 1f
                val s = maxOf(d.sx * (wx - ax) / bw, d.sy * (wy - ay) / bh)
                    .coerceAtLeast(maxOf(GROUP_MIN_SCALE, Defaults.MIN_ITEM / smallest))
                val scaled = d.start.associate { it.id to it.scaledFrom(ax, ay, s) }
                live { list -> list.map { scaled[it.id] ?: it } }
            }
            is Drag.DrawBox -> {
                // Close to square pulls to a true square, keeping the corner where the finger started.
                val (bw, bh) = squareSnap(abs(wx - d.startX), abs(wy - d.startY))
                val ex = d.startX + if (wx >= d.startX) bw else -bw
                val ey = d.startY + if (wy >= d.startY) bh else -bh
                live { list ->
                    list.map {
                        if (it.id != d.id) it else it.copy(x = (d.startX + ex) / 2f, y = (d.startY + ey) / 2f, w = bw, h = bh)
                    }
                }
                items.firstOrNull { it.id == d.id }?.let { readout = Readout(sizeLabel(it), sx, sy) }
            }
            is Drag.DrawLine -> {
                val line = items.firstOrNull { it.id == d.id } ?: return
                attachHover = attachTargetAt(wx, wy, exclude = setOf(line.fromId))?.id
                // A free end pulls to standard angles; an end on an item goes where the item is.
                val (ex, ey) = if (attachHover == null) Angles.snapEnd(d.startX, d.startY, wx, wy) else wx to wy
                live { list -> list.map { if (it.id == d.id) it.withEnds(d.startX, d.startY, ex, ey).copy(toId = "") else it } }
                readout = Readout(Angles.lineLabel(Angles.of(d.startX, d.startY, ex, ey)), sx, sy)
            }
            is Drag.LineEnd -> {
                val line = items.firstOrNull { it.id == d.id } ?: return
                val other = if (d.start) line.toId else line.fromId
                val px = wx + d.offX
                val py = wy + d.offY
                attachHover = attachTargetAt(px, py, exclude = setOf(other))?.id
                val (fx, fy) = if (d.start) line.lineEnd() else line.lineStart()
                val (tx, ty) = if (attachHover == null) Angles.snapEnd(fx, fy, px, py) else px to py
                live { list ->
                    list.map {
                        if (it.id != d.id) {
                            it
                        } else if (d.start) {
                            val (bx, by) = it.lineEnd()
                            it.withEnds(tx, ty, bx, by).copy(fromId = "")
                        } else {
                            val (ax, ay) = it.lineStart()
                            it.withEnds(ax, ay, tx, ty).copy(toId = "")
                        }
                    }
                }
                readout = Readout(Angles.lineLabel(Angles.of(fx, fy, tx, ty)), sx, sy)
            }
            is Drag.CropSide -> {
                val (u, v) = cropPoint(wx, wy) ?: return
                val c = cropDraft
                val m = Crop.MIN
                cropDraft = Crop(
                    l = if (d.sx < 0) u.coerceIn(0f, c.r - m) else c.l,
                    t = if (d.sy < 0) v.coerceIn(0f, c.b - m) else c.t,
                    r = if (d.sx > 0) u.coerceIn(c.l + m, 1f) else c.r,
                    b = if (d.sy > 0) v.coerceIn(c.t + m, 1f) else c.b,
                )
            }
            is Drag.CropMove -> {
                val (u, v) = cropPoint(wx, wy) ?: return
                val c = cropDraft
                val du = (u - d.lastU).coerceIn(-c.l, 1f - c.r)
                val dv = (v - d.lastV).coerceIn(-c.t, 1f - c.b)
                cropDraft = Crop(c.l + du, c.t + dv, c.r + du, c.b + dv)
                drag = d.copy(lastU = d.lastU + du, lastV = d.lastV + dv)
            }
            Drag.Pan -> camera.value = cam.panBy(dx, dy, density)
            is Drag.Ink -> {
                val (lx, ly) = d.pts.last()
                // Points closer than a pixel or so add nothing the eye can see.
                if (hypot(wx - lx, wy - ly) < INK_STEP_PX * unitsPerPx) return
                d.pts += wx to wy
                val stroke = strokeItem(d.id, d.pts, pen.strokeColor, pen.borderWidth)
                live { list -> list.map { if (it.id == d.id) stroke else it } }
            }
            is Drag.Erase -> {
                // Rub along the whole way the finger went, so a quick swipe misses nothing.
                val len = hypot(wx - d.lastX, wy - d.lastY)
                val step = ERASE_STEP_DP * density * unitsPerPx
                val n = max(1, (len / step).toInt())
                val along = (1..n).map { i -> (d.lastX + (wx - d.lastX) * i / n) to (d.lastY + (wy - d.lastY) * i / n) }
                val gone = strokesNear(along)
                if (gone.isNotEmpty()) live { list -> list.filterNot { it.id in gone } }
                drag = Drag.Erase(wx, wy)
            }
            null -> Unit
        }
    }

    /** The unlocked pencil strokes under any of the board points, within a fingertip. */
    private fun strokesNear(pts: List<Pair<Float, Float>>): Set<String> {
        val slop = ERASE_SLOP_DP * density * unitsPerPx
        return items.filter { it.isDraw && !it.locked && pts.any { (px, py) -> it.contains(px, py, slop) } }.mapTo(HashSet()) { it.id }
    }

    fun dragEnd() {
        val d = drag
        drag = null
        snapView = null
        loupe = null
        loupeTarget = null
        readout = null
        if (d is Drag.SelectBox) {
            val box = selectBox
            selectBox = null
            if (box != null) {
                val inside = items.filter { !it.locked && it.insideOf(box) }.mapTo(LinkedHashSet()) { it.id }
                setPicked(if (addMode) selectedIds + inside else inside)
            }
            // Back to Cudo, so what was boxed can be dragged straight away.
            if (mode == BoardMode.Select) mode = BoardMode.Cudo
            return
        }
        if (d is Drag.DrawBox) {
            // A box too small to see on screen was a tap, so it becomes a standard one where the
            // finger started. Anything bigger stays as drawn, however small on the board.
            val tiny = TAP_SIZE_DP * density * unitsPerPx
            live { list ->
                list.map {
                    if (it.id == d.id && it.w < tiny && it.h < tiny) {
                        val std = newItem(it.kind, d.startX, d.startY)
                        it.copy(x = std.x, y = std.y, w = std.w, h = std.h)
                    } else if (it.id == d.id && (it.w < Defaults.MIN_ITEM || it.h < Defaults.MIN_ITEM)) {
                        it.copy(w = max(it.w, Defaults.MIN_ITEM), h = max(it.h, Defaults.MIN_ITEM))
                        val std = newItem(it.kind, d.startX, d.startY)
                        it.copy(x = std.x, y = std.y, w = std.w, h = std.h)
                    } else {
                        it
                    }
                }
            }
            placing = null
        }
        if (d is Drag.DrawLine || d is Drag.LineEnd) {
            val id = if (d is Drag.DrawLine) d.id else (d as Drag.LineEnd).id
            val hover = attachHover
            attachHover = null
            live { list ->
                list.map {
                    if (it.id != id) return@map it
                    when {
                        d is Drag.LineEnd && d.start -> it.copy(fromId = hover ?: "")
                        hover != null -> it.copy(toId = hover)
                        // A line too short to see, ending on nothing, becomes a standard one.
                        d is Drag.DrawLine && it.w < TAP_SIZE_DP * density * unitsPerPx -> {
                            val (ax, ay) = it.lineStart()
                            it.withEnds(ax, ay, ax + Defaults.LINE_LENGTH, ay)
                        }
                        else -> it
                    }
                }
            }
            if (d is Drag.DrawLine) placing = null
        }
        endLive()
    }

    /**
     * A second finger came down during a drag. A selection box is dropped, since the fingers
     * meant to move the board; anything else ends where it is.
     */
    fun dragCancel() {
        snapView = null
        loupe = null
        loupeTarget = null
        readout = null
        val d = drag
        if (d is Drag.SelectBox) {
            drag = null
            selectBox = null
        } else if (d is Drag.Ink && strokeLooksLikePinch(d)) {
            // The finger was the start of a pinch, not a stroke: take the bit of ink away again.
            drag = null
            liveBefore?.let { items = it }
            liveBefore = null
        } else if (d != null) {
            dragEnd()
        }
    }

    /** A stroke still short enough on screen that it was the first finger of a pinch. */
    private fun strokeLooksLikePinch(d: Drag.Ink): Boolean {
        val xs = d.pts.map { it.first }
        val ys = d.pts.map { it.second }
        val span = max(xs.max() - xs.min(), ys.max() - ys.min()) / unitsPerPx
        return span < PINCH_INK_DP * density
    }

    /** Whether the drag in hand moves something that should take the board along at the view's edge. */
    val dragScrolls: Boolean
        get() = when (drag) {
            is Drag.Move, is Drag.Resize, is Drag.GroupResize, is Drag.DrawBox, is Drag.DrawLine, is Drag.LineEnd, is Drag.Vertex -> true
            else -> false
        }

    /** Moves the board under the finger by screen pixels, as when a dragged item reaches the edge. */
    fun scrollBy(dx: Float, dy: Float) {
        camera.value = cam.panBy(dx, dy, density)
    }

    /** Two fingers: move and zoom the board. Ends any one-finger drag first. */
    fun transform(cx: Float, cy: Float, panX: Float, panY: Float, zoom: Float) {
        if (drag != null) dragCancel()
        // While pinching, the zoom catches at 100% for a moment, with a small buzz as it does.
        if (!pinching) {
            pinching = true
            pinchRaw = cam.zoom
        }
        pinchRaw *= zoom
        val caught = kotlin.math.abs(pinchRaw - 1f) < ZOOM_CATCH
        val target = if (caught) 1f else pinchRaw
        if (caught && !pinchCaught) zoomCatches++
        pinchCaught = caught
        val factor = if (cam.zoom > 0f) target / cam.zoom else zoom
        camera.value = cam.panBy(panX, panY, density).zoomAround(factor, cx, cy, width, height, density)
    }

    /** True while two fingers are zooming or moving the board; the zoom readout shows then. */
    var pinching by mutableStateOf(false)
        private set

    /** Counts each time a pinch catches at 100%, so the screen can buzz. */
    var zoomCatches by mutableStateOf(0)
        private set

    /** Counts finished pinches, so the zoom readout can wait a moment, then fade. */
    var pinchesEnded by mutableStateOf(0)
        private set
    private var pinchRaw = 1f
    private var pinchCaught = false

    /** The fingers lifted. */
    fun pinchEnded() {
        if (!pinching) return
        pinching = false
        pinchCaught = false
        pinchesEnded++
    }

    /** Zooms to 100% around the middle of the screen. */
    fun zoomToActual() {
        camera.value = cam.withZoom(1f)
    }

    // ---- items

    private fun newItem(kind: ItemKind, wx: Float, wy: Float): Item {
        val base = Item(id = newId(), kind = kind, x = wx, y = wy, w = 0f, h = 0f, color = Palette.defaultFor(kind))
        return when (kind) {
            ItemKind.Sticky -> (
                if (stickyWide) {
                    base.copy(w = Defaults.STICKY_SIZE * 1.6f, h = Defaults.STICKY_SIZE * 0.8f, color = stickyColor)
                } else {
                    base.copy(w = Defaults.STICKY_SIZE, h = Defaults.STICKY_SIZE, color = stickyColor)
                }
            ).let { note ->
                val fill = stickyFill ?: newColors.note.takeIf { it != note.fillColor }
                if (fill != null) note.copy(fillArgb = fill) else note
            }
            ItemKind.Box -> when (boxShape) {
                Shape.Circle, Shape.Diamond, Shape.Triangle -> base.copy(w = Defaults.BOX_H, h = Defaults.BOX_H, shape = boxShape)
                else -> base.copy(w = Defaults.BOX_W, h = Defaults.BOX_H, shape = boxShape)
            }.let { b -> if (newColors.shape != b.mainColor) b.withMainColor(newColors.shape) else b }
            ItemKind.Text -> fitText(base.copy(w = Defaults.TEXT_W, h = Defaults.TEXT_SIZE))
                .let { t -> if (newColors.text != t.inkColor) t.copy(textArgb = newColors.text) else t }
            ItemKind.Photo -> base.copy(w = Defaults.PHOTO_SIZE, h = Defaults.PHOTO_SIZE)
            ItemKind.Frame -> base.copy(
                w = frameDevice?.w ?: Defaults.FREE_FRAME_W,
                h = frameDevice?.h ?: Defaults.FREE_FRAME_H,
                title = "Frame ${items.count { it.kind == ItemKind.Frame } + 1}",
                // New frames start with no fill; the Fill swatch on the rail adds one.
                fillArgb = Look.NONE,
            )
            ItemKind.Line -> base.copy(startHead = false, endHead = lineHeads, route = lineRoute)
                .withEnds(wx - Defaults.LINE_LENGTH / 2, wy, wx + Defaults.LINE_LENGTH / 2, wy)
                .let { l -> if (newColors.line != l.strokeColor) l.copy(strokeArgb = newColors.line) else l }
            ItemKind.Icon -> base.copy(w = Defaults.ICON_SIZE, h = Defaults.ICON_SIZE)
            ItemKind.Draw -> strokeItem(base.id, listOf(wx to wy), pen.strokeColor, pen.borderWidth)
        }
    }

    /**
     * Puts new photos in the middle of what's on screen, side by side in rows, and selects the
     * last one. Adding them is one undo step.
     */
    fun addPhotos(photos: List<NewPhoto>, spot: Pair<Float, Float>? = null): List<Item> {
        if (photos.isEmpty()) return emptyList()
        val at = spot ?: addAt
        addAt = null
        mode = BoardMode.Cudo
        if (editingId != null) finishEditing()
        if (croppingId != null) cancelCrop()
        placing = null
        val sizes = photos.map { p ->
            val scale = Defaults.PHOTO_SIZE / max(1, max(p.width, p.height)).toFloat()
            max(Defaults.MIN_SIZE, p.width * scale) to max(Defaults.MIN_SIZE, p.height * scale)
        }
        val n = photos.size
        val cols = if (n <= 4) n else ceil(sqrt(n.toDouble())).toInt()
        val rows = sizes.chunked(cols)
        val gap = Defaults.PHOTO_GAP
        val rowWidths = rows.map { r -> r.sumOf { it.first.toDouble() }.toFloat() + gap * (r.size - 1) }
        val rowHeights = rows.map { r -> r.maxOf { it.second } }
        val totalH = rowHeights.sum() + gap * (rows.size - 1)
        val added = ArrayList<Item>(n)
        var top = (at?.second ?: cam.centerY) - totalH / 2
        var i = 0
        rows.forEachIndexed { ri, row ->
            var left = (at?.first ?: cam.centerX) - rowWidths[ri] / 2
            for ((w, h) in row) {
                val p = photos[i++]
                added += Item(
                    id = newId(),
                    kind = ItemKind.Photo,
                    x = left + w / 2,
                    y = top + rowHeights[ri] / 2,
                    w = w,
                    h = h,
                    color = Palette.defaultFor(ItemKind.Photo),
                    src = p.src,
                )
                left += w + gap
            }
            top += rowHeights[ri] + gap
        }
        change { it + added }
        pick(added.last().id)
        return added
    }

    /**
     * Puts an icon in the middle of what's on screen and picks it. [char] is its letter in the
     * icon font and [name] its name, like "home".
     */
    fun addIcon(char: String, name: String): Item {
        mode = BoardMode.Cudo
        if (editingId != null) finishEditing()
        if (croppingId != null) cancelCrop()
        placing = null
        val (ix, iy) = addAt ?: (cam.centerX to cam.centerY)
        addAt = null
        val item = newItem(ItemKind.Icon, ix, iy).copy(text = char, glyph = name)
        change { it + item }
        pick(item.id)
        return item
    }

    /** Draws the picked icons outlined or filled in. */
    fun setIconFilled(filled: Boolean) = restyle { if (it.kind == ItemKind.Icon) it.copy(filled = filled) else it }

    /** Puts a new item with its middle at the board point, selects it, and opens typing for text. */
    fun place(kind: ItemKind, wx: Float, wy: Float): Item {
        val item = newItem(kind, wx, wy)
        placing = null
        mode = BoardMode.Cudo
        if (kind == ItemKind.Frame) {
            change { listOf(item) + it }
            pick(item.id)
        } else if (!kind.hasText) {
            change { it + item }
            pick(item.id)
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
        addAt?.let { (x, y) ->
            addAt = null
            return place(kind, x, y)
        }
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
        pick(id)
    }

    /** Picks these items together. */
    fun pickAll(ids: Collection<String>) {
        if (editingId != null) finishEditing()
        val present = items.mapTo(HashSet()) { it.id }
        setPicked(ids.filterTo(LinkedHashSet()) { it in present })
    }

    fun startEditing(id: String) {
        val item = items.firstOrNull { it.id == id } ?: return
        if (!item.kind.hasText || item.locked) return
        if (croppingId != null) cancelCrop()
        if (editingId == id) return
        if (editingId != null) finishEditing()
        editBefore = items
        setPicked(setOf(id), whole = false)
        editingId = id
        placing = null
        viewBeforeTyping = cam
        viewFromTyping = null
        keepTypingInView()
    }

    fun setText(text: String) {
        val id = editingId ?: return
        items = routeLines(items.map { if (it.id == id) fitText(it.copy(text = text)) else it })
        keepTypingInView()
    }

    fun finishEditing() {
        val id = editingId ?: return
        editingId = null
        val before = editBefore ?: items
        editBefore = null
        restoreViewAfterTyping()
        // Empty text goes away. An empty sticky stays: it's still a note to fill in later.
        val after = items.filterNot { it.id == id && it.kind == ItemKind.Text && it.text.isBlank() }
        commit(before, after)
    }

    // ---- stitching

    /** Asks the screen to pick screenshots from the phone to stitch. */
    fun stitchFromPhone() {
        if (editingId != null) finishEditing()
        if (croppingId != null) cancelCrop()
        placing = null
        stitchAsk = StitchAsk(emptyList(), fromPhone = true)
    }

    /** Whether the picked items can be stitched: two or more photos, none of them locked. */
    val canStitchPicked: Boolean
        get() = picked.let { p -> p.size >= 2 && p.all { it.kind == ItemKind.Photo && !it.locked } }

    /**
     * Opens the stitch screen with the picked photos, in the order they sit on the board. Photos
     * side by side stitch across; otherwise down.
     */
    fun stitchPicked() {
        if (!canStitchPicked) return
        // Starts stacked, like a scrolling screen; the stitch screen can switch it to side by side.
        val across = false
        val ordered = StitchMath.order(picked, across)
        // A photo that's already a stitch the same way brings its own screenshots and trims.
        val parts = ordered.flatMap { item ->
            val turns = quarterTurns(item.rotation)
            if (item.isStitch && item.stitchAcross == across && turns == 0) {
                item.stitch
            } else if (turns != 0) {
                // A photo turned on the board keeps facing the way it shows there.
                listOf(StitchPart(item.src, turns = turns))
            } else {
                listOf(StitchPart(item.src, item.crop.t, item.crop.b, crossStart = item.crop.l, crossEnd = item.crop.r))
            }
        }
        stitchAsk = StitchAsk(parts, replacing = ordered.map { it.id }, across = across)
    }

    /** How many quarter turns clockwise a photo turned [degrees] on the board is closest to. */
    private fun quarterTurns(degrees: Float): Int = Math.floorMod(Math.round(degrees / 90f), 4)

    /** Opens the stitch screen to change the selected stitched photo. */
    fun editStitch() {
        val item = selected ?: return
        if (!item.isStitch || item.locked) return
        stitchAsk = StitchAsk(item.stitch, editing = item.id, across = item.stitchAcross)
    }

    /**
     * Puts a finished stitch on the board, as one undo step. Changing a stitch keeps the photo's
     * place and its starting edge, and its width down or its height across. Stitching photos from
     * the board puts it where the first one was and takes them off. A new one goes in the middle
     * of the screen, about the size of a phone screen.
     */
    fun finishStitch(photo: NewPhoto, ask: StitchAsk, parts: List<StitchPart>, across: Boolean = ask.across): Item? {
        if (photo.width <= 0 || photo.height <= 0) return null
        val aspect = photo.height.toFloat() / photo.width
        val editing = ask.editing?.let { id -> items.firstOrNull { it.id == id } }
        if (editing != null) {
            val changed = if (across) {
                val left = editing.x - editing.w / 2
                val w = editing.h / aspect
                editing.copy(src = photo.src, stitch = parts, stitchAcross = true, crop = Crop.FULL, w = w, x = left + w / 2)
            } else {
                val top = editing.y - editing.h / 2
                val h = editing.w * aspect
                editing.copy(src = photo.src, stitch = parts, stitchAcross = false, crop = Crop.FULL, h = h, y = top + h / 2)
            }
            updateItem(editing.id) { changed }
            pick(editing.id)
            return changed
        }
        val replaced = items.filter { it.id in ask.replacing }
        val first = StitchMath.order(replaced, across).firstOrNull()
        val viewW = width / (cam.zoom * density)
        val viewH = height / (cam.zoom * density)
        val w: Float
        val h: Float
        val x: Float
        val y: Float
        if (across) {
            h = first?.h ?: Defaults.STITCH_HEIGHT
            w = h / aspect
            x = if (first != null) first.x - first.w / 2 + w / 2 else cam.centerX - min(w, viewW * 0.4f) / 2 + w / 2
            y = first?.y ?: cam.centerY
        } else {
            w = first?.w ?: Defaults.STITCH_WIDTH
            h = w * aspect
            x = first?.x ?: cam.centerX
            y = if (first != null) first.y - first.h / 2 + h / 2 else cam.centerY - min(h, viewH * 0.4f) / 2 + h / 2
        }
        val made = Item(
            id = newId(),
            kind = ItemKind.Photo,
            x = x,
            y = y,
            w = w,
            h = h,
            color = Palette.defaultFor(ItemKind.Photo),
            src = photo.src,
            stitch = parts,
            stitchAcross = across,
        )
        val gone = replaced.map { it.id }.toSet()
        change { list ->
            val at = list.indexOfFirst { it.id in gone }
            val kept = list.filterNot { it.id in gone }
            if (at < 0) kept + made else kept.toMutableList().apply { add(at.coerceAtMost(size), made) }
        }
        pick(made.id)
        return made
    }

    // ---- cutouts

    /**
     * Puts a photo with its background taken away beside the photo it came from, at the same
     * scale and angle, and picks it; the original stays as it was. [trim] is where the cutout
     * sat in the photo's shown part: left, top, right and bottom as shares. With no [from], the
     * cutout goes in the middle of the view like any new photo.
     */
    fun addCutOut(from: Item?, photo: NewPhoto, trim: FloatArray): Item? {
        if (photo.width <= 0 || photo.height <= 0) return null
        if (from == null) return addPhotos(listOf(photo)).lastOrNull()
        if (editingId != null) finishEditing()
        val w = max(Defaults.MIN_ITEM, from.w * (trim[2] - trim[0]))
        val h = max(Defaults.MIN_ITEM, from.h * (trim[3] - trim[1]))
        val b = from.bounds()
        val made = Item(
            id = newId(),
            kind = ItemKind.Photo,
            x = b[2] + Defaults.PHOTO_GAP + w / 2,
            y = from.y,
            w = w,
            h = h,
            rotation = from.rotation,
            color = Palette.defaultFor(ItemKind.Photo),
            src = photo.src,
            group = "",
        )
        change { list ->
            val at = list.indexOfFirst { it.id == from.id }
            if (at < 0) list + made else list.toMutableList().apply { add(at + 1, made) }
        }
        pick(made.id)
        return made
    }

    // ---- collages

    /** Asks the screen to pick photos from the phone for a collage. */
    fun collageFromPhone() {
        if (editingId != null) finishEditing()
        if (croppingId != null) cancelCrop()
        placing = null
        collageAsk = CollageAsk(Collage(), fromPhone = true)
    }

    /** Whether the picked items can make a collage: two or more photos, none of them locked. */
    val canCollagePicked: Boolean get() = canStitchPicked

    /** Opens the collage screen with the picked photos, in reading order on the board. */
    fun collagePicked() {
        if (!canCollagePicked) return
        // Rows first, then left to right; photos whose tops are within half the shortest photo share a row.
        val row = max(1f, picked.minOf { it.h } / 2)
        val ordered = picked.sortedWith(compareBy<Item>({ Math.round((it.y - it.h / 2) / row) }, { it.x - it.w / 2 }))
        collageAsk = CollageAsk(Collage.of(ordered.map { it.src }), replacing = ordered.map { it.id })
    }

    /** Opens the collage screen to change the selected collage. */
    fun editCollage() {
        val item = selected ?: return
        val collage = item.collage ?: return
        if (item.locked) return
        collageAsk = CollageAsk(collage, editing = item.id)
    }

    /**
     * Puts a finished collage on the board, as one undo step. Changing a collage keeps the photo's
     * place and width. Making one from photos on the board puts it where the first one was and
     * takes them off. A new one goes in the middle of the screen.
     */
    fun finishCollage(photo: NewPhoto, ask: CollageAsk, collage: Collage): Item? {
        if (photo.width <= 0 || photo.height <= 0) return null
        val aspect = photo.height.toFloat() / photo.width
        val editing = ask.editing?.let { id -> items.firstOrNull { it.id == id } }
        if (editing != null) {
            val top = editing.y - editing.h / 2
            val h = editing.w * aspect
            val changed = editing.copy(src = photo.src, collage = collage, crop = Crop.FULL, h = h, y = top + h / 2)
            updateItem(editing.id) { changed }
            pick(editing.id)
            return changed
        }
        val replaced = items.filter { it.id in ask.replacing }
        // The first photo in reading order, which the collage takes the place of.
        val first = ask.replacing.firstNotNullOfOrNull { id -> replaced.firstOrNull { it.id == id } }
        val w = Defaults.COLLAGE_WIDTH
        val h = w * aspect
        val x = first?.let { it.x - it.w / 2 + w / 2 } ?: cam.centerX
        val y = first?.let { it.y - it.h / 2 + h / 2 } ?: cam.centerY
        val made = Item(
            id = newId(),
            kind = ItemKind.Photo,
            x = x,
            y = y,
            w = w,
            h = h,
            color = Palette.defaultFor(ItemKind.Photo),
            src = photo.src,
            collage = collage,
        )
        val gone = replaced.map { it.id }.toSet()
        change { list ->
            val at = list.indexOfFirst { it.id in gone }
            val kept = list.filterNot { it.id in gone }
            if (at < 0) kept + made else kept.toMutableList().apply { add(at.coerceAtMost(size), made) }
        }
        pick(made.id)
        return made
    }

    // ---- cropping

    /** Starts cropping the selected photo. */
    fun startCrop() {
        val item = selected ?: return
        if (item.kind != ItemKind.Photo || item.locked) return
        if (editingId != null) finishEditing()
        placing = null
        cropBase = item
        cropDraft = item.crop
        croppingId = item.id
        showWhilePicture(item.withCrop(Crop.FULL))
    }

    /** Moves the view so the whole picture sits clear of the bars at the top and bottom. */
    private fun showWhilePicture(full: Item) {
        val b = full.bounds()
        val inView = screenX(b[0]) >= width * 0.04f && screenX(b[2]) <= width * 0.96f &&
            screenY(b[1]) >= height * 0.16f && screenY(b[3]) <= height * 0.80f
        if (inView) return
        val fit = cam.fitting(b, width * 0.92f, height * 0.62f, density, margin = 0f)
        camera.value = fit.copy(zoom = minOf(fit.zoom, cam.zoom), centerY = fit.centerY + height * 0.02f / (minOf(fit.zoom, cam.zoom) * density))
    }

    /** Keeps the crop as one undo step. */
    fun finishCrop() {
        val id = croppingId ?: return
        val draft = cropDraft
        croppingId = null
        cropBase = null
        updateItem(id) { it.withCrop(draft) }
    }

    fun cancelCrop() {
        croppingId = null
        cropBase = null
        if (drag is Drag.CropSide || drag is Drag.CropMove) drag = null
    }

    /** Shows the whole picture again. Done keeps it. */
    fun resetCrop() {
        if (croppingId != null) cropDraft = Crop.FULL
    }

    /** While cropping: the whole picture, and the part that will show. */
    fun cropView(): Pair<Item, Item>? {
        val base = cropBase ?: return null
        return base.withCrop(Crop.FULL) to base.withCrop(cropDraft)
    }

    /** While cropping: screen positions of the corner and edge handles, with the sides each one moves. */
    fun cropHandles(): List<Pair<Pair<Float, Float>, Pair<Int, Int>>> {
        val (_, part) = cropView() ?: return emptyList()
        val out = ArrayList<Pair<Pair<Float, Float>, Pair<Int, Int>>>(8)
        for (sy in -1..1) for (sx in -1..1) {
            if (sx == 0 && sy == 0) continue
            val (x, y) = part.toWorld(sx * part.w / 2, sy * part.h / 2)
            out += (screenX(x) to screenY(y)) to (sx to sy)
        }
        return out
    }

    /** The board point as a spot on the whole picture being cropped (0 to 1 each way). */
    private fun cropPoint(wx: Float, wy: Float): Pair<Float, Float>? {
        val base = cropBase ?: return null
        val full = base.withCrop(Crop.FULL)
        val (lx, ly) = full.toLocal(wx, wy)
        return ((lx + full.w / 2) / full.w).coerceIn(0f, 1f) to ((ly + full.h / 2) / full.h).coerceIn(0f, 1f)
    }

    private fun cropDragAt(sx: Float, sy: Float, wx: Float, wy: Float): Drag {
        val touch = HANDLE_TOUCH_DP * density
        val near = cropHandles()
            .map { it to hypot(it.first.first - sx, it.first.second - sy) }
            .filter { it.second <= touch }
            .minByOrNull { it.second }
        if (near != null) return Drag.CropSide(near.first.second.first, near.first.second.second)
        val (_, part) = cropView() ?: return Drag.Pan
        if (part.contains(wx, wy)) {
            val (u, v) = cropPoint(wx, wy) ?: return Drag.Pan
            return Drag.CropMove(u, v)
        }
        return Drag.Pan
    }

    /** Sets the color the one-tap colors change (see [Item.mainColor]). */
    fun setMainColor(argb: Long) = restyle { it.withMainColor(argb) }

    fun setFilled(filled: Boolean) = restyle { if (filled) it.asFilled() else it.asOutline() }

    /** Sets which ends of the selected line have arrowheads. */
    fun setHeads(start: Boolean, end: Boolean) = restyle { if (it.isLine) it.copy(startHead = start, endHead = end) else it }

    /** Makes the selected line straight, curved or angled. New lines follow the same choice. */
    fun setRoute(route: Route) {
        lineRoute = route
        restyle { if (it.isLine) it.copy(route = route) else it }
    }

    /** Makes the selected box a box, rounded box, circle or diamond. New boxes follow the same choice. */
    fun setShape(shape: Shape) {
        boxShape = shape
        restyle { if (it.kind == ItemKind.Box) it.copy(shape = shape, vertices = emptyList(), vertexRound = emptyList()) else it }
    }

    /** How round the selected items' corners are. Call [restyleDone] when the slider lets go. */
    fun setCornerLive(radius: Float) = restyleLive { if (it.hasCorners) it.copy(corner = radius) else it }

    /** Solid, dashed or dotted, for the selected line or border. */
    fun setDash(dash: Dash) = restyle { it.copy(dash = dash) }

    /** Resizing keeps the selected item's proportions, or stops keeping them. */
    fun setKeepShape(on: Boolean) = restyle { if (it.isLine || it.kind == ItemKind.Text || it.kind == ItemKind.Photo) it else it.copy(keepShape = on) }

    /** Makes the selected shape a true square (or a true circle), using its longer side. */
    fun makeSquare() = restyle { it.squared() }

    /** Turns the selected item [deg] more. */
    fun turnBy(deg: Float) = restyle { it.turnedBy(deg) }

    /** Sets the selected item upright again. */
    fun straighten() = restyle { if (it.kind.turns) it.copy(rotation = 0f) else it }

    /** Turns the selected item to exactly [deg] degrees. */
    fun setAngle(deg: Float) = restyle { if (it.kind.turns) it.copy(rotation = deg) else it }

    /** How round the selected item's corners are, as one undo step. */
    fun setCorner(radius: Float) = restyle { if (it.hasCorners) it.copy(corner = radius) else it }

    /** Gives the picked frame a screen's size, keeping its top-left corner where it is. */
    fun setFrameSize(device: Device) = restyle {
        if (it.kind != ItemKind.Frame) {
            it
        } else {
            val l = it.x - it.w / 2
            val t = it.y - it.h / 2
            it.copy(w = device.w, h = device.h, x = l + device.w / 2, y = t + device.h / 2, clip = true)
        }
    }

    /** Names the selected frame. */
    fun setTitle(title: String) {
        val name = title.trim()
        restyle { if (it.kind == ItemKind.Frame) it.copy(title = name, nameBy = if (name.isEmpty()) NameBy.STOCK else NameBy.YOU) else it }
        if (name.isEmpty()) selected?.takeIf { it.kind == ItemKind.Frame }?.let { cleared += it.id }
    }

    /** Frames and photos whose name was cleared since the helper last looked, so it may name them again. */
    val cleared: MutableSet<String> = HashSet()

    /** Changes the selected item's look as one undo step. Text is measured again. */
    fun restyle(block: (Item) -> Item) {
        val ids = restyleIds()
        if (ids.isEmpty()) {
            restylePen(block)
            return
        }
        change { list -> list.map { if (it.id in ids) fitText(block(it)) else it } }
        noteStickyFill(ids)
    }

    /** Changes the picked items' look while a value moves; [restyleDone] makes it one undo step. */
    fun restyleLive(block: (Item) -> Item) {
        val ids = restyleIds()
        if (ids.isEmpty()) {
            restylePen(block)
            return
        }
        live { list -> list.map { if (it.id in ids) fitText(block(it)) else it } }
        noteStickyFill(ids)
    }

    /** With the pencil out and nothing picked, a style change sets the pencil's color or thickness. */
    private fun restylePen(block: (Item) -> Item) {
        if (!drawing) return
        val next = block(pen)
        if (next.strokeColor != pen.strokeColor) penChanged = true
        pen = pen.copy(strokeArgb = next.strokeColor, strokeWidth = next.borderWidth.coerceAtLeast(1f))
    }

    /** A note given a new color makes that the color for the next new note. */
    private fun noteStickyFill(ids: Set<String>) {
        items.lastOrNull { it.id in ids && it.kind == ItemKind.Sticky }?.let { stickyFill = it.fillColor }
    }

    /** Makes the picked notes square or wide, keeping about the same size. */
    fun makeNotesWide(wide: Boolean) {
        stickyWide = wide
        restyle {
            if (it.kind != ItemKind.Sticky || it.isWideNote == wide) {
                it
            } else {
                val u = sqrt(it.w * it.h)
                if (wide) it.copy(w = u * WIDE_NOTE, h = u / WIDE_NOTE) else it.copy(w = u, h = u)
            }
        }
    }

    /** What a style change acts on: the picked items that aren't locked. */
    private fun restyleIds(): Set<String> {
        val ids = selectedIds
        if (ids.isEmpty()) return emptySet()
        return items.filter { it.id in ids && !it.locked }.mapTo(HashSet()) { it.id }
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

    /** Locks every picked item, or unlocks them all when they're all locked already. */
    fun toggleLock() {
        val ids = selectedIds
        if (ids.isEmpty()) return
        if (editingId in ids) finishEditing()
        val lock = picked.any { !it.locked }
        change { list -> list.map { if (it.id in ids) it.copy(locked = lock) else it } }
    }

    /** Locks or unlocks one item, from the layers list. */
    fun setLocked(id: String, lock: Boolean) {
        if (editingId == id) finishEditing()
        change { list -> list.map { if (it.id == id) it.copy(locked = lock) else it } }
    }

    /** Hides or shows one item, from the layers list. A hidden frame hides what's inside it too. */
    fun setHidden(id: String, hide: Boolean) {
        if (editingId == id) finishEditing()
        change { list -> list.map { if (it.id == id) it.copy(hidden = hide) else it } }
    }

    /** Names a frame by its id, from the layers list. */
    fun renameFrame(id: String, title: String) = rename(id, title)

    /** Names a frame or photo as you typed or picked it; the helper's sparkle goes and it never renames it. */
    fun rename(id: String, title: String) {
        val name = title.trim()
        // Leaving a name as it was keeps it as it was, helper's sparkle and all. A blank name
        // puts it back to unnamed, so the helper names it again.
        change { list -> list.map { if (it.id == id && (it.kind == ItemKind.Frame || it.kind == ItemKind.Photo) && (name != it.title || name.isEmpty())) it.copy(title = name, nameBy = if (name.isEmpty()) NameBy.STOCK else NameBy.YOU) else it } }
        if (name.isEmpty()) cleared += id
    }

    /**
     * The helper's name for a frame or photo that still has a stock name. It isn't an undo step,
     * and undo and redo keep it. False when the item is gone, renamed meanwhile, or being dragged.
     */
    fun autoName(id: String, title: String): Boolean {
        val name = title.trim()
        if (liveBefore != null || name.isEmpty()) return false
        val now = items.firstOrNull { it.id == id } ?: return false
        if (!now.hasStockName()) return false
        fun named(list: List<Item>) = list.map { if (it.id == id && it.hasStockName()) it.copy(title = name, nameBy = NameBy.HELPER) else it }
        items = named(items)
        history.patch(::named)
        return true
    }

    /** Turns clipping on or off for the picked frames. */
    fun setClip(on: Boolean) = restyle { if (it.kind == ItemKind.Frame) it.copy(clip = on) else it }

    /**
     * Moves [ids] (an item and whatever travels with it, in their order) in the drawing order:
     * just in front of [over]'s group when [front], else just behind [under]. Used by dragging
     * a row in the layers list.
     */
    fun moveLayers(ids: List<String>, targetIds: List<String>, front: Boolean) {
        if (ids.isEmpty() || targetIds.isEmpty()) return
        if (editingId != null) finishEditing()
        change { list ->
            val moving = list.filter { it.id in ids }
            val rest = list.filterNot { it.id in ids }
            val idx = if (front) rest.indexOfLast { it.id in targetIds } + 1 else rest.indexOfFirst { it.id in targetIds }
            if (idx < 0) list else rest.subList(0, idx) + moving + rest.subList(idx, rest.size)
        }
    }

    /** Changes the order of the picked items, keeping their order among themselves. */
    private fun reorder(block: (List<Item>, Set<String>) -> List<Item>) {
        val ids = selectedIds
        if (ids.isEmpty()) return
        if (editingId != null) finishEditing()
        change { block(it, ids) }
    }

    fun bringToFront() = reorder { list, ids -> list.filterNot { it.id in ids } + list.filter { it.id in ids } }

    fun sendToBack() = reorder { list, ids -> list.filter { it.id in ids } + list.filterNot { it.id in ids } }

    /** Moves the picked items one step toward the front. */
    fun bringForward() = reorder { list, ids ->
        val out = list.toMutableList()
        for (i in out.size - 2 downTo 0) {
            if (out[i].id in ids && out[i + 1].id !in ids) out[i] = out[i + 1].also { out[i + 1] = out[i] }
        }
        out
    }

    /** Moves the picked items one step toward the back. */
    fun sendBackward() = reorder { list, ids ->
        val out = list.toMutableList()
        for (i in 1 until out.size) {
            if (out[i].id in ids && out[i - 1].id !in ids) out[i] = out[i - 1].also { out[i - 1] = out[i] }
        }
        out
    }

    /** True when something not picked sits in front of a picked item, so it can come forward. */
    val canBringForward: Boolean get() {
        val ids = selectedIds
        if (ids.isEmpty()) return false
        val lastUnpicked = items.indexOfLast { it.id !in ids }
        return items.withIndex().any { (i, it) -> it.id in ids && i < lastUnpicked }
    }

    /** True when something not picked sits behind a picked item, so it can go back. */
    val canSendBackward: Boolean get() {
        val ids = selectedIds
        if (ids.isEmpty()) return false
        val firstUnpicked = items.indexOfFirst { it.id !in ids }
        return firstUnpicked >= 0 && items.withIndex().any { (i, it) -> it.id in ids && i > firstUnpicked }
    }

    /** Copies the picked items a step down and to the right, each just in front of its original, and picks the copies. */
    fun duplicate() {
        if (editingId != null) finishEditing()
        val ids = selectedIds
        if (ids.isEmpty()) return
        val step = 24f
        // Frames bring copies of what sits on them.
        val withFrames = ids + carriedBy(ids)
        // Attached lines between copied items come along too.
        val all = withFrames + items.filter {
            it.isLine && it.id !in withFrames && (it.fromId.isNotEmpty() || it.toId.isNotEmpty()) &&
                (it.fromId.isEmpty() || it.fromId in withFrames) && (it.toId.isEmpty() || it.toId in withFrames)
        }.map { it.id }
        val newIds = all.associateWith { newId() }
        // Copies of a group make a new group of their own.
        val newGroups = items.filter { it.id in all && it.group.isNotEmpty() }.map { it.group }.distinct().associateWith { newId() }
        val copies = LinkedHashSet<String>()
        change { list ->
            buildList {
                for (it in list) {
                    add(it)
                    if (it.id in all) {
                        // A copied line stays attached only to items copied with it.
                        val copy = it.copy(
                            id = newIds.getValue(it.id),
                            x = it.x + step,
                            y = it.y + step,
                            locked = false,
                            fromId = newIds[it.fromId] ?: "",
                            toId = newIds[it.toId] ?: "",
                            group = newGroups[it.group] ?: "",
                        )
                        if (it.id in ids) copies += copy.id
                        add(copy)
                    }
                }
            }
        }
        setPicked(copies)
    }

    /** Deletes the picked items. Locked ones stay. */
    fun delete() {
        val ids = selectedIds
        if (ids.isEmpty()) return
        if (editingId in ids) finishEditing()
        change { list -> list.filterNot { it.id in ids && !it.locked } }
        pick(null)
    }

    /** Lines up the picked items along an edge or middle of the space they cover together. Locked ones stay put. */
    /** The picked items as the units that align and space: each group is one unit, each loose item another. */
    private fun pickedUnits(): List<List<Item>> = picked.groupBy { it.group.ifEmpty { "\u0000" + it.id } }.values.toList()

    fun align(how: Align) {
        val units = pickedUnits()
        if (units.size < 2) return
        val all = com.emilioeh.cudo.model.itemsBounds(picked) ?: return
        val moves = HashMap<String, Pair<Float, Float>>()
        for (unit in units) {
            // A group moves as one piece, by its own outline.
            val b = com.emilioeh.cudo.model.itemsBounds(unit) ?: continue
            val m = when (how) {
                Align.Left -> (all[0] - b[0]) to 0f
                Align.Center -> ((all[0] + all[2]) / 2 - (b[0] + b[2]) / 2) to 0f
                Align.Right -> (all[2] - b[2]) to 0f
                Align.Top -> 0f to (all[1] - b[1])
                Align.Middle -> 0f to ((all[1] + all[3]) / 2 - (b[1] + b[3]) / 2)
                Align.Bottom -> 0f to (all[3] - b[3])
            }
            for (it in unit) if (!it.locked) moves[it.id] = m
        }
        moveAll(moves)
    }

    /** Moves items by their own amounts as one step. A moved frame brings what sits on it. */
    private fun moveAll(moves: Map<String, Pair<Float, Float>>) {
        val all = HashMap(moves)
        for (f in items) {
            val m = moves[f.id] ?: continue
            if (f.kind != ItemKind.Frame) continue
            for (c in frameContents(f)) if (c.id !in moves) all[c.id] = m
        }
        change { list ->
            list.map {
                val m = all[it.id]
                if (m == null || it.locked) it else it.moveBy(m.first, m.second)
            }
        }
    }

    /**
     * Spreads three or more picked items so the gaps between them are the same, across or down.
     * The first and last stay where they are. Locked ones stay put.
     */
    fun spaceEvenly(across: Boolean) {
        val units = pickedUnits().mapNotNull { u -> com.emilioeh.cudo.model.itemsBounds(u)?.let { u to it } }
        if (units.size < 3) return
        val lo = if (across) 0 else 1
        val hi = if (across) 2 else 3
        val sorted = units.sortedBy { (it.second[lo] + it.second[hi]) / 2 }
        val start = sorted.minOf { it.second[lo] }
        val end = sorted.maxOf { it.second[hi] }
        val sizes = sorted.map { it.second[hi] - it.second[lo] }
        val gap = (end - start - sizes.sum()) / (sorted.size - 1)
        val moves = HashMap<String, Pair<Float, Float>>()
        var at = start
        sorted.forEachIndexed { i, (unit, b) ->
            val m = at - b[lo]
            for (it in unit) if (!it.locked) moves[it.id] = if (across) m to 0f else 0f to m
            at += sizes[i] + gap
        }
        moveAll(moves)
    }

    // ---- arranging

    /** Items on their way to new places after an arrange, or back again. [leads] says which item each one moves with. */
    class Flight(val from: List<Item>, val leads: Map<String, String>)

    /** The newest move for the board to play out; the items themselves are already where they end up. */
    var flight by mutableStateOf<Flight?>(null)

    /** The board as it was before the arranging began, so another layout starts from there and not from the last one. */
    private var layFrom: List<Item> = emptyList()
    private var laid by mutableStateOf<List<Item>?>(null)
    private var laidHow by mutableStateOf<Tidy?>(null)
    private var laidPick: Set<String> = emptySet()
    private var laidLeads: Map<String, String> = emptyMap()
    private var laidStep = false
    private var askedAcross = 0
    private var ownGap by mutableStateOf<Float?>(null)

    /** The layout the picked items are in now, or null once the pick or the board has changed since. */
    val arranged: Tidy? get() = if (laid != null && items === laid && selectedIds == laidPick) laidHow else null

    /** How far apart arranging puts things: the dot spacing until it's changed. */
    val arrangeGap: Float get() = ownGap ?: gridStep

    /** How many go side by side in the grid that shows. */
    var arrangeAcross by mutableStateOf(0)
        private set

    private class Ways(val items: List<Item>, val picked: Set<String>, val pieces: Int, val ways: Set<Tidy>)

    private var ways: Ways? = null

    /** What arranging would work with. Worked out once for each pick, and not again while a finger drags. */
    private fun ways(): Ways {
        val list = items
        val ids = selectedIds
        ways?.let { if (it.picked == ids && (it.items === list || liveBefore != null)) return it }
        val n = if (ids.size < 2) 0 else Arrange.pieces(list, ids).size
        return Ways(list, ids, n, if (n < 2) emptySet() else Arrange.ways(list, ids)).also { ways = it }
    }

    /** How many things the picked items make to arrange: a group, a frame, or an item with what's on it each count once. */
    fun arrangePieces(): Int = ways().pieces

    /** The layouts that make sense for what's picked; empty when there aren't two things to arrange. */
    val arrangeWays: Set<Tidy> get() = ways().ways

    /**
     * Lays out the picked items [how]. Trying one layout after another always starts from where
     * things were, and stays one step for undo.
     */
    fun arrange(how: Tidy) {
        if (editingId != null) finishEditing()
        if (liveBefore != null) return
        val again = arranged != null
        askedAcross = 0
        lay(if (again) layFrom else items, how, again)
    }

    /** Changes the space between arranged things, and lays them out again when a layout is on. */
    fun arrangeSpace(gap: Float) {
        ownGap = gap.coerceIn(0f, MAX_ARRANGE_GAP)
        arranged?.let { lay(layFrom, it, again = true) }
    }

    /** Changes how many go side by side in the grid. */
    fun arrangeColumns(n: Int) {
        val how = arranged ?: return
        askedAcross = n.coerceIn(1, max(1, arrangePieces()))
        lay(layFrom, how, again = true)
    }

    private fun lay(from: List<Item>, how: Tidy, again: Boolean) {
        val r = Arrange.lay(from, selectedIds, how, arrangeGap, askedAcross, tall = height > width)
        if (r == null) {
            note = "These are each on a different frame, so there's nothing to arrange."
            return
        }
        val shown = items
        if (again && laidStep) history.forget()
        val next = routeLines(r.items)
        laidStep = next != from
        if (laidStep) history.record(from)
        items = next
        flags()
        layFrom = from
        laid = items
        laidHow = r.how
        laidPick = selectedIds
        laidLeads = r.leads
        arrangeAcross = r.across
        fly(shown)
    }

    /** Plays the move from [from] to where things are now, and brings them into the clear part of the screen. */
    private fun fly(from: List<Item>) {
        if (from === items) return
        flight = Flight(from, laidLeads)
        com.emilioeh.cudo.model.itemsBounds(items.filter { it.id in laidLeads })?.let(::glideClear)
    }

    /** The clear parts of the screen, in pixels: above the map, and between it and the menu, each with room for an outline. */
    private fun clearRooms(): List<FloatArray> {
        val d = density
        val left = max(insetLeft + CLEAR_PAD_DP * d, CLEAR_SIDE_DP * d)
        val right = width - max(insetRight + CLEAR_PAD_DP * d, CLEAR_SIDE_DP * d)
        val top = CLEAR_TOP_DP * d
        val map = if (height > width) CLEAR_MAP_DP else CLEAR_BIG_MAP_DP
        val above = floatArrayOf(left, top, right, height - map * d)
        val beside = floatArrayOf(max(left, CLEAR_CORNER_DP * d), top, min(right, width - CLEAR_CORNER_DP * d), height - CLEAR_BOTTOM_DP * d)
        return listOf(above, beside).filter { it[2] - it[0] > 80f * d && it[3] - it[1] > 80f * d }
    }

    /**
     * Glides the view so the board area [b] shows clear of the bars, the map, the menu and an open
     * panel: above the map, or beside it when that shows more. Stays put when it's clear already.
     */
    private fun glideClear(b: FloatArray) {
        val d = density
        val rooms = clearRooms()
        if (rooms.isEmpty()) return
        val l = screenX(b[0])
        val t = screenY(b[1])
        val r = screenX(b[2])
        val e = screenY(b[3])
        if (rooms.any { l >= it[0] && t >= it[1] && r <= it[2] && e <= it[3] }) return
        fun zoom(q: FloatArray) = min(cam.zoom, cam.fitting(b, q[2] - q[0], q[3] - q[1], d, margin = 0f).zoom)
        val q = rooms.maxBy(::zoom)
        val z = Camera.clampZoom(zoom(q))
        val dx = ((q[0] + q[2]) / 2f - width / 2f) / (z * d)
        val dy = ((q[1] + q[3]) / 2f - height / 2f) / (z * d)
        glide = Camera((b[0] + b[2]) / 2f - dx, (b[1] + b[3]) / 2f - dy, z)
    }

    // ---- picking by kind

    /** What was picked before the type bar narrowed it, and the pick the bar made from it. */
    private var kindPool by mutableStateOf<Set<String>>(emptySet())
    private var kindPick by mutableStateOf<Set<String>>(emptySet())

    /** One part of the type bar: a kind, how many of it there are, and whether they're picked now. */
    data class KindCount(val kind: PickKind, val count: Int, val on: Boolean)

    private fun pool(): Set<String> = if (kindPool.isNotEmpty() && selectedIds == kindPick) kindPool else selectedIds

    /** The kinds in the pick, or in what was picked before the type bar narrowed it. Empty unless there are two or more. */
    val pickKinds: List<KindCount>
        get() {
            if (selectedIds.isEmpty()) return emptyList()
            val pool = pool()
            if (pool.size < 2) return emptyList()
            val list = items.filter { it.id in pool }
            val counts = PickKind.count(list)
            if (counts.size < 2) return emptyList()
            val on = list.filter { it.id in selectedIds }.mapTo(HashSet()) { PickKind.of(it) }
            return counts.map { (k, n) -> KindCount(k, n, k in on) }
        }

    /**
     * A tap on a kind in the type bar. With everything picked it keeps only that kind; after that
     * it adds the kind or takes it away. With none left, everything is picked again.
     */
    fun tapKind(kind: PickKind) {
        val present = items.mapTo(HashSet()) { it.id }
        val pool = pool().filterTo(LinkedHashSet()) { it in present }
        val these = items.filter { it.id in pool && PickKind.of(it) == kind }.map { it.id }.toSet()
        if (these.isEmpty()) return
        if (editingId != null) finishEditing()
        val next = when {
            selectedIds.containsAll(pool) -> these
            selectedIds.any { it in these } -> selectedIds - these
            else -> selectedIds + these
        }.ifEmpty { pool }
        setPicked(next)
        kindPool = pool
        kindPick = selectedIds
        // What's left picked may be off screen or under the map: bring it out.
        val b = com.emilioeh.cudo.model.itemsBounds(picked) ?: return
        val x = screenX((b[0] + b[2]) / 2f)
        val y = screenY((b[1] + b[3]) / 2f)
        if (clearRooms().none { x >= it[0] && y >= it[1] && x <= it[2] && y <= it[3] }) glideClear(b)
    }

    fun undo() {
        if (editingId != null) finishEditing()
        if (croppingId != null) cancelCrop()
        if (liveBefore != null) return
        val was = items
        items = history.undo(items) ?: return
        flags()
        if (was === laid) fly(was)
    }

    fun redo() {
        if (editingId != null) finishEditing()
        if (croppingId != null) cancelCrop()
        if (liveBefore != null) return
        val was = items
        items = history.redo(items) ?: return
        flags()
        if (items === laid) fly(was)
    }

    /** Items that others line up with: everything but lines, pencil strokes and frames. */
    private fun snapTargets(except: Set<String>): List<FloatArray> =
        items.filter { it.id !in except && !it.isLine && !it.isDraw && it.kind != ItemKind.Frame }.map { it.bounds() }

    /** The frame that [box] sits on, if any. */
    private fun frameAround(box: FloatArray, except: Set<String>): FloatArray? =
        items.filter { it.kind == ItemKind.Frame && it.id !in except }.map { it.bounds() }
            .firstOrNull { f -> box[0] >= f[0] && box[1] >= f[1] && box[2] <= f[2] && box[3] <= f[3] }

    /** How near, in board units, an edge has to come to snap: a few millimetres on screen. */
    private fun snapReach(): Float = SNAP_REACH_DP / cam.zoom

    /** Counts each new line-up while dragging, so the screen can give a small vibration. */
    var snapTicks by mutableStateOf(0)
        private set

    /** The red gaps around [box] while it moves, and its guides; a new line-up ticks. */
    private fun showGaps(box: FloatArray, others: List<FloatArray>, moving: Set<String>, guides: List<com.emilioeh.cudo.model.Guide>) {
        val before = snapView?.guides.orEmpty()
        if (guides.isNotEmpty() && guides != before) snapTicks++
        snapView = com.emilioeh.cudo.model.SnapView(guides, com.emilioeh.cudo.model.Snap.gaps(box, others, frameAround(box, moving)))
    }

    /** True while a long press shows the distances to another item; lifting the finger ends it. */
    private var measuring = false

    /** The finger that long pressed has lifted: a measurement goes away. */
    fun longPressEnded() {
        if (measuring) {
            measuring = false
            snapView = null
        }
    }

    /** Shows the lines and gaps for [id] where it sits now, as they look while it's dragged. */
    fun showSnap(id: String) {
        val item = items.firstOrNull { it.id == id } ?: return
        val box = item.bounds()
        val others = snapTargets(setOf(id))
        snapView = com.emilioeh.cudo.model.SnapView(
            com.emilioeh.cudo.model.Snap.guides(box, others),
            com.emilioeh.cudo.model.Snap.gaps(box, others, frameAround(box, setOf(id))),
        )
    }

    /** Shows the distances between two items, as a long press on the second one does. */
    fun measureBetween(a: String, b: String) {
        val one = items.firstOrNull { it.id == a } ?: return
        val two = items.firstOrNull { it.id == b } ?: return
        snapView = com.emilioeh.cudo.model.SnapView(
            gaps = com.emilioeh.cudo.model.Snap.measure(one.bounds(), two.bounds()),
            target = two.bounds().toList(),
        )
    }

    /** Turns the magnet off or on, and says which. */
    fun switchSnapping(on: Boolean) {
        snapping = on
        blip = if (on) "Snapping on" else "Snapping off"
    }

    /** A two-finger tap on the board: undo, and say so briefly. */
    fun fingerUndo() {
        val before = items
        undo()
        blip = if (items !== before) "Undone" else "Nothing to undo"
    }

    /** A three-finger tap on the board: redo, and say so briefly. */
    fun fingerRedo() {
        val before = items
        redo()
        blip = if (items !== before) "Redone" else "Nothing to redo"
    }

    /** Back: stop typing, then let go of the selection, then leave the board. True if handled. */
    fun back(): Boolean = when {
        colorPick != null -> {
            cancelColorPick()
            true
        }
        croppingId != null -> {
            cancelCrop()
            true
        }
        editingId != null -> {
            finishEditing()
            true
        }
        placing != null -> {
            placing = null
            erasing = false
            attachHover = null
            true
        }
        selectedIds.isNotEmpty() -> {
            pick(null)
            true
        }
        else -> false
    }

    /** The view that shows everything on the board, or null if it's empty. */
    fun extent(): FloatArray? = com.emilioeh.cudo.model.itemsBounds(items)

    /** Moves and zooms the view so the whole board shows. Says so when the board is empty. */
    fun fitBoard() {
        val b = extent()
        if (b == null) {
            note = "The board is empty, so there's nothing to fit."
            return
        }
        val fit = cam.fitting(b, width, height, density, margin = FIT_MARGIN)
        camera.value = fit.withZoom(fit.zoom)
    }

    /**
     * Moves the view to [id] and picks it. A frame fills the screen; anything else keeps the zoom
     * unless it's too big to show, then the view zooms out to fit it.
     */
    fun showItem(id: String) {
        val target = showTarget(id) ?: return
        camera.value = target
        pick(id)
    }

    /** Where the view is gliding to, set by [glideTo]; the board screen moves the view there smoothly. */
    var glide by mutableStateOf<Camera?>(null)

    /** Like [showItem], but the view glides there instead of jumping; the item is picked at once when [pickIt]. */
    fun glideTo(id: String, pickIt: Boolean = true) {
        val target = showTarget(id, inset = true) ?: return
        if (pickIt) pick(id)
        glide = target
    }

    /** Glides the view to show the board area [b] (left, top, right, bottom), zooming out if needed but never in. */
    fun glideToShow(b: FloatArray) {
        val room = (width - insetLeft - insetRight).coerceAtLeast(width * 0.3f)
        val fit = cam.fitting(b, room, height * 0.8f, density, margin = FIT_MARGIN)
        val z = minOf(cam.zoom, fit.zoom)
        val shift = (insetLeft - insetRight) / 2f / (z * density)
        glide = Camera((b[0] + b[2]) / 2f - shift, (b[1] + b[3]) / 2f, cam.zoom).withZoom(z)
    }

    /** Sets the view during a glide, keeping what's picked. */
    fun moveView(to: Camera) {
        camera.value = to
    }

    /** Screen pixels covered by open panels on the left and right, so a glide lands between them. */
    var insetLeft = 0f
    var insetRight = 0f

    /** Screen pixels covered at the bottom by the frame strip and map, when the strip is open. */
    var insetBottom = 0f

    private fun showTarget(id: String, inset: Boolean = false): Camera? {
        val item = items.firstOrNull { it.id == id } ?: return null
        if (editingId != null) finishEditing()
        if (croppingId != null) cancelCrop()
        placing = null
        val b = item.bounds()
        val l = if (inset) insetLeft else 0f
        val r = if (inset) insetRight else 0f
        val bt = if (inset) insetBottom else 0f
        val room = (width - l - r).coerceAtLeast(width * 0.3f)
        // With the strip open, also keep clear of the back and menu buttons at the top.
        val tp = if (bt > 0f) 64f * density else 0f
        val roomH = (height - bt - tp).coerceAtLeast(height * 0.4f)
        val fit = cam.fitting(b, room, roomH, density, margin = FIT_MARGIN)
        val target = if (item.kind == ItemKind.Frame) {
            fit.withZoom(fit.zoom)
        } else {
            Camera((b[0] + b[2]) / 2f, (b[1] + b[3]) / 2f, cam.zoom).withZoom(minOf(cam.zoom, fit.zoom))
        }
        // Centered in the room between the panels, not under them.
        val shift = (l - r) / 2f / (target.zoom * density)
        val lift = (bt - tp) / 2f / (target.zoom * density)
        return target.copy(centerX = target.centerX - shift, centerY = target.centerY + lift)
    }

    /** Puts the board point ([wx], [wy]) in the middle of the screen, keeping the zoom. */
    fun lookAt(wx: Float, wy: Float) {
        if (!wx.isFinite() || !wy.isFinite()) return
        camera.value = cam.copy(centerX = wx, centerY = wy)
    }

    /** The part of the board on screen now: left, top, right, bottom. */
    fun viewBounds(): FloatArray = floatArrayOf(worldX(0f), worldY(0f), worldX(width), worldY(height))

    companion object {
        /** Pencil points closer together than this many screen pixels are skipped. */
        const val INK_STEP_PX = 1.5f
        /** The eraser rubs at least every this many dp along a swipe. */
        const val ERASE_STEP_DP = 4f
        /** How far around the fingertip the eraser reaches, in dp. */
        const val ERASE_SLOP_DP = 8f
        /** A stroke shorter than this on screen, cut off by a second finger, was a pinch. */
        const val PINCH_INK_DP = 24f
        /** A wide note is this many times wider than tall, squared: 2 to 1. */
        const val WIDE_NOTE = 1.4142135f
        const val HANDLE_TOUCH_DP = 24f
        /** The most space arranging puts between things. */
        const val MAX_ARRANGE_GAP = 96f
        /** What the board's own controls cover, in dp from each edge, with room for the outline round a pick. */
        const val CLEAR_PAD_DP = 14f
        const val CLEAR_SIDE_DP = 46f
        const val CLEAR_TOP_DP = 114f
        const val CLEAR_BOTTOM_DP = 90f
        const val CLEAR_MAP_DP = 218f
        const val CLEAR_BIG_MAP_DP = 246f
        const val CLEAR_CORNER_DP = 206f
        /** Items moved by a finger get the magnifier when they're smaller than this on screen. */
        const val LOUPE_SMALL_DP = 96f
        const val ROTATE_REACH_DP = 30f
        /** How far outside each side a connect dot sits. */
        const val CONNECT_OUT_DP = 16f
        /** How close a dragged corner comes to lining up with its neighbor before it catches. */
        const val VERTEX_CATCH_DP = 10f
        /** How far the box around a group sits outside its items, matching the dashed outline. */
        const val GROUP_PAD_DP = 6f
        const val GROUP_MIN_SCALE = 0.01f
        /** A selected item's handles sit at least this far from its middle, across and down, on screen. */
        const val HANDLE_SPREAD_DP = 26f
        /** A new box or line smaller than this on screen was a tap, so it gets the standard size. */
        const val TAP_SIZE_DP = 12f
        /** The longest gap between two taps that still counts as a double tap. */
        const val DOUBLE_TAP_MS = 400L

        /** How near, in dp on screen, an edge comes before it snaps to another item. */
        const val SNAP_REACH_DP = 8f

        /** How far apart, in dp, two taps can land and still count as a double tap. */
        const val DOUBLE_TAP_SLOP_DP = 40f
        /** Room left around the board or a frame when the view fits it, as a share of the screen. */
        const val FIT_MARGIN = 0.08f
        /** [exportTarget] value for exporting the whole board. */
        const val EXPORT_BOARD = ""
        /** [exportTarget] value for exporting just the picked items. */
        const val EXPORT_PICKED = "\u0001picked"
    }
}

/**
 * Screen positions of the selection handles: corners (TL, TR, BR, BL), the top middle, and the
 * turn handle, which frames and lines don't have. A line's two corners are its start and end.
 */
/** The label shown while dragging, and the finger it sits by, in screen pixels. */
data class Readout(val text: String, val x: Float, val y: Float)

data class Handles(
    val corners: List<Pair<Float, Float>>,
    val topMiddle: Pair<Float, Float>,
    val rotate: Pair<Float, Float>?,
)

