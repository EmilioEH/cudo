package com.emilioeh.cudo.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.edit.Align
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Device
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Shape

/** The rings of the corner menu. Make is what shows with nothing picked, Act with something picked. */
enum class Ring(val title: String?, val parent: Ring?) {
    Make(null, null),
    Add("Add", Make),
    Shapes("Shapes", Add),
    Lines("Lines", Add),
    Frames("Frame size", Add),
    Media("Media", Make),
    View("View", Make),
    Board("Board", Make),
    Act(null, null),
    More("More", Act),
}

/** Whether the corner menu is open, and which ring it shows. */
class ArcState {
    var open by mutableStateOf(false)
    var ring by mutableStateOf(Ring.Make)

    fun openAt(ring: Ring) {
        this.ring = ring
        open = true
    }

    fun close() {
        open = false
    }

    /** Back: up one ring, then closed. True if the menu was open. */
    fun back(): Boolean {
        if (!open) return false
        val up = ring.parent
        if (up != null) ring = up else close()
        return true
    }
}

/** What the corner menu needs from the screen around it. */
class ArcHooks(
    val addPhotos: () -> Unit,
    val icons: () -> Unit,
    val rename: () -> Unit,
    val layers: () -> Unit,
    val miniMapShown: Boolean,
    val toggleMiniMap: () -> Unit,
    val style: () -> Unit,
    val nameFrame: () -> Unit,
    val flip: () -> Unit,
)

/** Short names for the screen sizes, to fit the ring. */
private fun Device.short() = when (this) {
    Device.FoldCover -> "Cover"
    Device.FoldInner -> "Inner"
    Device.Android -> "Android"
    Device.IPhone -> "iPhone"
    Device.Tablet -> "Tablet"
    Device.Computer -> "Desktop"
}

/** The choices on the ring [ArcState.ring] shows now. */
fun arcItems(arc: ArcState, editor: BoardEditor, hooks: ArcHooks): List<ArcItem> {
    val close = arc::close
    fun startPlacing(kind: ItemKind) {
        editor.finishEditing()
        editor.select(null)
        editor.placing = kind
        close()
    }
    return when (arc.ring) {
        Ring.Make -> listOf(
            ArcItem("Add", ToolIcons.Plus, "Add items") { arc.ring = Ring.Add },
            ArcItem("Media", ToolIcons.Photo, "Photos, icons, stitching and collages") { arc.ring = Ring.Media },
            ArcItem("View", ToolIcons.Eye, "View options") { arc.ring = Ring.View },
            ArcItem("Board", ToolIcons.Grid, "Board options") { arc.ring = Ring.Board },
        )
        Ring.Add -> listOf(
            ArcItem("Note", ToolIcons.Sticky, "Sticky note") {
                editor.finishEditing()
                editor.placeInView(ItemKind.Sticky)
                close()
            },
            ArcItem("Text", ToolIcons.Text, "Text") {
                editor.finishEditing()
                editor.placeInView(ItemKind.Text)
                close()
            },
            ArcItem("Shape", shapeIcon(editor.boxShape), "Shapes", on = editor.placing == ItemKind.Box) { arc.ring = Ring.Shapes },
            ArcItem(
                if (editor.lineHeads) "Arrow" else "Line",
                if (editor.lineHeads) ToolIcons.Arrow else ToolIcons.Line,
                "Arrows and lines",
                on = editor.placing == ItemKind.Line,
            ) { arc.ring = Ring.Lines },
            ArcItem("Frame", ToolIcons.Frame, "Frames", on = editor.placing == ItemKind.Frame) { arc.ring = Ring.Frames },
        )
        Ring.Shapes -> Shape.picks.map { s ->
            ArcItem(s.short, shapeIcon(s), s.label, on = editor.placing == ItemKind.Box && editor.boxShape == s) {
                editor.boxShape = s
                startPlacing(ItemKind.Box)
            }
        }
        Ring.Lines -> listOf(
            ArcItem("Arrow", ToolIcons.Arrow, "Arrow", on = editor.placing == ItemKind.Line && editor.lineHeads) {
                editor.lineHeads = true
                startPlacing(ItemKind.Line)
            },
            ArcItem("Line", ToolIcons.Line, "Line", on = editor.placing == ItemKind.Line && !editor.lineHeads) {
                editor.lineHeads = false
                startPlacing(ItemKind.Line)
            },
        )
        Ring.Frames -> Device.entries.map { dev ->
            ArcItem(dev.short(), ToolIcons.Frame, dev.label, on = editor.placing == ItemKind.Frame && editor.frameDevice == dev) {
                editor.frameDevice = dev
                startPlacing(ItemKind.Frame)
            }
        }
        Ring.Media -> listOf(
            ArcItem("Photo", ToolIcons.Photo, "Add photos") {
                editor.finishEditing()
                editor.placing = null
                close()
                hooks.addPhotos()
            },
            ArcItem("Icon", ToolIcons.Icon, "Add an icon") {
                editor.finishEditing()
                editor.placing = null
                close()
                hooks.icons()
            },
            ArcItem("Stitch", ToolIcons.Stitch, "Stitch screenshots") {
                close()
                editor.stitchFromPhone()
            },
            ArcItem("Collage", ToolIcons.Collage, "Collage") {
                close()
                editor.collageFromPhone()
            },
        )
        Ring.View -> listOf(
            ArcItem("Fit", ToolIcons.FitAll, "Fit board") {
                editor.fitBoard()
                close()
            },
            ArcItem("${editor.camera.value.zoomPercent}%", ToolIcons.Zoom, "Zoom to 100%") {
                editor.camera.value = editor.camera.value.withZoom(1f)
                close()
            },
            ArcItem("Map", ToolIcons.Map, "Mini map", on = hooks.miniMapShown) {
                hooks.toggleMiniMap()
                close()
            },
            ArcItem("Layers", ToolIcons.Layers, "Show frames and layers") {
                close()
                hooks.layers()
            },
            ArcItem("Select", ToolIcons.Select, "Select mode", on = !editor.panMode) {
                editor.panMode = !editor.panMode
                close()
            },
        )
        Ring.Board -> listOf(
            ArcItem("Export", ToolIcons.Export, "Export board") {
                close()
                editor.exportTarget = BoardEditor.EXPORT_BOARD
            },
            ArcItem("Rename", ToolIcons.Pencil, "Rename board") {
                close()
                hooks.rename()
            },
            ArcItem("Flip side", ToolIcons.Flip, "Move menu to the other side") { hooks.flip() },
        )
        Ring.Act -> actItems(arc, editor, hooks)
        Ring.More -> moreItems(arc, editor, hooks)
    }
}

private fun selectMore(arc: ArcState, editor: BoardEditor) =
    ArcItem("Select more", ToolIcons.SelectMore, "Select more", on = editor.addMode) {
        editor.addMode = !editor.addMode
        arc.close()
    }

private fun moreRing(arc: ArcState) = ArcItem("More", ToolIcons.More, "More actions") { arc.ring = Ring.More }

private fun actItems(arc: ArcState, editor: BoardEditor, hooks: ArcHooks): List<ArcItem> {
    val one = editor.selected
    val picked = editor.picked
    if (one != null && one.locked) {
        return listOf(
            ArcItem("Unlock", ToolIcons.Unlock, "Unlock") {
                editor.toggleLock()
                arc.close()
            },
            selectMore(arc, editor),
            moreRing(arc),
        )
    }
    val arrange = ArcItem("Arrange", ToolIcons.Arrange, "Arrange", menu = { done -> ArrangeMenu(editor, picked.size, done) })
    val duplicate = ArcItem("Duplicate", ToolIcons.Copy, "Duplicate") {
        editor.duplicate()
        arc.close()
    }
    val delete = ArcItem("Delete", ToolIcons.Trash, "Delete", danger = true) {
        editor.delete()
        arc.close()
    }
    if (one != null) {
        return listOf(
            ArcItem("Style", ToolIcons.Style, "Style") {
                arc.close()
                hooks.style()
            },
            arrange,
            duplicate,
            delete,
            moreRing(arc),
        )
    }
    return buildList {
        if (editor.canUngroup) {
            add(ArcItem("Ungroup", ToolIcons.Ungroup, "Ungroup picked items") { editor.ungroup() })
        } else if (editor.canGroup) {
            add(ArcItem("Group", ToolIcons.Group, "Group picked items") { editor.group() })
        }
        add(arrange)
        add(duplicate)
        if (picked.any { !it.locked }) add(delete)
        add(moreRing(arc))
    }
}

private fun exportName(item: Item) = when {
    item.isStitch -> "Export stitch"
    item.isCollage -> "Export collage"
    item.kind == ItemKind.Photo -> "Export photo"
    item.kind == ItemKind.Frame -> "Export frame"
    else -> "Export picked items"
}

private fun moreItems(arc: ArcState, editor: BoardEditor, hooks: ArcHooks): List<ArcItem> {
    val one = editor.selected
    val picked = editor.picked
    val close = arc::close
    return buildList {
        if (one != null) {
            if (!one.locked) {
                when (one.kind) {
                    ItemKind.Sticky, ItemKind.Text -> add(
                        ArcItem("Edit", ToolIcons.Pencil, "Edit text") {
                            close()
                            editor.startEditing(one.id)
                        },
                    )
                    ItemKind.Photo -> {
                        add(ArcItem("Crop", ToolIcons.Crop, "Crop photo") { close(); editor.startCrop() })
                        if (one.isStitch) add(ArcItem("Stitch", ToolIcons.Stitch, "Edit stitch") { close(); editor.editStitch() })
                        if (one.isCollage) add(ArcItem("Collage", ToolIcons.Collage, "Edit collage") { close(); editor.editCollage() })
                    }
                    ItemKind.Frame -> {
                        add(ArcItem("Name", ToolIcons.Pencil, "Name frame") { close(); hooks.nameFrame() })
                        add(ArcItem("Fit", ToolIcons.FitAll, "Fit frame to what's on it") { close(); editor.fitFrame(one.id) })
                    }
                    else -> Unit
                }
            }
            val target = if (one.kind == ItemKind.Photo || one.kind == ItemKind.Frame) one.id else BoardEditor.EXPORT_PICKED
            add(ArcItem("Export", ToolIcons.Export, exportName(one)) { close(); editor.exportTarget = target })
            if (one.locked) {
                add(ArcItem("Unlock", ToolIcons.Unlock, "Unlock") { editor.toggleLock(); close() })
            } else {
                add(ArcItem("Lock", ToolIcons.Lock, "Lock") { editor.toggleLock(); close() })
            }
        } else {
            if (editor.canStitchPicked) add(ArcItem("Stitch", ToolIcons.Stitch, "Stitch picked photos") { close(); editor.stitchPicked() })
            if (editor.canCollagePicked) add(ArcItem("Collage", ToolIcons.Collage, "Make a collage of picked photos") { close(); editor.collagePicked() })
            add(ArcItem("Export", ToolIcons.Export, "Export picked items") { close(); editor.exportTarget = BoardEditor.EXPORT_PICKED })
            if (picked.any { !it.locked }) {
                add(ArcItem("Lock", ToolIcons.Lock, "Lock") { editor.toggleLock(); close() })
            } else {
                add(ArcItem("Unlock", ToolIcons.Unlock, "Unlock") { editor.toggleLock(); close() })
            }
        }
        add(selectMore(arc, editor))
    }
}

/** What sits in front, and for several items, lining them up. */
@Composable
private fun ColumnScope.ArrangeMenu(editor: BoardEditor, count: Int, done: () -> Unit) {
    val forward = editor.canBringForward
    val backward = editor.canSendBackward
    ArcMenuRow(ToolIcons.ToFront, "Bring to front", forward) { editor.bringToFront(); done() }
    // The one-step moves keep the menu open, so a few taps can walk an item through a pile.
    ArcMenuRow(ToolIcons.Forward, "Bring forward", forward) { editor.bringForward() }
    ArcMenuRow(ToolIcons.Backward, "Send backward", backward) { editor.sendBackward() }
    ArcMenuRow(ToolIcons.ToBack, "Send to back", backward) { editor.sendToBack(); done() }
    if (count >= 2) {
        fun pick(how: Align) { editor.align(how); done() }
        HorizontalDivider()
        ArcMenuRow(ToolIcons.AlignItemsLeft, "Align left", true) { pick(Align.Left) }
        ArcMenuRow(ToolIcons.AlignItemsCenter, "Align centers", true) { pick(Align.Center) }
        ArcMenuRow(ToolIcons.AlignItemsRight, "Align right", true) { pick(Align.Right) }
        ArcMenuRow(ToolIcons.AlignItemsTop, "Align top", true) { pick(Align.Top) }
        ArcMenuRow(ToolIcons.AlignItemsMiddle, "Align middles", true) { pick(Align.Middle) }
        ArcMenuRow(ToolIcons.AlignItemsBottom, "Align bottom", true) { pick(Align.Bottom) }
        val three = count >= 3
        HorizontalDivider()
        ArcMenuRow(ToolIcons.SpaceAcross, "Space evenly across", three, if (three) null else "Pick 3 or more") {
            editor.spaceEvenly(across = true); done()
        }
        ArcMenuRow(ToolIcons.SpaceDown, "Space evenly down", three, if (three) null else "Pick 3 or more") {
            editor.spaceEvenly(across = false); done()
        }
    }
}

@Composable
private fun ArcMenuRow(icon: ImageVector, label: String, enabled: Boolean, note: String? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column {
                Text(label)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall)
            }
        },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
        onClick = onClick,
        enabled = enabled,
    )
}

/** What a picked item is called, for the label by the menu and the layers list. */
fun kindName(item: Item) = when (item.kind) {
    ItemKind.Sticky -> "Sticky note"
    ItemKind.Box -> item.shape.label
    ItemKind.Text -> "Text"
    ItemKind.Photo -> when {
        item.isStitch -> "Stitch"
        item.isCollage -> "Collage"
        else -> "Photo"
    }
    ItemKind.Frame -> "Frame"
    ItemKind.Line -> if (item.endHead || item.startHead) "Arrow" else "Line"
    ItemKind.Icon -> "Icon"
}

/** The label by the menu for what's picked. */
fun pickedTitle(editor: BoardEditor): String? {
    val one = editor.selected
    val picked = editor.picked
    return when {
        one != null -> kindName(one) + if (one.locked) ", locked" else ""
        picked.size > 1 -> if (editor.pickedGroup != null) "Group of ${picked.size}" else "${picked.size} picked"
        else -> null
    }
}
