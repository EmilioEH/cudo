package com.emilioeh.cudo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.edit.Align
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.Shape

/** The three pages of the right-hand panel. */
enum class PanelTab(val title: String) { Style("Style"), Arrange("Arrange"), Align("Align") }

/** What the right-hand panel widens for while it's in use. */
sealed interface WidePanel {
    val title: String
    data object Fonts : WidePanel { override val title = "Fonts" }
    data object Icons : WidePanel { override val title = "Icons" }
    data class AnyColor(override val title: String, val initial: Long, val apply: (Item, Long) -> Item) : WidePanel
}

/** What the panel needs from the screen around it. */
class PanelHooks(
    val style: StyleHooks,
    val nameFrame: () -> Unit,
    val cutOut: (Item) -> Unit,
)

/** Width of one choice in the panel: a comfortable thumb target. */
val PANEL_CELL = 52.dp

/**
 * The right-hand panel: Style, Arrange and Align for what's picked. It's narrow, a couple of
 * choices across, and widens for the font list, the full color picker and the icon list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemPanel(
    editor: BoardEditor,
    hooks: PanelHooks,
    tab: PanelTab,
    onTab: (PanelTab) -> Unit,
    wide: WidePanel?,
    onWideDone: () -> Unit,
    columns: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxHeight(),
    ) {
        if (wide != null) {
            Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(wide.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onWideDone, modifier = Modifier.semantics { contentDescription = "Done with ${wide.title.lowercase()}" }) {
                        Text("Done")
                    }
                }
                when (wide) {
                    WidePanel.Fonts -> FontChooser(
                        current = editor.selected?.fontName.orEmpty(),
                        onPick = { name -> editor.restyle { it.copy(fontName = name) } },
                        onFailed = { name -> editor.note = "Couldn't download $name. Check your connection and try again." },
                    )
                    WidePanel.Icons -> IconChooser(onPick = { symbol ->
                        onWideDone()
                        editor.addIcon(symbol.char, symbol.name)
                    })
                    is WidePanel.AnyColor -> ColorChooser(
                        initial = if (wide.initial == Look.NONE || wide.initial == Look.AUTO) 0xFF3A8DFF else wide.initial,
                        onChange = { c -> editor.restyleLive { wide.apply(it, c) } },
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            return@Surface
        }
        Column(Modifier.fillMaxSize()) {
            // The three pages, as icons across the top.
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, start = 6.dp, end = 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                for (t in PanelTab.entries) {
                    val icon = when (t) {
                        PanelTab.Style -> ToolIcons.Style
                        PanelTab.Arrange -> ToolIcons.Arrange
                        PanelTab.Align -> ToolIcons.AlignItemsLeft
                    }
                    val on = t == tab
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (on) scheme.secondaryContainer else Color.Transparent)
                            .clickable(role = Role.Tab) { onTab(t) }
                            .semantics {
                                contentDescription = t.title
                                selected = on
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant)
                    }
                }
            }
            Text(
                tab.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 8.dp),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 8.dp, end = 8.dp, bottom = 24.dp),
            ) {
                for ((title, items) in panelSections(tab, editor, hooks)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp),
                    )
                    FlowRow(maxItemsInEachRow = columns) {
                        for (item in items) PanelCell(item, if (item.weight > 1.5f) PANEL_CELL * columns else PANEL_CELL)
                    }
                }
            }
        }
    }
}

/** The narrow panel's width for [columns] choices across. */
fun panelWidth(columns: Int): Dp = PANEL_CELL * columns + 22.dp

/** One choice in the panel: a color dot, an icon, or a short word. */
@Composable
private fun PanelCell(item: ArcItem, width: Dp) {
    val scheme = MaterialTheme.colorScheme
    val outline = LocalCanvasColors.current.chromeBorder
    val tint = when {
        item.danger -> scheme.error
        item.on -> scheme.onSecondaryContainer
        else -> scheme.onSurface
    }
    Box(
        Modifier
            .width(width)
            .height(PANEL_CELL)
            .padding(3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (item.on && item.swatch == null && !item.rainbow) scheme.secondaryContainer else Color.Transparent)
            .clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
            .semantics {
                contentDescription = item.description
                selected = item.on
            }
            .alpha(if (item.enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        val c = item.swatch
        when {
            item.rainbow || c != null -> {
                val fill = when {
                    item.rainbow -> Modifier.background(Brush.sweepGradient(PanelRainbow), CircleShape)
                    c == Look.NONE || c == Look.AUTO -> Modifier.background(scheme.surface, CircleShape)
                    else -> Modifier.background(Color(c!!), CircleShape)
                }
                Box(
                    Modifier
                        .size(34.dp)
                        .then(if (item.on) Modifier.border(2.dp, scheme.primary, CircleShape) else Modifier)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .then(fill)
                        .border(1.dp, outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (c == Look.NONE) Text("/", color = scheme.error, fontWeight = FontWeight.Bold)
                    if (c == Look.AUTO) Text("A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                }
            }
            item.icon != null -> Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            else -> BasicText(
                item.label,
                style = (item.glyph ?: TextStyle(fontWeight = FontWeight.Medium)).copy(color = tint, textAlign = TextAlign.Center),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 15.sp, stepSize = 0.5.sp),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

private val PanelRainbow = listOf(
    Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF00C7BE),
    Color(0xFF007AFF), Color(0xFFAF52DE), Color(0xFFFF3B30),
)

/** The sections of a page of the panel, each a short title and its choices. */
fun panelSections(tab: PanelTab, editor: BoardEditor, hooks: PanelHooks): List<Pair<String, List<ArcItem>>> = when (tab) {
    PanelTab.Style -> styleSections(editor, hooks)
    PanelTab.Arrange -> arrangeSections(editor)
    PanelTab.Align -> alignSections(editor)
}

/** Color dots for a second color on the item, named for what they color. */
private fun named(items: List<ArcItem>, what: String): List<ArcItem> = items.map {
    if (it.swatch == null && !it.rainbow) return@map it
    val desc = when (it.description) {
        "More colors" -> "More ${what.lowercase()} colors"
        "Automatic color" -> "Automatic ${what.lowercase()} color"
        "No color" -> "No ${what.lowercase()}"
        "Outline" -> it.description
        else -> "$what ${it.description.lowercase()}"
    }
    ArcItem(it.label, it.icon, desc, on = it.on, enabled = it.enabled, swatch = it.swatch, rainbow = it.rainbow, onClick = it.onClick)
}

private fun dashItems(editor: BoardEditor, item: Item) = Dash.entries.map { d ->
    val mark = when (d) {
        Dash.Solid -> "—"
        Dash.Dashed -> "- -"
        Dash.Dotted -> "···"
    }
    ArcItem(mark, null, "${d.name} line", on = item.dash == d) { editor.setDash(d) }
}

private fun styleSections(editor: BoardEditor, hooks: PanelHooks): List<Pair<String, List<ArcItem>>> {
    val item = editor.selected
    val picked = editor.picked
    val sh = hooks.style
    if (item == null) {
        return buildList {
            val photos = buildList {
                if (editor.canStitchPicked) add(ArcItem("Stitch", ToolIcons.Stitch, "Stitch picked photos") { editor.stitchPicked() })
                if (editor.canCollagePicked) add(ArcItem("Collage", ToolIcons.Collage, "Make a collage of picked photos") { editor.collagePicked() })
            }
            if (photos.isNotEmpty()) add("Photos" to photos)
            if (picked.size > 1) add("Color" to colorItems(editor, sh, "Color", picked.first().mainColor, none = false) { it, c -> it.withMainColor(c) })
        }
    }
    if (item.locked) return listOf("Locked" to listOf(ArcItem("Unlock", ToolIcons.Unlock, "Unlock") { editor.toggleLock() }))
    val color = colorItems(editor, sh, "Color", item.mainColor, none = false) { it, c -> it.withMainColor(c) }
    val angles = listOf(0f, 45f, 90f, 135f, 180f, 270f).map { deg ->
        val label = "${deg.toInt()}°"
        ArcItem(label, null, "Turn to $label", on = sameAngle(item.rotation, deg)) { editor.setAngle(deg) }
    }
    val border = named(colorItems(editor, sh, "Border color", item.strokeColor, none = !outlineOnly(item)) { it, c -> it.withBorderColor(c) }, "Border") +
        thicknessItems(editor, item) + dashItems(editor, item)
    val corners = if (item.hasCorners) cornerItems(editor, item) else emptyList()
    return buildList {
        when (item.kind) {
            ItemKind.Box -> {
                add("Shape" to Shape.picks.map { s -> ArcItem(s.short, shapeIcon(s), s.label, on = item.shape == s) { editor.setShape(s) } } + squareItems(editor, item))
                add("Color" to color)
                add("Fill" to named(fillItems(editor, sh, item), "Fill"))
                add("Border" to border)
                if (corners.isNotEmpty()) add("Corners" to corners)
                add("Angle" to angles)
            }
            ItemKind.Sticky -> {
                add("Color" to color)
                add("Text" to textItems(editor, sh, item))
                add(sizeSection(editor, sh, item))
                add("Border" to border)
                add("Corners" to corners)
                add("Size" to squareItems(editor, item))
                add("Angle" to angles)
            }
            ItemKind.Text -> {
                add("Color" to color)
                add("Text" to textItems(editor, sh, item))
                add(sizeSection(editor, sh, item))
                add("Angle" to angles)
            }
            ItemKind.Icon -> {
                add("Color" to color)
                add("Fill" to named(fillItems(editor, sh, item), "Fill"))
                add("Angle" to angles)
            }
            ItemKind.Photo -> {
                add(
                    "Photo" to buildList {
                        add(ArcItem("Crop", ToolIcons.Crop, "Crop photo") { editor.startCrop() })
                        add(ArcItem("Cut out", ToolIcons.CutOut, "Remove background") { hooks.cutOut(item) })
                        if (item.isStitch) add(ArcItem("Stitch", ToolIcons.Stitch, "Edit stitch") { editor.editStitch() })
                        if (item.isCollage) add(ArcItem("Collage", ToolIcons.Collage, "Edit collage") { editor.editCollage() })
                    },
                )
                add("Border" to border)
                add("Corners" to corners)
                add("Angle" to angles)
            }
            ItemKind.Frame -> {
                add(
                    "Frame" to listOf(
                        ArcItem("Name", ToolIcons.Pencil, "Name frame") { hooks.nameFrame() },
                        ArcItem("Fit", ToolIcons.FitAll, "Fit frame to what's on it") { editor.fitFrame(item.id) },
                    ),
                )
                add("Color" to color)
                add("Name color" to named(colorItems(editor, sh, "Name color", item.titleArgb, none = false, auto = item.titleArgb == Look.AUTO) { it, c -> it.copy(titleArgb = c) }, "Name"))
                add("Border" to border)
                add("Corners" to corners)
                add("Size" to squareItems(editor, item))
            }
            ItemKind.Line -> {
                add("Color" to color)
                add("Thickness" to thicknessItems(editor, item) + dashItems(editor, item))
                add(
                    "Arrow-heads" to listOf(
                        ArcItem("End", ToolIcons.EndsEnd, "Arrow at the end", on = !item.startHead && item.endHead) { editor.setHeads(false, true) },
                        ArcItem("Start", ToolIcons.EndsStart, "Arrow at the start", on = item.startHead && !item.endHead) { editor.setHeads(true, false) },
                        ArcItem("Both", ToolIcons.EndsBoth, "Arrows at both ends", on = item.startHead && item.endHead) { editor.setHeads(true, true) },
                        ArcItem("None", ToolIcons.EndsNone, "No arrows", on = !item.startHead && !item.endHead) { editor.setHeads(false, false) },
                    ),
                )
                add(
                    "Line type" to listOf(
                        ArcItem("Straight", ToolIcons.RouteStraight, "Straight", on = item.route == com.emilioeh.cudo.model.Route.Straight) { editor.setRoute(com.emilioeh.cudo.model.Route.Straight) },
                        ArcItem("Curved", ToolIcons.RouteCurved, "Curved", on = item.route == com.emilioeh.cudo.model.Route.Curved) { editor.setRoute(com.emilioeh.cudo.model.Route.Curved) },
                        ArcItem("Angled", ToolIcons.RouteAngled, "Angled", on = item.route == com.emilioeh.cudo.model.Route.Angled) { editor.setRoute(com.emilioeh.cudo.model.Route.Angled) },
                    ),
                )
            }
        }
    }
}

/** Smaller and bigger in one row, with the size itself in the section's title so the row fits. */
private fun sizeSection(editor: BoardEditor, hooks: StyleHooks, item: Item): Pair<String, List<ArcItem>> {
    val all = textSizeItems(editor, hooks, item)
    val value = all.firstOrNull { it.description.startsWith("Text size ") }
    return "Size ${value?.label ?: ""}".trim() to all.filter { it !== value }
}

/** Font, size, bold, italic, underline and alignment, and for a note its text color. */
private fun textItems(editor: BoardEditor, hooks: StyleHooks, item: Item): List<ArcItem> {
    val name = item.fontName.ifEmpty { Look.fonts.getOrElse(item.font) { "Font" } }
    val family = if (item.fontName.isNotEmpty()) Fonts.family(item.fontName) else fontFamilyOf(item.font)
    val alignIcons = listOf(ToolIcons.AlignLeft, ToolIcons.AlignCenter, ToolIcons.AlignRight)
    return buildList {
        add(ArcItem("Edit", ToolIcons.Pencil, "Edit text") { editor.startEditing(item.id) })
        // The font's name in its own font, across the panel; it opens the full list.
        add(ArcItem(name, null, "Font", glyph = TextStyle(fontFamily = family), weight = 2f) { hooks.fonts() })
        add(ArcItem("B", null, "Bold", on = item.bold, glyph = TextStyle(fontWeight = FontWeight.Bold)) { editor.restyle { it.copy(bold = !it.bold) } })
        add(ArcItem("I", null, "Italic", on = item.italic, glyph = TextStyle(fontStyle = FontStyle.Italic)) { editor.restyle { it.copy(italic = !it.italic) } })
        add(ArcItem("U", null, "Underline", on = item.underline, glyph = TextStyle(textDecoration = TextDecoration.Underline)) { editor.restyle { it.copy(underline = !it.underline) } })
        add(
            ArcItem(Look.alignNames[item.textAlign], alignIcons[item.textAlign], "Text alignment, ${Look.alignNames[item.textAlign].lowercase()}") {
                editor.restyle { it.copy(align = (it.textAlign + 1) % 3) }
            },
        )
        if (item.kind == ItemKind.Sticky) {
            addAll(named(colorItems(editor, hooks, "Text color", item.inkColor, none = false, auto = item.textArgb == Look.AUTO) { it, c -> it.copy(textArgb = c) }, "Text"))
        }
    }
}

private fun arrangeSections(editor: BoardEditor): List<Pair<String, List<ArcItem>>> {
    val picked = editor.picked
    if (picked.isEmpty()) return emptyList()
    val forward = editor.canBringForward
    val backward = editor.canSendBackward
    return buildList {
        add(
            "Order" to listOf(
                ArcItem("To front", ToolIcons.ToFront, "Bring to front", enabled = forward) { editor.bringToFront() },
                ArcItem("Forward", ToolIcons.Forward, "Bring forward", enabled = forward) { editor.bringForward() },
                ArcItem("Backward", ToolIcons.Backward, "Send backward", enabled = backward) { editor.sendBackward() },
                ArcItem("To back", ToolIcons.ToBack, "Send to back", enabled = backward) { editor.sendToBack() },
            ),
        )
        if (picked.size > 1) {
            add(
                "Group" to listOf(
                    if (editor.canUngroup) {
                        ArcItem("Ungroup", ToolIcons.Ungroup, "Ungroup picked items") { editor.ungroup() }
                    } else {
                        ArcItem("Group", ToolIcons.Group, "Group picked items", enabled = editor.canGroup) { editor.group() }
                    },
                ),
            )
        }
    }
}

private fun alignSections(editor: BoardEditor): List<Pair<String, List<ArcItem>>> {
    val n = editor.picked.size
    if (n < 2) return listOf("Pick two or more" to emptyList())
    val three = n >= 3
    return listOf(
        "Line up" to listOf(
            ArcItem("Left", ToolIcons.AlignItemsLeft, "Align left") { editor.align(Align.Left) },
            ArcItem("Center", ToolIcons.AlignItemsCenter, "Align centers") { editor.align(Align.Center) },
            ArcItem("Right", ToolIcons.AlignItemsRight, "Align right") { editor.align(Align.Right) },
            ArcItem("Top", ToolIcons.AlignItemsTop, "Align top") { editor.align(Align.Top) },
            ArcItem("Middle", ToolIcons.AlignItemsMiddle, "Align middles") { editor.align(Align.Middle) },
            ArcItem("Bottom", ToolIcons.AlignItemsBottom, "Align bottom") { editor.align(Align.Bottom) },
        ),
        "Space evenly" to listOf(
            ArcItem("Across", ToolIcons.SpaceAcross, "Space evenly across", enabled = three) { editor.spaceEvenly(across = true) },
            ArcItem("Down", ToolIcons.SpaceDown, "Space evenly down", enabled = three) { editor.spaceEvenly(across = false) },
        ),
    )
}
