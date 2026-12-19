package com.emilioeh.cudo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.delay
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.edit.Align
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.Shape
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What the right-hand panel goes one level deeper for. */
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

/** One cell of the panel: a comfortable thumb target. */
val PANEL_CELL = 60.dp

/** The panel's width for [columns] cells across. */
fun panelWidth(columns: Int): Dp = PANEL_CELL * columns + 22.dp

/** A thing about the picked item that the panel shows and changes. */
sealed interface Prop {
    /** How many cells across it takes on the cover screen, and on the open screen. */
    val span: Int get() = 1
}

/** A number, typed in or nudged by dragging sideways on it. */
class NumberProp(
    val mark: String?,
    val icon: ImageVector?,
    val name: String,
    val value: Float,
    val suffix: String = "",
    val low: Float = 0f,
    val high: Float = 10_000f,
    /** Board units per dragged dp. */
    val perDp: Float = 1f,
    val apply: (Item, Float) -> Item,
) : Prop

/** A choice that acts at once, like bold, an alignment or a layer move. */
class ChoiceProp(val item: ArcItem) : Prop

/** A color, shown as its dot; a tap brings a small pop-up of colors by the row. */
class ColorProp(val name: String, val current: Long, val choices: List<ArcItem>) : Prop

/** A value that opens a page one level deeper, like the font list. */
class DrillProp(val name: String, val text: String, val style: TextStyle?, val icon: ImageVector?, val onClick: () -> Unit) : Prop {
    override val span get() = 99
}

/** A section of the panel: its short name (shown on the open screen) and what's in it. */
class PropSection(val title: String, val props: List<Prop>)

/**
 * The right-hand panel, like a design app's sidebar: one list of what the picked item looks
 * like now, in sections, and every value changes where it shows. Numbers, switches and short
 * choices change in the row; colors in a small pop-up by the row; long lists one level deeper.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemPanel(
    editor: BoardEditor,
    hooks: PanelHooks,
    wide: WidePanel?,
    onWideDone: () -> Unit,
    columns: Int,
    openScreen: Boolean,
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
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onWideDone) {
                        Icon(ToolIcons.BackArrow, contentDescription = if (wide == WidePanel.Icons) "Close icons" else "Back to the item")
                    }
                    Text(wide.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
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
        val item = editor.selected
        Column(Modifier.fillMaxSize()) {
            // What's picked, as its icon (and its name, where there's room).
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (item != null) layerIcon(item) else ToolIcons.SelectMore,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = scheme.onSurface,
                )
                if (openScreen) {
                    Text(
                        pickedTitle(editor) ?: "",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
            // A line under the heading, and a soft fade where rows scroll out of sight, so a row
            // half under the heading or the bottom edge reads as scrolled, not cut off.
            val scroll = rememberScrollState()
            val bg = scheme.surfaceContainerLow
            HorizontalDivider(color = if (scroll.value > 0) scheme.outlineVariant else Color.Transparent)
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .drawWithContent {
                        drawContent()
                        val fade = 28.dp.toPx()
                        if (scroll.value > 0) {
                            drawRect(Brush.verticalGradient(listOf(bg, Color.Transparent), 0f, fade), size = Size(size.width, fade))
                        }
                        if (scroll.canScrollForward) {
                            drawRect(
                                Brush.verticalGradient(listOf(Color.Transparent, bg), size.height - fade, size.height),
                                topLeft = Offset(0f, size.height - fade),
                                size = Size(size.width, fade),
                            )
                        }
                    }
                    .verticalScroll(scroll)
                    .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 24.dp),
            ) {
                propSections(editor, hooks).forEachIndexed { i, section ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 6.dp, vertical = 6.dp), color = scheme.outlineVariant)
                    if (openScreen && section.title.isNotEmpty()) {
                        Text(
                            section.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 2.dp),
                        )
                    }
                    FlowRow(maxItemsInEachRow = columns) {
                        for (prop in section.props) {
                            val cells = when (prop) {
                                is NumberProp, is ColorProp -> if (openScreen) 2 else 1
                                else -> min(prop.span, columns)
                            }
                            val w = PANEL_CELL * cells
                            when (prop) {
                                is NumberProp -> NumberCell(editor, prop, w, openScreen)
                                is ChoiceProp -> ChoiceCell(prop.item, w)
                                is ColorProp -> ColorCell(prop, w, openScreen)
                                is DrillProp -> DrillCell(prop, w)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A number: tap to type it, or drag sideways on it to nudge it. */
@Composable
private fun NumberCell(editor: BoardEditor, prop: NumberProp, width: Dp, labeled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    var editing by remember(prop.name) { mutableStateOf(false) }
    val seen = remember { BringIntoViewRequester() }
    val latest by rememberUpdatedState(prop)
    val shown = prop.value.roundToInt().toString() + prop.suffix
    Box(
        Modifier
            .width(width)
            .height(PANEL_CELL)
            .bringIntoViewRequester(seen)
            .padding(3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (editing) scheme.secondaryContainer else scheme.surfaceContainerHigh)
            .semantics(mergeDescendants = !editing) {
                contentDescription = "${prop.name} $shown"
                role = Role.Button
            }
            .pointerInput(prop.name) { detectTapGestures { editing = true } }
            .pointerInput(prop.name) {
                var start = 0f
                var moved = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        start = latest.value
                        moved = 0f
                    },
                    onDragEnd = { editor.restyleDone() },
                    onDragCancel = { editor.restyleDone() },
                ) { change, dx ->
                    change.consume()
                    moved += dx / density
                    val v = (start + moved * latest.perDp).coerceIn(latest.low, latest.high).roundToInt().toFloat()
                    editor.restyleLive { latest.apply(it, v) }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                prop.icon != null -> Icon(prop.icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
                prop.mark != null && !labeled -> Text(prop.mark, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
            if (labeled) {
                Text(
                    prop.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 4.dp).weight(1f),
                )
            }
            if (editing) {
                val focus = remember { FocusRequester() }
                var text by remember { mutableStateOf(TextFieldValue(prop.value.roundToInt().toString(), TextRange(0, 99))) }
                fun done() {
                    text.text.trim().toFloatOrNull()?.let { v ->
                        val clamped = v.coerceIn(prop.low, prop.high)
                        editor.restyle { prop.apply(it, clamped) }
                    }
                    editing = false
                }
                BasicTextField(
                    text,
                    onValueChange = { text = it.copy(text = it.text.filter { c -> c.isDigit() || c == '.' || c == '-' }.take(6)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = scheme.onSecondaryContainer, textAlign = TextAlign.End),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { done() }),
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .width(if (labeled) 44.dp else 34.dp)
                        .focusRequester(focus)
                        .semantics { contentDescription = "Type ${prop.name.lowercase()}" },
                )
                LaunchedEffect(Unit) { focus.requestFocus() }
                val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
                LaunchedEffect(keyboard) {
                    delay(60)
                    seen.bringIntoView()
                }
            } else {
                BasicText(
                    shown,
                    style = MaterialTheme.typography.labelLarge.copy(color = scheme.onSurface, textAlign = TextAlign.End),
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp, stepSize = 0.5.sp),
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/** A choice that acts at once: an icon, a short word, or a color dot. */
@Composable
private fun ChoiceCell(item: ArcItem, width: Dp) {
    val scheme = MaterialTheme.colorScheme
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (item.on && item.swatch == null && !item.rainbow) scheme.secondaryContainer else Color.Transparent)
            .clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
            .semantics {
                contentDescription = item.description
                selected = item.on
            }
            .alpha(if (item.enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        when {
            item.swatch != null || item.rainbow -> Dot(item.swatch, item.rainbow, item.on, 34.dp)
            item.icon != null -> Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            else -> BasicText(
                item.label,
                style = (item.glyph ?: TextStyle(fontWeight = FontWeight.Medium)).copy(color = tint, textAlign = TextAlign.Center),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/** A color: its dot, and a small pop-up of colors by the row when tapped. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorCell(prop: ColorProp, width: Dp, labeled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .width(width)
                .height(PANEL_CELL)
                .padding(3.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (open) scheme.secondaryContainer else Color.Transparent)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = prop.name },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (labeled) Arrangement.Start else Arrangement.Center,
        ) {
            Dot(prop.current, false, false, 30.dp, Modifier.padding(start = if (labeled) 8.dp else 0.dp))
            if (labeled) {
                Text(
                    prop.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(16.dp)) {
            FlowRow(maxItemsInEachRow = 3, modifier = Modifier.padding(horizontal = 6.dp)) {
                for (choice in prop.choices) {
                    ChoiceCell(
                        ArcItem(choice.label, choice.icon, choice.description, on = choice.on, swatch = choice.swatch, rainbow = choice.rainbow) {
                            open = false
                            choice.onClick()
                        },
                        56.dp,
                    )
                }
            }
        }
    }
}

/** A value that opens a page one level deeper, like the font list. */
@Composable
private fun DrillCell(prop: DrillProp, width: Dp) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .width(width)
            .height(PANEL_CELL)
            .padding(3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = prop.onClick)
            .semantics { contentDescription = prop.name }
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (prop.icon != null) Icon(prop.icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
        BasicText(
            prop.text,
            style = (prop.style ?: TextStyle()).copy(color = scheme.onSurface, fontSize = 15.sp),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 15.sp, stepSize = 0.5.sp),
            modifier = Modifier.weight(1f).padding(start = if (prop.icon != null) 8.dp else 0.dp),
        )
        Icon(ToolIcons.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
    }
}

@Composable
private fun Dot(c: Long?, rainbow: Boolean, on: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val outline = LocalCanvasColors.current.chromeBorder
    val fill = when {
        rainbow -> Modifier.background(Brush.sweepGradient(PanelRainbow), CircleShape)
        c == null || c == Look.NONE || c == Look.AUTO -> Modifier.background(scheme.surface, CircleShape)
        else -> Modifier.background(Color(c), CircleShape)
    }
    Box(
        modifier
            .size(size)
            .then(if (on) Modifier.border(2.dp, scheme.primary, CircleShape) else Modifier)
            .padding(if (on) 4.dp else 1.dp)
            .clip(CircleShape)
            .then(fill)
            .border(1.dp, outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (c == Look.NONE) Text("/", color = scheme.error, fontWeight = FontWeight.Bold)
        if (c == Look.AUTO) Text("A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
    }
}

private val PanelRainbow = listOf(
    Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF00C7BE),
    Color(0xFF007AFF), Color(0xFFAF52DE), Color(0xFFFF3B30),
)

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

/** Moves the item so its left or top edge sits at [v], or sizes it, keeping its shape where it's held. */
private fun Item.withLeft(v: Float) = copy(x = v + w / 2f)
private fun Item.withTop(v: Float) = copy(y = v + h / 2f)
private fun Item.withWidth(v: Float): Item {
    val nw = max(Defaults.MIN_ITEM, v)
    val nh = if (keepShape && w > 0f) h * nw / w else h
    return copy(x = x - w / 2f + nw / 2f, y = y - h / 2f + nh / 2f, w = nw, h = nh)
}
private fun Item.withHeight(v: Float): Item {
    val nh = max(Defaults.MIN_ITEM, v)
    val nw = if (keepShape && h > 0f) w * nh / h else w
    return copy(x = x - w / 2f + nw / 2f, y = y - h / 2f + nh / 2f, w = nw, h = nh)
}

private fun dashChoices(editor: BoardEditor, item: Item) = Dash.entries.map { d ->
    val mark = when (d) {
        Dash.Solid -> "—"
        Dash.Dashed -> "- -"
        Dash.Dotted -> "···"
    }
    ChoiceProp(ArcItem(mark, null, "${d.name} line", on = item.dash == d) { editor.setDash(d) })
}

/** The sections for what's picked, in the order a design app's sidebar uses. */
fun propSections(editor: BoardEditor, hooks: PanelHooks): List<PropSection> {
    val item = editor.selected
    val picked = editor.picked
    val sh = hooks.style
    val sections = mutableListOf<PropSection>()

    // Align, when there's more than one thing to line up.
    if (picked.size > 1) {
        val three = picked.size >= 3
        sections += PropSection(
            "Align",
            listOf(
                ArcItem("Left", ToolIcons.AlignItemsLeft, "Align left") { editor.align(Align.Left) },
                ArcItem("Center", ToolIcons.AlignItemsCenter, "Align centers") { editor.align(Align.Center) },
                ArcItem("Right", ToolIcons.AlignItemsRight, "Align right") { editor.align(Align.Right) },
                ArcItem("Top", ToolIcons.AlignItemsTop, "Align top") { editor.align(Align.Top) },
                ArcItem("Middle", ToolIcons.AlignItemsMiddle, "Align middles") { editor.align(Align.Middle) },
                ArcItem("Bottom", ToolIcons.AlignItemsBottom, "Align bottom") { editor.align(Align.Bottom) },
                ArcItem("Across", ToolIcons.SpaceAcross, "Space evenly across", enabled = three) { editor.spaceEvenly(across = true) },
                ArcItem("Down", ToolIcons.SpaceDown, "Space evenly down", enabled = three) { editor.spaceEvenly(across = false) },
            ).map(::ChoiceProp),
        )
    }

    if (item != null && item.locked) {
        sections += PropSection("Locked", listOf(ChoiceProp(ArcItem("Unlock", ToolIcons.Unlock, "Unlock") { editor.toggleLock() })))
        return sections
    }

    // Position and size.
    if (item != null && !item.isLine) {
        sections += PropSection(
            "Position and size",
            buildList {
                add(NumberProp("X", null, "Left", item.x - item.w / 2f, low = -100_000f, high = 100_000f) { it, v -> it.withLeft(v) })
                add(NumberProp("Y", null, "Top", item.y - item.h / 2f, low = -100_000f, high = 100_000f) { it, v -> it.withTop(v) })
                add(NumberProp("W", null, "Width", item.w, low = Defaults.MIN_ITEM) { it, v -> it.withWidth(v) })
                if (item.kind != ItemKind.Text) add(NumberProp("H", null, "Height", item.h, low = Defaults.MIN_ITEM) { it, v -> it.withHeight(v) })
                if (item.kind.turns) {
                    add(NumberProp(null, ToolIcons.Turn, "Angle", ((item.rotation % 360f) + 360f) % 360f, "°", 0f, 359f) { it, v -> it.copy(rotation = v) })
                }
                if (item.kind != ItemKind.Text && item.kind != ItemKind.Photo) {
                    add(ChoiceProp(ArcItem("Keep shape", ToolIcons.Lock, "Lock proportions", on = item.keepShape) { editor.setKeepShape(!item.keepShape) }))
                }
            },
        )
    }

    // Layer order, and grouping.
    if (picked.isNotEmpty()) {
        val forward = editor.canBringForward
        val backward = editor.canSendBackward
        sections += PropSection(
            "Layer",
            buildList {
                add(ArcItem("To front", ToolIcons.ToFront, "Bring to front", enabled = forward) { editor.bringToFront() })
                add(ArcItem("Forward", ToolIcons.Forward, "Bring forward", enabled = forward) { editor.bringForward() })
                add(ArcItem("Backward", ToolIcons.Backward, "Send backward", enabled = backward) { editor.sendBackward() })
                add(ArcItem("To back", ToolIcons.ToBack, "Send to back", enabled = backward) { editor.sendToBack() })
                if (picked.size > 1) {
                    if (editor.canUngroup) {
                        add(ArcItem("Ungroup", ToolIcons.Ungroup, "Ungroup picked items") { editor.ungroup() })
                    } else {
                        add(ArcItem("Group", ToolIcons.Group, "Group picked items", enabled = editor.canGroup) { editor.group() })
                    }
                }
            }.map(::ChoiceProp),
        )
    }

    if (item == null) {
        val photos = buildList {
            if (editor.canStitchPicked) add(ArcItem("Stitch", ToolIcons.Stitch, "Stitch picked photos") { editor.stitchPicked() })
            if (editor.canCollagePicked) add(ArcItem("Collage", ToolIcons.Collage, "Make a collage of picked photos") { editor.collagePicked() })
        }
        if (photos.isNotEmpty()) sections += PropSection("Photos", photos.map(::ChoiceProp))
        return sections
    }

    // Corners.
    if (item.hasCorners && item.kind != ItemKind.Text) {
        val most = min(Defaults.MAX_CORNER, min(item.w, item.h) / 2f)
        sections += PropSection(
            "Corners",
            listOf(NumberProp(null, ToolIcons.Corners, "Corners", item.cornerRadius(), low = 0f, high = most) { it, v -> it.copy(corner = v) }),
        )
    }

    // Fill: the item's own color.
    fun colorOf(name: String, current: Long, choices: List<ArcItem>) = ColorProp(name, current, choices)
    when (item.kind) {
        ItemKind.Box -> sections += PropSection(
            "Fill",
            listOf(colorOf("Fill", if (item.hasFill) item.fillColor else Look.NONE, named(fillItems(editor, sh, item), "Fill"))),
        )
        ItemKind.Icon -> sections += PropSection(
            "Fill",
            listOf(colorOf("Color", item.mainColor, colorItems(editor, sh, "Color", item.mainColor, none = false) { it, c -> it.withMainColor(c) })) +
                fillItems(editor, sh, item).map(::ChoiceProp),
        )
        ItemKind.Photo -> Unit
        else -> sections += PropSection(
            if (item.kind == ItemKind.Text || item.kind == ItemKind.Line) "Color" else "Fill",
            listOf(colorOf("Color", item.mainColor, colorItems(editor, sh, "Color", item.mainColor, none = false) { it, c -> it.withMainColor(c) })),
        )
    }

    // Border, or the line itself.
    if (item.kind == ItemKind.Line) {
        sections += PropSection(
            "Line",
            listOf<Prop>(NumberProp(null, ToolIcons.Line, "Thickness", item.borderWidth, low = 1f, high = Defaults.MAX_BORDER, perDp = 0.2f) { it, v -> it.copy(strokeWidth = v) }) +
                dashChoices(editor, item),
        )
        sections += PropSection(
            "Arrow-heads",
            listOf(
                ArcItem("End", ToolIcons.EndsEnd, "Arrow at the end", on = !item.startHead && item.endHead) { editor.setHeads(false, true) },
                ArcItem("Start", ToolIcons.EndsStart, "Arrow at the start", on = item.startHead && !item.endHead) { editor.setHeads(true, false) },
                ArcItem("Both", ToolIcons.EndsBoth, "Arrows at both ends", on = item.startHead && item.endHead) { editor.setHeads(true, true) },
                ArcItem("None", ToolIcons.EndsNone, "No arrows", on = !item.startHead && !item.endHead) { editor.setHeads(false, false) },
            ).map(::ChoiceProp),
        )
        sections += PropSection(
            "Line type",
            listOf(
                ArcItem("Straight", ToolIcons.RouteStraight, "Straight", on = item.route == Route.Straight) { editor.setRoute(Route.Straight) },
                ArcItem("Curved", ToolIcons.RouteCurved, "Curved", on = item.route == Route.Curved) { editor.setRoute(Route.Curved) },
                ArcItem("Angled", ToolIcons.RouteAngled, "Angled", on = item.route == Route.Angled) { editor.setRoute(Route.Angled) },
            ).map(::ChoiceProp),
        )
    } else if (item.kind != ItemKind.Text && item.kind != ItemKind.Icon) {
        sections += PropSection(
            "Border",
            listOf<Prop>(
                colorOf(
                    "Border color",
                    item.strokeColor,
                    named(colorItems(editor, sh, "Border color", item.strokeColor, none = !outlineOnly(item)) { it, c -> it.withBorderColor(c) }, "Border"),
                ),
                NumberProp(null, ToolIcons.Outline, "Border", item.borderWidth, low = 0f, high = Defaults.MAX_BORDER, perDp = 0.2f) { it, v ->
                    when {
                        v <= 0f && !outlineOnly(it) -> it.copy(strokeArgb = Look.NONE)
                        it.strokeColor == Look.NONE -> it.copy(strokeArgb = Palette.argb[Palette.BLACK], strokeWidth = max(1f, v))
                        else -> it.copy(strokeWidth = max(1f, v))
                    }
                },
            ) + dashChoices(editor, item),
        )
    }

    // Text.
    if (item.kind == ItemKind.Sticky || item.kind == ItemKind.Text) {
        val fontName = item.fontName.ifEmpty { Look.fonts.getOrElse(item.font) { "Font" } }
        val family = if (item.fontName.isNotEmpty()) Fonts.family(item.fontName) else fontFamilyOf(item.font)
        val sticky = item.kind == ItemKind.Sticky
        val size = if (sticky && item.autoFit) sh.stickyFont(item) else item.fontSize
        val alignIcons = listOf(ToolIcons.AlignLeft, ToolIcons.AlignCenter, ToolIcons.AlignRight)
        sections += PropSection(
            "Text",
            buildList {
                add(DrillProp("Font", fontName, TextStyle(fontFamily = family), null) { sh.fonts() })
                add(NumberProp(null, ToolIcons.Text, "Text size", size, low = 6f, high = if (sticky) 96f else 160f, perDp = 0.25f) { it, v -> it.copy(fontSize = v, autoFit = false) })
                if (sticky) add(ChoiceProp(ArcItem("Fit", null, "Fit to note", on = item.autoFit) { editor.restyle { it.copy(autoFit = !it.autoFit, fontSize = sh.stickyFont(it)) } }))
                add(ChoiceProp(ArcItem("B", null, "Bold", on = item.bold, glyph = TextStyle(fontWeight = FontWeight.Bold)) { editor.restyle { it.copy(bold = !it.bold) } }))
                add(ChoiceProp(ArcItem("I", null, "Italic", on = item.italic, glyph = TextStyle(fontStyle = FontStyle.Italic)) { editor.restyle { it.copy(italic = !it.italic) } }))
                add(ChoiceProp(ArcItem("U", null, "Underline", on = item.underline, glyph = TextStyle(textDecoration = TextDecoration.Underline)) { editor.restyle { it.copy(underline = !it.underline) } }))
                for (a in 0..2) {
                    add(ChoiceProp(ArcItem(Look.alignNames[a], alignIcons[a], "Text ${Look.alignNames[a].lowercase()}", on = item.textAlign == a) { editor.restyle { it.copy(align = a) } }))
                }
                if (sticky) {
                    add(
                        colorOf(
                            "Text color",
                            item.inkColor,
                            named(colorItems(editor, sh, "Text color", item.inkColor, none = false, auto = item.textArgb == Look.AUTO) { it, c -> it.copy(textArgb = c) }, "Text"),
                        ),
                    )
                }
                add(ChoiceProp(ArcItem("Edit", ToolIcons.Pencil, "Edit text") { editor.startEditing(item.id) }))
            },
        )
    }

    // What's special to this kind of item.
    when (item.kind) {
        ItemKind.Box -> sections += PropSection(
            "Shape",
            Shape.picks.map { s -> ChoiceProp(ArcItem(s.short, shapeIcon(s), s.label, on = item.shape == s) { editor.setShape(s) }) },
        )
        ItemKind.Photo -> sections += PropSection(
            "Photo",
            buildList {
                add(ArcItem("Crop", ToolIcons.Crop, "Crop photo") { editor.startCrop() })
                add(ArcItem("Cut out", ToolIcons.CutOut, "Remove background") { hooks.cutOut(item) })
                if (item.isStitch) add(ArcItem("Stitch", ToolIcons.Stitch, "Edit stitch") { editor.editStitch() })
                if (item.isCollage) add(ArcItem("Collage", ToolIcons.Collage, "Edit collage") { editor.editCollage() })
            }.map(::ChoiceProp),
        )
        ItemKind.Frame -> sections += PropSection(
            "Frame",
            listOf(
                DrillProp("Name frame", item.frameTitle(), null, ToolIcons.Pencil) { hooks.nameFrame() },
                colorOf(
                    "Name color",
                    if (item.titleArgb == Look.AUTO) Look.AUTO else item.titleArgb,
                    named(colorItems(editor, sh, "Name color", item.titleArgb, none = false, auto = item.titleArgb == Look.AUTO) { it, c -> it.copy(titleArgb = c) }, "Name"),
                ),
                ChoiceProp(ArcItem("Fit", ToolIcons.FitAll, "Fit frame to what's on it") { editor.fitFrame(item.id) }),
            ),
        )
        else -> Unit
    }
    return sections
}
