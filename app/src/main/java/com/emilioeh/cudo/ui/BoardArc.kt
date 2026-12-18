package com.emilioeh.cudo.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.emilioeh.cudo.edit.Align
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Device
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.Shape
import kotlin.math.abs
import kotlin.math.min

/**
 * The rings of the corner menu. Make is what shows with nothing picked, Act with something
 * picked. [title] is the name the corner button shows while the ring is up.
 */
enum class Ring(val title: String) {
    Make("Tools"),
    Add("Add"),
    Shapes("Shapes"),
    Lines("Lines"),
    Frames("Frames"),
    Media("Media"),
    View("View"),
    Board("Board"),
    Export("Export"),
    ExportHow("Save or share"),
    Act("Item"),
    Style("Style"),
    Color("Color"),
    Fill("Fill"),
    Border("Border"),
    BorderColor("Border color"),
    Thickness("Thickness"),
    Dashes("Dashes"),
    Font("Text"),
    TextColor("Text color"),
    TextSize("Text size"),
    Corners("Corners"),
    Angle("Angle"),
    Shape("Shape"),
    Square("Square"),
    Ends("Arrow-heads"),
    Route("Line type"),
    Name("Name"),
    NameColor("Name color"),
    Arrange("Arrange"),
    Align("Align"),
    More("More"),
}

/** What to export, how, and whether to share it: what the Export rings build up. */
data class ExportRequest(val target: String, val format: ExportFormat, val perFrame: Boolean, val share: Boolean)

/** Whether the corner menu is open, and the rings it went through to get to the one showing. */
class ArcState {
    var open by mutableStateOf(false)
    private var stack by mutableStateOf(listOf(Ring.Make))
    val ring: Ring get() = stack.last()
    /** How many rings deep the menu is; a ring deeper than the first ends with Back. */
    val depth: Int get() = stack.size

    /** What the Export rings are exporting, and in which format. */
    var exportTarget by mutableStateOf(BoardEditor.EXPORT_BOARD)
    var exportFormat by mutableStateOf(ExportFormat.PNG)
    var exportPerFrame by mutableStateOf(true)

    fun openAt(ring: Ring) {
        stack = listOf(ring)
        open = true
    }

    /** Brings up [ring] in place of the one showing; Back returns. */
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
    val icons: () -> Unit,
    val rename: () -> Unit,
    val layers: () -> Unit,
    val miniMapShown: Boolean,
    val toggleMiniMap: () -> Unit,
    val nameFrame: () -> Unit,
    val flip: () -> Unit,
    /** Opens the panel for any color, changing the picked item live with [apply]. */
    val anyColor: (title: String, initial: Long, apply: (Item, Long) -> Item) -> Unit,
    /** Opens the panel with every font. */
    val fonts: () -> Unit,
    /** The size a sticky's text is fitted to. */
    val stickyFont: (Item) -> Float,
    val export: (ExportRequest) -> Unit,
    /** How many frames the board has, for the page-per-frame choice. */
    val frameCount: Int,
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

/** The name the corner button shows for the ring that's up. */
fun ringName(arc: ArcState, editor: BoardEditor): String = when (arc.ring) {
    Ring.Act -> pickedTitle(editor) ?: Ring.Act.title
    else -> arc.ring.title
}

/** The choices on the ring [ArcState.ring] shows now, ending with Back on any ring but the first. */
fun arcItems(arc: ArcState, editor: BoardEditor, hooks: ArcHooks): List<ArcItem> {
    val items = ringItems(arc, editor, hooks)
    return if (arc.depth > 1) items + ArcItem("Back", ToolIcons.BackArrow, "Back") { arc.back() } else items
}

private fun ringItems(arc: ArcState, editor: BoardEditor, hooks: ArcHooks): List<ArcItem> {
    val close = arc::close
    fun startPlacing(kind: ItemKind) {
        editor.finishEditing()
        editor.select(null)
        editor.placing = kind
        close()
    }
    val one = editor.selected
    return when (arc.ring) {
        Ring.Make -> listOf(
            ArcItem("Add", ToolIcons.Plus, "Add items") { arc.go(Ring.Add) },
            ArcItem("Media", ToolIcons.Photo, "Photos, icons, stitching and collages") { arc.go(Ring.Media) },
            ArcItem("View", ToolIcons.Eye, "View options") { arc.go(Ring.View) },
            ArcItem("Board", ToolIcons.Grid, "Board options") { arc.go(Ring.Board) },
        )
        Ring.Add -> listOf(
            ArcItem("Note", ToolIcons.Sticky, "Sticky note") {
                editor.finishEditing()
                editor.placeInView(ItemKind.Sticky)
            },
            ArcItem("Text", ToolIcons.Text, "Text") {
                editor.finishEditing()
                editor.placeInView(ItemKind.Text)
            },
            ArcItem("Shape", shapeIcon(editor.boxShape), "Shapes", on = editor.placing == ItemKind.Box) { arc.go(Ring.Shapes) },
            ArcItem(
                if (editor.lineHeads) "Arrow" else "Line",
                if (editor.lineHeads) ToolIcons.Arrow else ToolIcons.Line,
                "Arrows and lines",
                on = editor.placing == ItemKind.Line,
            ) { arc.go(Ring.Lines) },
            ArcItem("Frame", ToolIcons.Frame, "Frames", on = editor.placing == ItemKind.Frame) { arc.go(Ring.Frames) },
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
            ArcItem("Fit", ToolIcons.FitAll, "Fit board") { editor.fitBoard() },
            ArcItem("${editor.camera.value.zoomPercent}%", ToolIcons.Zoom, "Zoom to 100%") {
                editor.camera.value = editor.camera.value.withZoom(1f)
            },
            ArcItem("Map", ToolIcons.Map, "Mini map", on = hooks.miniMapShown) { hooks.toggleMiniMap() },
            ArcItem("Layers", ToolIcons.Layers, "Show frames and layers") {
                close()
                hooks.layers()
            },
            ArcItem("Select", ToolIcons.Select, "Select mode", on = !editor.panMode) { editor.panMode = !editor.panMode },
        )
        Ring.Board -> listOf(
            ArcItem("Export", ToolIcons.Export, "Export board") {
                arc.exportTarget = BoardEditor.EXPORT_BOARD
                arc.go(Ring.Export)
            },
            ArcItem("Rename", ToolIcons.Pencil, "Rename board") { hooks.rename() },
            ArcItem("Flip side", ToolIcons.Flip, "Move menu to the other side") { hooks.flip() },
        )
        Ring.Export -> exportItems(arc, hooks)
        Ring.ExportHow -> listOf(
            ArcItem("Save", ToolIcons.Export, "Save to phone") {
                close()
                hooks.export(ExportRequest(arc.exportTarget, arc.exportFormat, arc.exportPerFrame, share = false))
            },
            ArcItem("Share", ToolIcons.Arrow, "Share") {
                close()
                hooks.export(ExportRequest(arc.exportTarget, arc.exportFormat, arc.exportPerFrame, share = true))
            },
        )
        Ring.Act -> actItems(arc, editor)
        Ring.More -> moreItems(arc, editor, hooks)
        Ring.Arrange -> arrangeItems(arc, editor)
        Ring.Align -> alignItems(editor)
        else -> if (one == null || one.locked) emptyList() else styleRing(arc, editor, hooks, one)
    }
}

private fun exportItems(arc: ArcState, hooks: ArcHooks): List<ArcItem> {
    fun pick(format: ExportFormat, perFrame: Boolean) {
        arc.exportFormat = format
        arc.exportPerFrame = perFrame
        arc.go(Ring.ExportHow)
    }
    val pages = arc.exportTarget == BoardEditor.EXPORT_BOARD && hooks.frameCount > 0
    return buildList {
        add(ArcItem("PNG", null, "PNG, sharpest for screens and text") { pick(ExportFormat.PNG, false) })
        add(ArcItem("JPG", null, "JPG, smaller file for photos") { pick(ExportFormat.JPG, false) })
        add(ArcItem("PDF", null, if (pages) "PDF, whole board on one page" else "PDF") { pick(ExportFormat.PDF, false) })
        if (pages) {
            val label = if (hooks.frameCount == 1) "Frame page" else "Page per frame"
            add(ArcItem(label, null, "PDF, $label".lowercase().replaceFirstChar { it.uppercase() }) { pick(ExportFormat.PDF, true) })
        }
    }
}

private fun actItems(arc: ArcState, editor: BoardEditor): List<ArcItem> {
    val one = editor.selected
    val picked = editor.picked
    val duplicate = ArcItem("Duplicate", ToolIcons.Copy, "Duplicate") { editor.duplicate() }
    val delete = ArcItem("Delete", ToolIcons.Trash, "Delete", danger = true) {
        editor.delete()
        arc.close()
    }
    val more = ArcItem("More", ToolIcons.More, "More actions") { arc.go(Ring.More) }
    val arrange = ArcItem("Arrange", ToolIcons.Arrange, "Arrange") { arc.go(Ring.Arrange) }
    if (one != null && one.locked) {
        return listOf(
            ArcItem("Unlock", ToolIcons.Unlock, "Unlock") { editor.toggleLock() },
            duplicate,
            more,
        )
    }
    if (one != null) return listOf(ArcItem("Style", ToolIcons.Style, "Style") { arc.go(Ring.Style) }, arrange, duplicate, delete, more)
    return buildList {
        add(arrange)
        add(duplicate)
        if (picked.any { !it.locked }) add(delete)
        add(more)
    }
}

private fun arrangeItems(arc: ArcState, editor: BoardEditor): List<ArcItem> {
    val count = editor.picked.size
    val forward = editor.canBringForward
    val backward = editor.canSendBackward
    val locked = editor.picked.isNotEmpty() && editor.picked.all { it.locked }
    return buildList {
        add(ArcItem("To front", ToolIcons.ToFront, "Bring to front", enabled = forward, weight = 0.9f) { editor.bringToFront() })
        add(ArcItem("Forward", ToolIcons.Forward, "Bring forward", enabled = forward, weight = 0.9f) { editor.bringForward() })
        add(ArcItem("Backward", ToolIcons.Backward, "Send backward", enabled = backward, weight = 0.9f) { editor.sendBackward() })
        add(ArcItem("To back", ToolIcons.ToBack, "Send to back", enabled = backward, weight = 0.9f) { editor.sendToBack() })
        if (count >= 2) {
            add(ArcItem("Align", ToolIcons.AlignItemsLeft, "Align") { arc.go(Ring.Align) })
            if (editor.canUngroup) {
                add(ArcItem("Ungroup", ToolIcons.Ungroup, "Ungroup picked items") { editor.ungroup() })
            } else {
                add(ArcItem("Group", ToolIcons.Group, "Group picked items", enabled = editor.canGroup) { editor.group() })
            }
        }
        add(
            ArcItem(if (locked) "Unlock" else "Lock", if (locked) ToolIcons.Unlock else ToolIcons.Lock, if (locked) "Unlock" else "Lock") {
                editor.toggleLock()
                arc.openAt(Ring.Act)
            },
        )
    }
}

private fun alignItems(editor: BoardEditor): List<ArcItem> {
    val three = editor.picked.size >= 3
    fun a(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, how: Align) =
        ArcItem(label, icon, desc, weight = 0.85f) { editor.align(how) }
    return listOf(
        a("Left", ToolIcons.AlignItemsLeft, "Align left", Align.Left),
        a("Center", ToolIcons.AlignItemsCenter, "Align centers", Align.Center),
        a("Right", ToolIcons.AlignItemsRight, "Align right", Align.Right),
        a("Top", ToolIcons.AlignItemsTop, "Align top", Align.Top),
        a("Middle", ToolIcons.AlignItemsMiddle, "Align middles", Align.Middle),
        a("Bottom", ToolIcons.AlignItemsBottom, "Align bottom", Align.Bottom),
        ArcItem("Across", ToolIcons.SpaceAcross, "Space evenly across", enabled = three, weight = 0.85f) { editor.spaceEvenly(across = true) },
        ArcItem("Down", ToolIcons.SpaceDown, "Space evenly down", enabled = three, weight = 0.85f) { editor.spaceEvenly(across = false) },
    )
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
    val close = arc::close
    fun export(target: String, description: String) = ArcItem("Export", ToolIcons.Export, description) {
        arc.exportTarget = target
        arc.go(Ring.Export)
    }
    val selectMore = ArcItem("Select more", ToolIcons.SelectMore, "Select more", on = editor.addMode) {
        editor.addMode = !editor.addMode
        close()
    }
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
                        add(ArcItem("Name", ToolIcons.Pencil, "Name frame") { hooks.nameFrame() })
                        add(ArcItem("Fit", ToolIcons.FitAll, "Fit frame to what's on it") { editor.fitFrame(one.id) })
                    }
                    else -> Unit
                }
            }
            val target = if (one.kind == ItemKind.Photo || one.kind == ItemKind.Frame) one.id else BoardEditor.EXPORT_PICKED
            add(export(target, exportName(one)))
        } else {
            if (editor.canStitchPicked) add(ArcItem("Stitch", ToolIcons.Stitch, "Stitch picked photos") { close(); editor.stitchPicked() })
            if (editor.canCollagePicked) add(ArcItem("Collage", ToolIcons.Collage, "Make a collage of picked photos") { close(); editor.collagePicked() })
            add(export(BoardEditor.EXPORT_PICKED, "Export picked items"))
        }
        add(selectMore)
    }
}

// ---- Style: every choice shows on the band, so the picked item stays in view and changes as you tap.

private fun styleRing(arc: ArcState, editor: BoardEditor, hooks: ArcHooks, item: Item): List<ArcItem> = when (arc.ring) {
    Ring.Style -> styleItems(arc, item)
    Ring.Color -> colorItems(editor, hooks, "Color", item.mainColor, none = false) { it, c -> it.withMainColor(c) }
    Ring.Fill -> fillItems(editor, hooks, item)
    Ring.Border -> listOf(
        ArcItem("Color", ToolIcons.Style, "Border color", swatch = item.strokeColor, labeled = true) { arc.go(Ring.BorderColor) },
        ArcItem("Thickness", null, "Border thickness") { arc.go(Ring.Thickness) },
        ArcItem("Dashes", null, "Border style") { arc.go(Ring.Dashes) },
    )
    Ring.BorderColor -> colorItems(editor, hooks, "Border color", item.strokeColor, none = !outlineOnly(item)) { it, c -> it.withBorderColor(c) }
    Ring.Thickness -> thicknessItems(editor, item)
    Ring.Dashes -> Dash.entries.map { d ->
        ArcItem(d.name, null, d.name, on = item.dash == d) { editor.setDash(d) }
    }
    Ring.Font -> fontItems(arc, editor, hooks, item)
    Ring.TextColor -> colorItems(
        editor, hooks, "Text color", item.inkColor, none = false,
        auto = if (item.kind == ItemKind.Sticky) item.textArgb == Look.AUTO else null,
    ) { it, c -> it.copy(textArgb = c) }
    Ring.TextSize -> textSizeItems(editor, hooks, item)
    Ring.Corners -> cornerItems(editor, item)
    Ring.Angle -> listOf(0f, 45f, 90f, 135f, 180f, 270f).map { deg ->
        val label = "${deg.toInt()}°"
        ArcItem(label, null, "Turn to $label", on = sameAngle(item.rotation, deg), weight = 0.85f) { editor.setAngle(deg) }
    }
    Ring.Shape -> Shape.picks.map { s ->
        ArcItem(s.short, shapeIcon(s), s.label, on = item.shape == s) { editor.setShape(s) }
    } + squareItems(editor, item)
    Ring.Square -> squareItems(editor, item)
    Ring.Ends -> listOf(
        ArcItem("End", ToolIcons.EndsEnd, "Arrow at the end", on = !item.startHead && item.endHead) { editor.setHeads(false, true) },
        ArcItem("Start", ToolIcons.EndsStart, "Arrow at the start", on = item.startHead && !item.endHead) { editor.setHeads(true, false) },
        ArcItem("Both", ToolIcons.EndsBoth, "Arrows at both ends", on = item.startHead && item.endHead) { editor.setHeads(true, true) },
        ArcItem("None", ToolIcons.EndsNone, "No arrows", on = !item.startHead && !item.endHead) { editor.setHeads(false, false) },
    )
    Ring.Route -> listOf(
        ArcItem("Straight", ToolIcons.RouteStraight, "Straight", on = item.route == Route.Straight) { editor.setRoute(Route.Straight) },
        ArcItem("Curved", ToolIcons.RouteCurved, "Curved", on = item.route == Route.Curved) { editor.setRoute(Route.Curved) },
        ArcItem("Angled", ToolIcons.RouteAngled, "Angled", on = item.route == Route.Angled) { editor.setRoute(Route.Angled) },
    )
    Ring.Name -> listOf(
        ArcItem("Color", ToolIcons.Style, "Name color", swatch = if (item.titleArgb == Look.AUTO) Look.AUTO else item.titleArgb, labeled = true) {
            arc.go(Ring.NameColor)
        },
    ) + stepItems(
        what = "Name size",
        value = item.titleSize,
        steps = TITLE_STEPS,
        set = { v -> editor.restyle { it.copy(titleSize = v) } },
    )
    Ring.NameColor -> colorItems(editor, hooks, "Name color", item.titleArgb, none = false, auto = item.titleArgb == Look.AUTO) { it, c ->
        it.copy(titleArgb = c)
    }
    else -> emptyList()
}

/** The first Style ring: what about the picked item can change, by kind. */
private fun styleItems(arc: ArcState, item: Item): List<ArcItem> {
    val color = ArcItem("Color", ToolIcons.Style, "Color", swatch = item.mainColor, labeled = true) { arc.go(Ring.Color) }
    val border = ArcItem("Border", ToolIcons.Outline, "Border") { arc.go(Ring.Border) }
    val corners = ArcItem("Corners", ToolIcons.Corners, "Round corners") { arc.go(Ring.Corners) }
    val angle = ArcItem("Angle", ToolIcons.Turn, "Angle") { arc.go(Ring.Angle) }
    val font = ArcItem("Font", ToolIcons.Font, "Font and text") { arc.go(Ring.Font) }
    val square = ArcItem("Square", ToolIcons.Box, "Square and proportions") { arc.go(Ring.Square) }
    return when (item.kind) {
        ItemKind.Box -> listOfNotNull(
            ArcItem("Shape", shapeIcon(item.shape), "Change shape") { arc.go(Ring.Shape) },
            color,
            ArcItem("Fill", ToolIcons.Filled, "Fill") { arc.go(Ring.Fill) },
            border,
            corners.takeIf { item.hasCorners },
            angle,
        )
        ItemKind.Sticky -> listOf(color, font, border, corners, square, angle)
        ItemKind.Text -> listOf(color, font, angle)
        ItemKind.Icon -> listOf(color, ArcItem("Fill", ToolIcons.Filled, "Fill") { arc.go(Ring.Fill) }, angle)
        ItemKind.Photo -> listOf(border, corners, angle)
        ItemKind.Frame -> listOf(color, border, corners, square, ArcItem("Name", ToolIcons.Text, "Name look") { arc.go(Ring.Name) })
        ItemKind.Line -> listOf(
            color,
            ArcItem("Thickness", null, "Line thickness") { arc.go(Ring.Thickness) },
            ArcItem("Dashes", null, "Line style") { arc.go(Ring.Dashes) },
            ArcItem("Ends", endsIcon(item), "Arrowheads") { arc.go(Ring.Ends) },
            ArcItem("Type", routeIcon(item.route), "Line type") { arc.go(Ring.Route) },
        )
    }
}

/** An outline shape's border is all there is of it, so it can't be taken away. */
private fun outlineOnly(item: Item) = (item.kind == ItemKind.Box && !item.hasFill) || item.kind == ItemKind.Line

private fun Item.withBorderColor(c: Long): Item {
    if (c == Look.NONE) return copy(strokeArgb = Look.NONE)
    val w = when {
        borderWidth > 0f -> borderWidth
        kind == ItemKind.Box || kind == ItemKind.Photo -> Defaults.BOX_STROKE
        else -> Defaults.STICKY_BORDER
    }
    return copy(strokeArgb = c, strokeWidth = w)
}

/** The six one-tap colors as dots, with none or automatic where they make sense, then any color. */
private fun colorItems(
    editor: BoardEditor,
    hooks: ArcHooks,
    title: String,
    current: Long,
    none: Boolean,
    auto: Boolean? = null,
    apply: (Item, Long) -> Item,
): List<ArcItem> = buildList {
    val isAuto = auto == true
    if (auto != null) add(ArcItem("Auto", null, "Automatic color", swatch = Look.AUTO, on = isAuto, weight = 0.8f) { editor.restyle { apply(it, Look.AUTO) } })
    if (none) add(ArcItem("None", null, "No color", swatch = Look.NONE, on = !isAuto && current == Look.NONE, weight = 0.8f) { editor.restyle { apply(it, Look.NONE) } })
    Palette.argb.forEachIndexed { i, c ->
        add(ArcItem(Palette.names[i], null, Palette.names[i], swatch = c, on = !isAuto && current == c, weight = 0.8f) { editor.restyle { apply(it, c) } })
    }
    if (!isAuto && current != Look.NONE && current != Look.AUTO && current !in Palette.argb) {
        add(ArcItem("Yours", null, "Color in use", swatch = current, on = true, weight = 0.8f))
    }
    add(ArcItem("More", null, "More colors", rainbow = true, weight = 0.8f) { hooks.anyColor(title, current, apply) })
}

private fun fillItems(editor: BoardEditor, hooks: ArcHooks, item: Item): List<ArcItem> {
    if (item.kind == ItemKind.Icon) {
        return listOf(
            ArcItem("Outline", ToolIcons.Outline, "Outline icon", on = !item.filled) { editor.setIconFilled(false) },
            ArcItem("Filled", ToolIcons.Filled, "Filled icon", on = item.filled) { editor.setIconFilled(true) },
        )
    }
    val current = if (item.hasFill) item.fillColor else Look.NONE
    return colorItems(editor, hooks, "Fill", current, none = true) { it, c ->
        when {
            c == Look.NONE -> it.asOutline()
            it.hasFill -> it.copy(fillArgb = c)
            else -> it.asFilled().copy(fillArgb = c)
        }
    }.map { if (it.swatch == Look.NONE) ArcItem("Outline", null, "Outline", swatch = Look.NONE, on = it.on, weight = 0.8f, onClick = it.onClick) else it }
}

private val THICKNESS = listOf(1f, 2f, 4f, 8f, 16f)

private fun thicknessItems(editor: BoardEditor, item: Item): List<ArcItem> = buildList {
    val line = item.kind == ItemKind.Line
    if (!outlineOnly(item)) {
        add(ArcItem("None", null, "No border", on = item.borderWidth == 0f, weight = 0.85f) { editor.restyle { it.copy(strokeArgb = Look.NONE) } })
    }
    for (w in THICKNESS) {
        val label = w.toInt().toString()
        add(
            ArcItem(label, null, "Thickness $label", on = item.borderWidth > 0f && abs(item.borderWidth - w) < 0.1f, weight = 0.85f) {
                editor.restyle {
                    if (line || it.strokeColor != Look.NONE) {
                        it.copy(strokeWidth = w)
                    } else {
                        it.copy(strokeArgb = Palette.argb[Palette.BLACK], strokeWidth = w)
                    }
                }
            },
        )
    }
}

private fun fontItems(arc: ArcState, editor: BoardEditor, hooks: ArcHooks, item: Item): List<ArcItem> {
    val name = item.fontName.ifEmpty { Look.fonts.getOrElse(item.font) { "Font" } }
    val family = if (item.fontName.isNotEmpty()) Fonts.family(item.fontName) else fontFamilyOf(item.font)
    val alignIcons = listOf(ToolIcons.AlignLeft, ToolIcons.AlignCenter, ToolIcons.AlignRight)
    return buildList {
        add(ArcItem(name, null, "Font", glyph = TextStyle(fontFamily = family), weight = 1.4f) { hooks.fonts() })
        add(ArcItem("Size", ToolIcons.Text, "Text size") { arc.go(Ring.TextSize) })
        add(ArcItem("B", null, "Bold", on = item.bold, glyph = TextStyle(fontWeight = FontWeight.Bold), weight = 0.65f) { editor.restyle { it.copy(bold = !it.bold) } })
        add(ArcItem("I", null, "Italic", on = item.italic, glyph = TextStyle(fontStyle = FontStyle.Italic), weight = 0.65f) { editor.restyle { it.copy(italic = !it.italic) } })
        add(
            ArcItem("U", null, "Underline", on = item.underline, glyph = TextStyle(textDecoration = TextDecoration.Underline), weight = 0.65f) {
                editor.restyle { it.copy(underline = !it.underline) }
            },
        )
        add(
            ArcItem(Look.alignNames[item.textAlign], alignIcons[item.textAlign], "Text alignment, ${Look.alignNames[item.textAlign].lowercase()}") {
                editor.restyle { it.copy(align = (it.textAlign + 1) % 3) }
            },
        )
        if (item.kind == ItemKind.Sticky) {
            add(ArcItem("Color", ToolIcons.Style, "Text color", swatch = item.inkColor, labeled = true) { arc.go(Ring.TextColor) })
        }
    }
}

private val TEXT_STEPS = listOf(10f, 12f, 14f, 16f, 18f, 20f, 22f, 24f, 28f, 32f, 36f, 40f, 48f, 56f, 64f, 72f, 80f, 96f, 120f, 140f, 160f)
private val TITLE_STEPS = listOf(10f, 12f, 14f, 16f, 18f, 20f, 24f, 28f, 32f, 40f, 48f, 56f, 64f, 72f)

/** Smaller, the size now, and bigger. */
private fun stepItems(what: String, value: Float, steps: List<Float>, set: (Float) -> Unit, before: () -> Float = { value }): List<ArcItem> {
    val lower = steps.lastOrNull { it < value - 0.5f }
    val higher = steps.firstOrNull { it > value + 0.5f }
    return listOf(
        ArcItem("Smaller", ToolIcons.Minus, "Smaller", enabled = lower != null) {
            val v = before()
            steps.lastOrNull { it < v - 0.5f }?.let(set)
        },
        ArcItem(Math.round(value).toString(), null, "$what ${Math.round(value)}", weight = 0.8f),
        ArcItem("Bigger", ToolIcons.Plus, "Bigger", enabled = higher != null) {
            val v = before()
            steps.firstOrNull { it > v + 0.5f }?.let(set)
        },
    )
}

private fun textSizeItems(editor: BoardEditor, hooks: ArcHooks, item: Item): List<ArcItem> {
    val sticky = item.kind == ItemKind.Sticky
    val max = if (sticky) 96f else 160f
    val shown = if (sticky && item.autoFit) hooks.stickyFont(item) else item.fontSize
    val steps = TEXT_STEPS.filter { it <= max }
    val items = stepItems(
        what = "Text size",
        value = shown,
        steps = steps,
        set = { v -> editor.restyle { it.copy(fontSize = v, autoFit = false) } },
    )
    if (!sticky) return items
    return items + ArcItem("Fit", null, "Fit to note", on = item.autoFit) {
        val fitted = hooks.stickyFont(item)
        editor.restyle { it.copy(autoFit = !it.autoFit, fontSize = fitted) }
    }
}

private fun cornerItems(editor: BoardEditor, item: Item): List<ArcItem> {
    val most = min(Defaults.MAX_CORNER, min(item.w, item.h) / 2f).coerceAtLeast(1f)
    val now = item.cornerRadius()
    val choices = listOf("None" to 0f, "Small" to 6f, "Medium" to 14f, "Large" to 28f, "Round" to most)
        .filter { (label, v) -> label == "Round" || v < most - 0.5f }
    return choices.map { (label, v) ->
        ArcItem(label, null, "$label corners", on = abs(now - v) < 0.5f, weight = 0.9f) { editor.setCorner(v) }
    }
}

private fun squareItems(editor: BoardEditor, item: Item): List<ArcItem> = listOf(
    ArcItem(
        if (item.kind == ItemKind.Box && item.shape == Shape.Circle) "Circle" else "Square",
        if (item.kind == ItemKind.Box && item.shape == Shape.Circle) ToolIcons.Circle else ToolIcons.Box,
        if (item.kind == ItemKind.Box && item.shape == Shape.Circle) "True circle" else "Make square",
        on = item.isSquare,
    ) { editor.makeSquare() },
    ArcItem("Keep shape", ToolIcons.Lock, "Lock proportions", on = item.keepShape) { editor.setKeepShape(!item.keepShape) },
)

private fun sameAngle(a: Float, b: Float): Boolean {
    val d = Math.floorMod(Math.round(a - b), 360)
    return d == 0
}

private fun endsIcon(item: Item) = when {
    item.startHead && item.endHead -> ToolIcons.EndsBoth
    item.endHead -> ToolIcons.EndsEnd
    item.startHead -> ToolIcons.EndsStart
    else -> ToolIcons.EndsNone
}

private fun routeIcon(route: Route) = when (route) {
    Route.Straight -> ToolIcons.RouteStraight
    Route.Curved -> ToolIcons.RouteCurved
    Route.Angled -> ToolIcons.RouteAngled
}

/** What a picked item is called, for the corner button and the layers list. */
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

/** The corner button's name for what's picked. */
fun pickedTitle(editor: BoardEditor): String? {
    val one = editor.selected
    val picked = editor.picked
    return when {
        one != null -> kindName(one) + if (one.locked) ", locked" else ""
        picked.size > 1 -> if (editor.pickedGroup != null) "Group of ${picked.size}" else "${picked.size} picked"
        else -> null
    }
}
