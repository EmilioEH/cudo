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
enum class Ring { Top, Sticky, StickyColor, Add, Picture, Shape, Frames, Item }

/** What to export, how, and whether to share it. */
data class ExportRequest(val target: String, val format: ExportFormat, val perFrame: Boolean, val share: Boolean)

/** Whether the corner menu is open, and the rings it went through to get to the one showing. */
class ArcState {
    var open by mutableStateOf(false)
    private var stack by mutableStateOf(listOf(Ring.Top))
    val ring: Ring get() = stack.last()

    /** How many rings deep the menu is; the corner button steps back one. */
    val depth: Int get() = stack.size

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
fun arcItems(arc: ArcState, editor: BoardEditor, hooks: ArcHooks): List<ArcItem> {
    val close = arc::close
    fun startPlacing(kind: ItemKind) {
        editor.finishEditing()
        editor.select(null)
        editor.placing = kind
        close()
    }
    fun drawing(kind: ItemKind) = editor.placing == kind
    return when (arc.ring) {
        Ring.Top -> listOf(
            if (editor.panMode) {
                ArcItem("Move", ToolIcons.Move, "Move mode, tap for select") { editor.panMode = false }
            } else {
                ArcItem("Select", ToolIcons.Select, "Select mode, tap for move", on = true) { editor.panMode = true }
            },
            ArcItem("Sticky", ToolIcons.Sticky, "Sticky notes") { arc.go(Ring.Sticky) },
            ArcItem("Add", ToolIcons.Plus, "Add items") { arc.go(Ring.Add) },
        )
        Ring.Sticky -> listOf(
            ArcItem("Square", ToolIcons.Sticky, "Square sticky note") {
                editor.stickyWide = false
                editor.finishEditing()
                editor.placeInView(ItemKind.Sticky)
                close()
            },
            ArcItem("Wide", ToolIcons.StickyWide, "Wide sticky note") {
                editor.stickyWide = true
                editor.finishEditing()
                editor.placeInView(ItemKind.Sticky)
                close()
            },
            ArcItem("Color", null, "Sticky note color", swatch = Palette.argb[editor.stickyColor]) { arc.go(Ring.StickyColor) },
        )
        Ring.StickyColor -> Palette.argb.mapIndexed { i, c ->
            ArcItem(Palette.names[i], null, "${Palette.names[i]} sticky notes", swatch = c, on = editor.stickyColor == i) {
                editor.stickyColor = i
                arc.back()
            }
        }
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
            ArcItem("Frame", ToolIcons.Frame, "Frames", on = drawing(ItemKind.Frame)) { arc.go(Ring.Frames) },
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
            ArcItem("Cut out", ToolIcons.CutOut, "Add a photo without its background") {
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
        Ring.Frames -> Device.entries.map { dev ->
            ArcItem(dev.label, deviceIcon(dev), dev.label, on = drawing(ItemKind.Frame) && editor.frameDevice == dev) {
                editor.frameDevice = dev
                startPlacing(ItemKind.Frame)
            }
        }
        Ring.Item -> itemActions(arc, editor, hooks)
    }
}

/** With something picked: select more, duplicate, export, lock and delete. */
private fun itemActions(arc: ArcState, editor: BoardEditor, hooks: ArcHooks): List<ArcItem> {
    val picked = editor.picked
    val locked = picked.isNotEmpty() && picked.all { it.locked }
    return listOf(
        ArcItem("Select more", ToolIcons.SelectMore, "Select more", on = editor.addMode) {
            editor.addMode = !editor.addMode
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
