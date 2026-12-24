package com.emilioeh.cudo.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Device
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Shape

/**
 * The rings of the corner menu. Top is what shows with nothing picked, Item with something
 * picked. Every choice is an icon; the corner button steps back out.
 */
enum class Ring { Top, Add, Picture, Shape, Item }

/** What to export, how, and whether to share it. */
data class ExportRequest(val target: String, val format: ExportFormat, val perFrame: Boolean, val share: Boolean)

/** Whether the corner menu is open, and the rings it went through to get to the one showing. */
class ArcState {
    var open by mutableStateOf(false)
    private var stack by mutableStateOf(listOf(Ring.Top))
    val ring: Ring get() = stack.last()

    /** How many rings deep the menu is; the corner button steps back one. */
    val depth: Int get() = stack.size

    /** The ring this one came from, or null at the first ring. */
    val parent: Ring? get() = stack.getOrNull(stack.size - 2)

    fun openAt(ring: Ring) {
        stack = listOf(ring)
        open = true
    }

    /** Brings up [ring] in place of the one showing; the corner button returns. */
    fun go(ring: Ring) {
        stack = stack + ring
        open = true
    }

    fun close() {
        open = false
    }

    /** Back: up one ring, then closed. True if the menu was open. */
    fun back(): Boolean {
        if (!open) return false
        if (stack.size > 1) stack = stack.dropLast(1) else close()
        return true
    }
}

/** Which choice of the ring before opens [ring], for the circle on the band; -1 when none does. */
fun pickedInParent(ring: Ring): Int = when (ring) {
    Ring.Add -> 0
    Ring.Picture -> 0
    Ring.Shape -> 1
    else -> -1
}

/** What the corner menu needs from the screen around it. */
class ArcHooks(
    val addPhotos: () -> Unit,
    val cutOut: () -> Unit,
    val icons: () -> Unit,
    /** Asks how to export the picked items. */
    val export: () -> Unit,
)

/** Each kind of frame gets its own picture, since the ring has no words. */
fun deviceIcon(device: Device): ImageVector = when (device) {
    Device.FoldCover -> ToolIcons.DeviceFoldCover
    Device.FoldInner -> ToolIcons.DeviceFoldInner
    Device.Android -> ToolIcons.DevicePhone
    Device.IPhone -> ToolIcons.DeviceIPhone
    Device.Tablet -> ToolIcons.DeviceTablet
    Device.Computer -> ToolIcons.DeviceComputer
}

/** The choices on the ring that's up. */
fun arcItems(arc: ArcState, editor: BoardEditor, hooks: ArcHooks, ring: Ring = arc.ring): List<ArcItem> {
    val close = arc::close
    fun startPlacing(kind: ItemKind) {
        // Taking a tool goes back to Select, since Pan can't place anything.
        editor.switchPan(false)
        editor.finishEditing()
        editor.select(null)
        editor.placing = kind
        close()
    }
    fun drawing(kind: ItemKind) = editor.placing == kind
    return when (ring) {
        // Top right to bottom left: Add, Sticky note, Draw, Frame. Pan and Select live by the map.
        Ring.Top -> listOf(
            ArcItem("Add", ToolIcons.Plus, "Add items") { arc.go(Ring.Add) },
            // One tap drops a square note in the last note color, ready to type; the panel changes its shape and color.
            ArcItem("Sticky", ToolIcons.Sticky, "Add a sticky note") {
                editor.stickyWide = false
                editor.finishEditing()
                editor.placeInView(ItemKind.Sticky)
                close()
            },
            ArcItem("Pencil", ToolIcons.Draw, "Draw with the pencil", on = editor.drawing) {
                editor.startDrawing()
                close()
            },
            // A frame any size: drag on the board to draw it. The frame's panel sets a screen size.
            ArcItem("Frame", ToolIcons.Frame, "Draw a frame", on = drawing(ItemKind.Frame)) {
                editor.frameDevice = null
                startPlacing(ItemKind.Frame)
            },
        )
        Ring.Add -> listOf(
            ArcItem("Picture", ToolIcons.Photo, "Pictures") { arc.go(Ring.Picture) },
            ArcItem("Shape", shapeIcon(editor.boxShape), "Shapes", on = drawing(ItemKind.Box) || drawing(ItemKind.Line)) { arc.go(Ring.Shape) },
            ArcItem("Text", ToolIcons.Text, "Text") {
                editor.finishEditing()
                editor.placeInView(ItemKind.Text)
                close()
            },
            ArcItem("Icon", ToolIcons.Icon, "Add an icon") {
                editor.finishEditing()
                editor.placing = null
                close()
                hooks.icons()
            },
        )
        Ring.Picture -> listOf(
            ArcItem("Photo", ToolIcons.Photo, "Add photos") {
                editor.finishEditing()
                editor.placing = null
                close()
                hooks.addPhotos()
            },
            ArcItem("Stitch", ToolIcons.Stitch, "Stitch screenshots") {
                close()
                editor.stitchFromPhone()
            },
            ArcItem("Collage", ToolIcons.Collage, "Collage") {
                close()
                editor.collageFromPhone()
            },
            ArcItem("Cut out", ToolIcons.CutOut, "Cut parts out of a photo") {
                close()
                hooks.cutOut()
            },
        )
        Ring.Shape -> listOf(Shape.Box, Shape.Circle, Shape.Triangle, Shape.Diamond).map { s ->
            ArcItem(s.short, shapeIcon(s), s.label, on = drawing(ItemKind.Box) && editor.boxShape == s) {
                editor.boxShape = s
                startPlacing(ItemKind.Box)
            }
        } + listOf(
            ArcItem("Arrow", ToolIcons.Arrow, "Arrow", on = drawing(ItemKind.Line) && editor.lineHeads) {
                editor.lineHeads = true
                startPlacing(ItemKind.Line)
            },
            ArcItem("Line", ToolIcons.Line, "Line", on = drawing(ItemKind.Line) && !editor.lineHeads) {
                editor.lineHeads = false
                startPlacing(ItemKind.Line)
            },
        )
        Ring.Item -> itemActions(arc, editor, hooks)
    }
}

/** With something picked: select more, group or ungroup, duplicate, export, lock and delete. */
private fun itemActions(arc: ArcState, editor: BoardEditor, hooks: ArcHooks): List<ArcItem> {
    val picked = editor.picked
    val locked = picked.isNotEmpty() && picked.all { it.locked }
    return listOfNotNull(
        ArcItem("Select more", ToolIcons.SelectMore, "Select more", on = editor.addMode) {
            editor.addMode = !editor.addMode
        },
        when {
            editor.canUngroup -> ArcItem("Ungroup", ToolIcons.Ungroup, "Ungroup") { editor.ungroup() }
            picked.size > 1 -> ArcItem("Group", ToolIcons.Group, "Group", enabled = editor.canGroup) {
                editor.group()
                editor.addMode = false
            }
            else -> null
        },
        ArcItem("Duplicate", ToolIcons.Copy, "Duplicate") { editor.duplicate() },
        ArcItem("Export", ToolIcons.Export, "Export") { hooks.export() },
        if (locked) {
            ArcItem("Unlock", ToolIcons.Unlock, "Unlock", on = true) { editor.toggleLock() }
        } else {
            ArcItem("Lock", ToolIcons.Lock, "Lock") { editor.toggleLock() }
        },
        ArcItem("Delete", ToolIcons.Trash, "Delete", danger = true, enabled = picked.any { !it.locked }) {
            editor.delete()
            arc.close()
        },
    )
}
