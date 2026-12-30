package com.emilioeh.cudo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.semantics.stateDescription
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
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
import com.emilioeh.cudo.model.Tidy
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

/** The smallest a thumb target in the panel gets. */
val PANEL_TAP = 48.dp

/** The panel's width: narrow on the cover screen, wider on the open screen, where rows carry words. */
fun panelWidth(openScreen: Boolean): Dp = if (openScreen) 320.dp else 216.dp

/** A number in the panel: − and + beside it, and a tap on it to type it. */
class NumberProp(
    val mark: String?,
    val icon: ImageVector?,
    val name: String,
    /** Null when the picked items differ. */
    val value: Float?,
    val suffix: String = "",
    val low: Float = 0f,
    val high: Float = 10_000f,
    /** How far one tap of − or + moves it. */
    val step: Float = 1f,
    /** Dimmed and out of reach until it has something to change. */
    val enabled: Boolean = true,
    /** For a number that isn't kept on the items, like the space arranging leaves: where a new value goes. */
    val set: ((Float) -> Unit)? = null,
    val apply: (Item, Float) -> Item = { it, _ -> it },
)

/** A color, shown as its swatch; a tap brings a small pop-up of colors by the row. */
class ColorProp(
    val name: String,
    val current: Long?,
    val choices: List<ArcItem>,
    /** How a color from the eyedropper goes on the item. */
    val apply: ((Item, Long) -> Item)? = null,
)

/** A value that opens a page one level deeper, like the font list. */
class DrillProp(
    val name: String,
    val text: String,
    val style: TextStyle?,
    val icon: ImageVector?,
    /** In a small panel from the rail: the font list opens right in the panel. */
    val fonts: Boolean = false,
    /** In a small panel from the rail: the name is typed right in the panel. */
    val rename: ((String) -> Unit)? = null,
    /** A frame's id, to offer name ideas while its name is typed. */
    val ideasFor: String? = null,
    val onClick: () -> Unit,
)

/** One row of a section. */
sealed interface PanelRow

/** A number with − and +, and on the open screen a button in the third column (like the lock). */
class NumberRow(val number: NumberProp, val side: ArcItem? = null) : PanelRow

/** Joined strips of choices, like align or B I U; strips share a row when they fit. */
class StripRow(val strips: List<List<ArcItem>>) : PanelRow

/** One-tap values for the number above, like S M L XL. */
class PresetRow(val presets: List<ArcItem>) : PanelRow

/** Square buttons with a picture over a word, three to a line. [lead] marks a first one that acts rather than stays lit. */
class TileRow(val tiles: List<ArcItem>, val lead: Boolean = false) : PanelRow

/** A thin line between two parts of one section. */
data object LineRow : PanelRow

class ColorRow(val color: ColorProp) : PanelRow
class DrillRow(val drill: DrillProp) : PanelRow

/** A switch or an action across the row, with its icon and words. */
class ButtonRow(val item: ArcItem) : PanelRow

/** An on/off switch with its name and a line on what it does, like a frame's Clip content. */
class SwitchRow(val label: String, val help: String, val on: Boolean, val onToggle: () -> Unit) : PanelRow

/** A section: its title, the buttons at its right end (like + and −), and its rows. */
class PropSection(
    val title: String,
    val rows: List<PanelRow>,
    val actions: List<ArcItem> = emptyList(),
    /** What the section holds, in one short line, shown when it's folded. */
    val summary: String? = null,
    /** A color to show beside the summary, like the fill. */
    val swatch: Long? = null,
)

/** The sections that start folded: on the cover screen, where you mostly drag to place things. */
private val COVER_FOLDED = setOf("Position", "Layout")

/** The top row: what's picked, the kinds it can switch to, and actions on the whole pick. */
class PanelHeader(val icon: ImageVector, val title: String, val kinds: List<ArcItem>, val actions: List<ArcItem>)

/**
 * The right-hand panel, laid out like Figma's right sidebar: a pinned top row, then sections in
 * Figma's order (position, layout, appearance, fill, border, text), each with a title and its
 * buttons at the right end. Rows sit on a grid built for a thumb: numbers have − and +,
 * common values are one tap, choices are joined strips, colors are swatches with a pop-up.
 */
@Composable
fun ItemPanel(
    editor: BoardEditor,
    hooks: PanelHooks,
    wide: WidePanel?,
    onWideDone: () -> Unit,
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
        val header = panelHeader(editor)
        val sections = propSections(editor, hooks, compact = !openScreen)
        // Folded sections, by title, for this screen; kept between items and between visits.
        val context = LocalContext.current
        val prefs = remember { context.getSharedPreferences("cudo_prefs", android.content.Context.MODE_PRIVATE) }
        val foldKey = if (openScreen) "panel_folded_inner" else "panel_folded_cover"
        var folded by remember(foldKey) {
            mutableStateOf(prefs.getStringSet(foldKey, null)?.toSet() ?: if (openScreen) emptySet() else COVER_FOLDED)
        }
        fun toggle(title: String) {
            folded = if (title in folded) folded - title else folded + title
            prefs.edit().putStringSet(foldKey, folded).apply()
        }
        // Enter on the keyboard moves to the next number down the panel.
        val numbers = sections.filter { it.title !in folded }.flatMap { s -> s.rows.filterIsInstance<NumberRow>().map { it.number.name } }
        var editing by remember { mutableStateOf<String?>(null) }
        Column(Modifier.fillMaxSize()) {
            HeaderRow(header, openScreen)
            // Rows scroll under a clean line below the top row; only the bottom edge fades, to show
            // there's more below.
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
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sections.forEachIndexed { i, section ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), color = scheme.outlineVariant)
                    val isFolded = section.title in folded
                    SectionTitle(section, isFolded) { toggle(section.title) }
                    if (!isFolded) SectionBody(editor, section, openScreen, numbers, editing, { editing = it })
                }
            }
        }
    }
}

/** A section's rows, as the full panel and a focused panel from the rail both show them. */
@Composable
internal fun SectionBody(
    editor: BoardEditor,
    section: PropSection,
    openScreen: Boolean,
    numbers: List<String>,
    editing: String?,
    setEditing: (String?) -> Unit,
    /** A small panel from the rail: everything opens right in the panel, never a pop-up over the board. */
    inline: Boolean = false,
    /** Motion for each row, by its place in the section (the rail's panels bring rows in one by one). */
    rowMod: ((Int) -> Modifier)? = null,
) {
    for ((index, row) in section.rows.withIndex()) {
        if (rowMod != null) {
            Column(rowMod(index), verticalArrangement = Arrangement.spacedBy(6.dp)) { SectionRow(editor, section, row, openScreen, numbers, editing, setEditing, inline) }
        } else {
            SectionRow(editor, section, row, openScreen, numbers, editing, setEditing, inline)
        }
    }
}

@Composable
private fun SectionRow(
    editor: BoardEditor,
    section: PropSection,
    row: PanelRow,
    openScreen: Boolean,
    numbers: List<String>,
    editing: String?,
    setEditing: (String?) -> Unit,
    inline: Boolean,
) {
    run {
        when (row) {
            is NumberRow -> {
                val name = row.number.name
                NumberRowView(
                    editor, row, openScreen,
                    editing = editing == name,
                    onEdit = { setEditing(name) },
                    onDone = { next ->
                        val at = numbers.indexOf(name)
                        setEditing(if (next && at >= 0 && at + 1 < numbers.size) numbers[at + 1] else null)
                    },
                )
                // On the cover screen there's no third column: its button gets a row.
                if (!openScreen && row.side != null) ButtonRowView(row.side)
            }
            is StripRow -> StripRowView(row, if (openScreen) 304.dp else 200.dp)
            is TileRow -> TileRowView(row)
            is LineRow -> HorizontalDivider(Modifier.padding(horizontal = 4.dp, vertical = 2.dp), color = MaterialTheme.colorScheme.outlineVariant)
            is PresetRow -> StripRowView(StripRow(listOf(row.presets)), if (openScreen) 304.dp else 200.dp, quiet = true)
            is ColorRow -> if (inline) {
                ColorInline(editor, row.color, openScreen, label = if (section.rows.size > 1) row.color.name else null)
            } else {
                ColorRowView(editor, row.color, openScreen)
            }
            is DrillRow -> when {
                inline && row.drill.fonts -> FontInline(editor, row.drill)
                inline && row.drill.rename != null -> NameInline(row.drill)
                else -> DrillRowView(row.drill)
            }
            is ButtonRow -> ButtonRowView(row.item)
            is SwitchRow -> SwitchRowView(row)
        }
    }
}

/** The pinned top row: the kind (with ▾ when it can switch), then actions on the whole pick. */
@Composable
private fun HeaderRow(header: PanelHeader, openScreen: Boolean) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 4.dp).height(PANEL_TAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier
                    .height(PANEL_TAP)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (header.kinds.isNotEmpty()) {
                            Modifier.clickable(role = Role.Button) { open = true }.semantics { contentDescription = "Change kind, now ${header.title}" }
                        } else {
                            Modifier.semantics(mergeDescendants = true) {}
                        },
                    )
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(header.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = scheme.onSurface)
                run {
                    Text(
                        header.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 10.dp).weight(1f, fill = false),
                    )
                }
                if (header.kinds.isNotEmpty()) {
                    Icon(ToolIcons.ChevronDown, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(16.dp), tint = scheme.onSurfaceVariant)
                }
            }
            GrowMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(16.dp)) {
                for (k in header.kinds) {
                    DropdownMenuItem(
                        text = { Text(k.label) },
                        leadingIcon = k.icon?.let { { Icon(it, contentDescription = null) } },
                        trailingIcon = if (k.on) ({ Text("✓", color = scheme.primary) }) else null,
                        onClick = {
                            open = false
                            k.onClick()
                        },
                        modifier = Modifier.semantics { contentDescription = k.description; selected = k.on },
                    )
                }
            }
        }
        for (a in header.actions) IconTap(a)
    }
}

/** A section's title, with its buttons (like + and −) at the right end. */
@Composable
private fun SectionTitle(section: PropSection, folded: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(PANEL_TAP), verticalAlignment = Alignment.CenterVertically) {
        // The title folds or opens its section; folded, it shows what's inside in one line.
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    contentDescription = if (folded) "Open ${section.title} section" else "Fold ${section.title} section"
                    if (folded && section.summary != null) stateDescription = section.summary
                }
                .padding(start = 2.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (folded) ToolIcons.ChevronRight else ToolIcons.ChevronDown,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = scheme.onSurfaceVariant,
            )
            Text(
                section.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 6.dp),
            )
            if (folded) {
                if (section.swatch != null) {
                    Dot(section.swatch, false, false, 18.dp, Modifier.padding(start = 8.dp), square = true)
                }
                if (section.summary != null) {
                    Text(
                        section.summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false),
                    )
                }
            }
        }
        for (a in section.actions) IconTap(a)
    }
}

/** A 48dp icon button. */
@Composable
private fun IconTap(item: ArcItem) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(PANEL_TAP)
            .clip(RoundedCornerShape(12.dp))
            .background(if (item.on) scheme.secondaryContainer else Color.Transparent)
            .clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
            .semantics {
                contentDescription = item.description
                selected = item.on
            }
            .alpha(if (item.enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        if (item.icon != null) {
            Icon(item.icon, contentDescription = null, tint = if (item.danger) scheme.error else scheme.onSurface, modifier = Modifier.size(22.dp))
        } else {
            Text(item.label, style = item.glyph ?: MaterialTheme.typography.labelLarge, color = scheme.onSurface)
        }
    }
}

/** A number: − on the left, + on the right, the value between; a tap on the value types it. */
@Composable
private fun NumberRowView(
    editor: BoardEditor,
    row: NumberRow,
    labeled: Boolean,
    editing: Boolean,
    onEdit: () -> Unit,
    onDone: (next: Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val prop = row.number
    val seen = remember { BringIntoViewRequester() }
    val shown = prop.value?.let { it.roundToInt().toString() + prop.suffix } ?: "Mixed"
    fun nudge(by: Float) {
        val start = prop.value ?: return
        // Exactly one step from the whole number shown, so 340 goes to 341.
        val v = (start.roundToInt() + by).coerceIn(prop.low, prop.high)
        if (prop.set != null) prop.set.invoke(v) else editor.restyle { prop.apply(it, v) }
    }
    Row(Modifier.fillMaxWidth().height(PANEL_TAP).bringIntoViewRequester(seen).alpha(if (prop.enabled) 1f else 0.35f), verticalAlignment = Alignment.CenterVertically) {
        if (labeled) {
            Row(Modifier.weight(1f).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(prop.name, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(
            Modifier
                .then(if (labeled) Modifier.width(PANEL_TAP * 2 + 72.dp) else Modifier.weight(1f))
                .height(PANEL_TAP)
                .clip(RoundedCornerShape(12.dp))
                .background(if (editing) scheme.secondaryContainer else scheme.surfaceContainerHigh),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepTap(ToolIcons.Minus, "Less ${prop.name.lowercase()}", enabled = prop.enabled && prop.value != null && prop.value > prop.low, dim = prop.enabled) { nudge(-prop.step) }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(enabled = prop.enabled, role = Role.Button, onClick = onEdit)
                    .semantics(mergeDescendants = !editing) { contentDescription = "${prop.name} $shown" },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!labeled) {
                        when {
                            prop.icon != null -> Icon(prop.icon, contentDescription = null, modifier = Modifier.padding(end = 4.dp).size(14.dp), tint = scheme.onSurfaceVariant)
                            prop.mark != null -> Text(prop.mark, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(end = 4.dp))
                        }
                    }
                    if (editing) {
                        val focus = remember { FocusRequester() }
                        var text by remember { mutableStateOf(TextFieldValue(prop.value?.roundToInt()?.toString().orEmpty(), TextRange(0, 99))) }
                        fun finish(next: Boolean) {
                            text.text.trim().toFloatOrNull()?.let { v ->
                                val clamped = v.coerceIn(prop.low, prop.high)
                                if (prop.set != null) prop.set.invoke(clamped) else editor.restyle { prop.apply(it, clamped) }
                            }
                            onDone(next)
                        }
                        BasicTextField(
                            text,
                            onValueChange = { text = it.copy(text = it.text.filter { c -> c.isDigit() || c == '.' || c == '-' }.take(6)) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelLarge.copy(color = scheme.onSecondaryContainer, textAlign = TextAlign.Center),
                            cursorBrush = SolidColor(scheme.primary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { finish(true) }, onDone = { finish(false) }),
                            modifier = Modifier
                                .width(48.dp)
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
                            style = MaterialTheme.typography.labelLarge.copy(color = scheme.onSurface, textAlign = TextAlign.Center),
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 15.sp, stepSize = 0.5.sp),
                        )
                    }
                }
            }
            StepTap(ToolIcons.Plus, "More ${prop.name.lowercase()}", enabled = prop.enabled && prop.value != null && prop.value < prop.high, dim = prop.enabled) { nudge(prop.step) }
        }
        if (labeled) {
            if (row.side != null) {
                Box(Modifier.padding(start = 8.dp)) { IconTap(row.side) }
            } else {
                Box(Modifier.padding(start = 8.dp).size(PANEL_TAP))
            }
        }
    }
}

@Composable
private fun StepTap(icon: ImageVector, description: String, enabled: Boolean, dim: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(PANEL_TAP)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .alpha(if (enabled || !dim) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Joined strips of choices. Strips share a row when each choice keeps its 48dp; otherwise each gets its own. */
@Composable
private fun StripRowView(row: StripRow, width: Dp, quiet: Boolean = false) {
    val gap = 8.dp
    val lines = mutableListOf<List<List<ArcItem>>>()
    var line = mutableListOf<List<ArcItem>>()
    for (strip in row.strips) {
        val cells = line.sumOf { it.size } + strip.size
        val fits = PANEL_TAP * cells + gap * line.size <= width
        if (line.isNotEmpty() && !fits) {
            lines += line
            line = mutableListOf()
        }
        line += strip
    }
    if (line.isNotEmpty()) lines += line
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (l in lines) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (strip in l) Strip(strip, Modifier.weight(strip.size.toFloat()), quiet)
            }
        }
    }
}

/** Three tiles across, each a picture over a word; the one in use is lit. */
@Composable
private fun TileRowView(row: TileRow) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        row.tiles.forEachIndexed { i, t ->
            val tint = when {
                t.on -> scheme.onSecondaryContainer
                row.lead && i == 0 -> scheme.primary
                else -> scheme.onSurface
            }
            Column(
                Modifier
                    .weight(1f)
                    .height(62.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .alpha(if (t.enabled) 1f else 0.35f)
                    .background(if (t.on) scheme.secondaryContainer else scheme.surfaceContainerHigh)
                    .clickable(enabled = t.enabled, role = Role.Button, onClick = t.onClick)
                    .semantics(mergeDescendants = true) {
                        contentDescription = t.description
                        selected = t.on
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (t.icon != null) Icon(t.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                BasicText(
                    t.label,
                    style = MaterialTheme.typography.labelMedium.copy(color = tint, textAlign = TextAlign.Center),
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.5.sp, stepSize = 0.5.sp),
                    modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 3.dp),
                )
            }
        }
    }
}

/** One joined strip: choices side by side in one rounded pill, the current one lit. */
@Composable
private fun Strip(items: List<ArcItem>, modifier: Modifier, quiet: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .height(PANEL_TAP)
            .clip(RoundedCornerShape(12.dp))
            .background(if (quiet) Color.Transparent else scheme.surfaceContainerHigh)
            .then(if (quiet) Modifier.border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp)) else Modifier),
    ) {
        items.forEachIndexed { i, item ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 10.dp).background(scheme.outlineVariant))
            val tint = when {
                item.danger -> scheme.error
                item.on -> scheme.onSecondaryContainer
                else -> scheme.onSurface
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(3.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (item.on) scheme.secondaryContainer else Color.Transparent)
                    .clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
                    .semantics {
                        contentDescription = item.description
                        selected = item.on
                    }
                    .alpha(if (item.enabled) 1f else 0.35f),
                contentAlignment = Alignment.Center,
            ) {
                if (item.icon != null) {
                    Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                } else {
                    BasicText(
                        item.label,
                        style = (item.glyph ?: TextStyle(fontWeight = FontWeight.Medium)).copy(color = tint, textAlign = TextAlign.Center),
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 15.sp, stepSize = 0.5.sp),
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}

/** A name, a line on what it does, and a switch at the end. */
@Composable
private fun SwitchRowView(row: SwitchRow) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = PANEL_TAP)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch, onClick = row.onToggle)
            .semantics(mergeDescendants = true) {
                contentDescription = row.label
                stateDescription = if (row.on) "On" else "Off"
            }
            .padding(start = 4.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.label, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
            Text(row.help, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        androidx.compose.material3.Switch(checked = row.on, onCheckedChange = null)
    }
}

/** A switch or action across the row: its icon and its words. */
@Composable
private fun ButtonRowView(item: ArcItem) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .height(PANEL_TAP)
            .clip(RoundedCornerShape(12.dp))
            .background(if (item.on) scheme.secondaryContainer else scheme.surfaceContainerHigh)
            .clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = item.description
                selected = item.on
            }
            .alpha(if (item.enabled) 1f else 0.35f)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (item.on) scheme.onSecondaryContainer else scheme.onSurface
        if (item.icon != null) Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.padding(end = 10.dp).size(20.dp))
        Text(item.label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A color: its swatch and name; a tap brings a small pop-up of colors by the row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorRowView(editor: BoardEditor, prop: ColorProp, openScreen: Boolean) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .height(PANEL_TAP)
                .clip(RoundedCornerShape(12.dp))
                .background(if (open) scheme.secondaryContainer else scheme.surfaceContainerHigh)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = prop.name }
                .padding(start = 10.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prop.current == null) {
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, scheme.outline, RoundedCornerShape(8.dp)))
            } else {
                Dot(prop.current, false, false, 28.dp, square = true)
            }
            // A partly clear color still goes by its swatch's name.
            val solidCur = prop.current?.let { if (it == Look.NONE || it == Look.AUTO) it else ColorParts.solid(it) }
            val named = prop.choices.firstOrNull { it.swatch != null && it.swatch == solidCur }?.label?.let { if (it == "Yours") "Your color" else it }
            Text(
                when {
                    prop.current == null -> "Mixed"
                    prop.current == Look.AUTO -> "Automatic"
                    named != null -> named
                    else -> "Your color"
                },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp).weight(1f),
            )
            Icon(ToolIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
        }
        val picking = open && prop.apply != null && editor.colorPick != null
        // While a finger drags the eyedropper, the pop-up steps away so the magnifier is fully clear.
        if (open && !(picking && editor.loupe != null)) Popup(
            popupPositionProvider = BesidePanel(with(LocalDensity.current) { 4.dp.roundToPx() }),
            onDismissRequest = { if (editor.colorPick == null) open = false },
            // While the eyedropper is out, touches go through to the board and the pop-up stays.
            properties = PopupProperties(focusable = !picking, dismissOnClickOutside = !picking, dismissOnBackPress = !picking),
        ) {
          Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainer, shadowElevation = 8.dp) {
           // One grid: the colors, then the ones picked from the board, then more colors and the eyedropper.
           val cols = if (openScreen) 4 else 2
           FlowRow(maxItemsInEachRow = cols, modifier = Modifier.padding(6.dp).width(if (picking) PANEL_TAP else PANEL_TAP * cols)) {
                val apply = prop.apply
                val recent = if (apply != null) editor.recentColors else emptyList()
                fun pick(onClick: () -> Unit) {
                    open = false
                    onClick()
                }
                @Composable
                fun Cell(description: String, on: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
                    Box(
                        Modifier
                            .size(PANEL_TAP)
                            .clip(CircleShape)
                            .background(if (on && description.startsWith("Stop")) scheme.secondaryContainer else Color.Transparent)
                            .clickable(role = Role.Button, onClick = onClick)
                            .semantics {
                                contentDescription = description
                                selected = on
                            },
                        contentAlignment = Alignment.Center,
                    ) { content() }
                }
                if (!picking) {
                    for (choice in prop.choices.filter { !it.rainbow && !(it.label == "Yours" && it.swatch in recent) }) {
                        Cell(choice.description, choice.on, { pick(choice.onClick) }) {
                            if (choice.swatch != null) Dot(choice.swatch, false, choice.on, 38.dp) else if (choice.icon != null) Icon(choice.icon, contentDescription = null)
                        }
                    }
                    if (apply != null) {
                        for (c in recent.take(6)) {
                            Cell("Recent color", c == prop.current, { pick { editor.restyle { apply(it, c) } } }) { Dot(c, false, c == prop.current, 38.dp) }
                        }
                    }
                    for (choice in prop.choices.filter { it.rainbow }) {
                        Cell(choice.description, choice.on, { pick(choice.onClick) }) { Dot(null, true, false, 38.dp) }
                    }
                }
                if (apply != null) {
                    Cell(if (picking) "Stop picking a color" else "Pick a color from the board", picking, {
                        if (editor.colorPick != null) editor.cancelColorPick() else editor.startColorPick(apply)
                    }) {
                        Icon(ToolIcons.Eyedropper, contentDescription = null, modifier = Modifier.size(22.dp), tint = if (picking) scheme.onSecondaryContainer else scheme.onSurface)
                    }
                }
           }
          }
        }
    }
}

/**
 * A color, all in the panel: what's on now, then every color as a swatch with the one in use
 * ringed, then any color and the eyedropper. Nothing opens over the board: any color opens its
 * picker right under the swatches.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorInline(editor: BoardEditor, prop: ColorProp, openScreen: Boolean, label: String?) {
    val scheme = MaterialTheme.colorScheme
    val apply = prop.apply
    var more by remember(prop.name) { mutableStateOf(false) }
    // The picker's drags make one undo step, closed when the picker goes.
    if (more) DisposableEffect(prop.name) { onDispose { editor.restyleDone() } }
    val picking = apply != null && editor.colorPick != null
    val recent = if (apply != null) editor.recentColors else emptyList()
    // A partly clear color still goes by its swatch's name, with its opacity beside the hex.
    val solidCur = prop.current?.let { if (it == Look.NONE || it == Look.AUTO) it else ColorParts.solid(it) }
    val clear = prop.current?.let { it != Look.NONE && it != Look.AUTO && ColorParts.alpha(it) < 1f } == true
    val named = prop.choices.firstOrNull { it.swatch != null && it.swatch == solidCur }?.label?.let { if (it == "Yours") "Your color" else it }
    val nowName = when {
        prop.current == null -> "Mixed"
        prop.current == Look.AUTO -> "Automatic"
        named != null -> named
        else -> "Your color"
    }
    Column(Modifier.fillMaxWidth()) {
        // What's on now.
        Row(
            Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 6.dp).semantics(mergeDescendants = true) {
                stateDescription = nowName
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prop.current == null) {
                Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, scheme.outline, RoundedCornerShape(6.dp)))
            } else {
                Dot(prop.current, false, false, 22.dp, square = true)
            }
            Text(
                if (label != null) "$label · $nowName" else nowName,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp).weight(1f),
            )
            val cur = prop.current
            if (cur != null && cur != Look.AUTO && cur != Look.NONE) {
                Text(Look.hex(cur) + (ColorParts.percent(cur)?.let { " · $it" } ?: ""), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
            }
        }
        @Composable
        fun Cell(description: String, on: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
            Box(
                Modifier
                    .size(PANEL_TAP)
                    .clip(CircleShape)
                    .background(if (on && description.startsWith("Stop")) scheme.secondaryContainer else Color.Transparent)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics {
                        contentDescription = description
                        selected = on
                    },
                contentAlignment = Alignment.Center,
            ) { content() }
        }
        // Even rows: as few as fit, then the cells shared out evenly between them.
        val count = prop.choices.count { !it.rainbow && !(it.label == "Yours" && it.swatch in recent) } +
            recent.take(6).size + prop.choices.count { it.rainbow } + (if (apply != null) 1 else 0)
        val most = if (openScreen) 6 else 4
        val rows = (count + most - 1) / most
        val cols = if (rows <= 1) most else (count + rows - 1) / rows
        FlowRow(maxItemsInEachRow = cols, modifier = Modifier.width(PANEL_TAP * cols)) {
            for (choice in prop.choices.filter { !it.rainbow && !(it.label == "Yours" && it.swatch in recent) }) {
                val sw = choice.swatch
                val real = sw != null && sw != Look.NONE && sw != Look.AUTO
                val on = choice.on || (clear && real && sw == solidCur)
                Cell(choice.description, on, {
                    more = false
                    val cur = prop.current
                    if (clear && real && apply != null && cur != null) {
                        // Another swatch keeps the opacity you set.
                        editor.restyle { apply(it, (cur and 0xFF000000L) or (sw!! and 0xFFFFFFL)) }
                    } else {
                        choice.onClick()
                    }
                }) {
                    if (sw != null) Dot(sw, false, on, 38.dp) else if (choice.icon != null) Icon(choice.icon, contentDescription = null)
                }
            }
            if (apply != null) {
                for (c in recent.take(6)) {
                    Cell("Recent color", c == prop.current, {
                        more = false
                        editor.restyle { apply(it, c) }
                    }) { Dot(c, false, c == prop.current, 38.dp) }
                }
            }
            for (choice in prop.choices.filter { it.rainbow }) {
                Cell(if (more) "Close ${choice.description.lowercase()}" else choice.description, more, {
                    if (apply == null) choice.onClick() else more = !more
                }) { Dot(null, true, more, 38.dp) }
            }
            if (apply != null) {
                Cell(if (picking) "Stop picking a color" else "Pick a color from the board", picking, {
                    if (editor.colorPick != null) editor.cancelColorPick() else editor.startColorPick(apply)
                }) {
                    Icon(ToolIcons.Eyedropper, contentDescription = null, modifier = Modifier.size(22.dp), tint = if (picking) scheme.onSecondaryContainer else scheme.onSurface)
                }
            }
        }
        val now = prop.current
        if (apply != null && now != null && now != Look.NONE && now != Look.AUTO) {
            ColorSliders(editor, prop.name, now, apply)
        }
        if (more && apply != null) {
            val cur = prop.current
            ColorChooser(
                initial = if (cur == null || cur == Look.NONE || cur == Look.AUTO) 0xFF3A8DFF else cur,
                onChange = { c -> editor.restyleLive { apply(it, c) } },
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
            )
        }
    }
}

/** The font, all in the panel: its row opens the font list right under it. */
@Composable
private fun FontInline(editor: BoardEditor, prop: DrillProp) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(PANEL_TAP)
                .clip(RoundedCornerShape(12.dp))
                .background(if (open) scheme.secondaryContainer else scheme.surfaceContainerHigh)
                .clickable(role = Role.Button) { open = !open }
                .semantics { contentDescription = if (open) "Close fonts" else prop.name }
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                prop.text,
                style = (prop.style ?: TextStyle()).copy(color = scheme.onSurface, fontSize = 15.sp),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 15.sp, stepSize = 0.5.sp),
                modifier = Modifier.weight(1f),
            )
            Icon(if (open) ToolIcons.ChevronUp else ToolIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
        }
        if (open) {
            FontChooser(
                current = editor.selected?.fontName.orEmpty(),
                onPick = { name -> editor.restyle { it.copy(fontName = name) } },
                onFailed = { name -> editor.note = "Couldn't download $name. Check your connection and try again." },
                modifier = Modifier.fillMaxWidth().height(360.dp).padding(top = 6.dp),
            )
        }
    }
}

/** A name typed right in the panel, like a frame's; it's kept when you press done or leave the box. */
@Composable
private fun NameInline(prop: DrillProp) {
    val scheme = MaterialTheme.colorScheme
    val rename = prop.rename ?: return
    var value by remember(prop.text) { mutableStateOf(TextFieldValue(prop.text)) }
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    fun save() {
        val clean = value.text.trim().take(80)
        // A blank frame name hands naming back to the helper.
        if ((clean.isNotEmpty() || prop.ideasFor != null) && clean != prop.text) rename(clean)
    }
    androidx.compose.foundation.layout.Column {
    Row(
        Modifier
            .fillMaxWidth()
            .height(PANEL_TAP)
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) scheme.secondaryContainer else scheme.surfaceContainerHigh)
            .padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (prop.icon != null) Icon(prop.icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
        BasicTextField(
            value,
            onValueChange = { value = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.labelLarge.copy(color = if (focused) scheme.onSecondaryContainer else scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                save()
                focusManager.clearFocus()
            }),
            modifier = Modifier
                .weight(1f)
                .padding(start = if (prop.icon != null) 8.dp else 0.dp)
                .onFocusChanged {
                    if (focused && !it.isFocused) save()
                    focused = it.isFocused
                }
                .semantics { contentDescription = prop.name },
        )
    }
    val frame = prop.ideasFor
    if (focused && frame != null) {
        NameIdeas(frame, onPick = { idea ->
            value = TextFieldValue(idea, androidx.compose.ui.text.TextRange(idea.length))
            rename(idea)
        }, modifier = Modifier.padding(top = 6.dp))
    }
    }
}

/** Puts a pop-up to the left of the row that opened it, level with the row, kept on the screen. */
private class BesidePanel(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.left - gap - popupContentSize.width).coerceAtLeast(gap)
        // Level with the row: from its top down, or, near the bottom, from its bottom up.
        val down = anchorBounds.top
        val up = anchorBounds.bottom - popupContentSize.height
        val y = (if (down + popupContentSize.height <= windowSize.height - gap) down else up)
            .coerceIn(gap, max(gap, windowSize.height - popupContentSize.height - gap))
        return IntOffset(x, y)
    }
}

/** A value that opens a page one level deeper, like the font list. */
@Composable
private fun DrillRowView(prop: DrillProp) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .height(PANEL_TAP)
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = prop.onClick)
            .semantics { contentDescription = prop.name }
            .padding(start = 12.dp, end = 8.dp),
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
internal fun Dot(c: Long?, rainbow: Boolean, on: Boolean, size: Dp, modifier: Modifier = Modifier, square: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val outline = LocalCanvasColors.current.chromeBorder
    val shape = if (square) RoundedCornerShape(8.dp) else CircleShape
    val fill = when {
        rainbow -> Modifier.background(Brush.sweepGradient(PanelRainbow), shape)
        c == null || c == Look.NONE || c == Look.AUTO -> Modifier.background(scheme.surface, shape)
        else -> Modifier.background(Color(c), shape)
    }
    Box(
        modifier
            .size(size)
            .then(if (on) Modifier.border(2.dp, scheme.primary, shape) else Modifier)
            .padding(if (on) 4.dp else 1.dp)
            .clip(shape)
            .then(fill)
            .border(1.dp, outline, shape),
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

/** Solid, dashed, dotted, as one strip. */
private fun dashStrip(editor: BoardEditor, current: Dash?) = Dash.entries.map { d ->
    val mark = when (d) {
        Dash.Solid -> "—"
        Dash.Dashed -> "- -"
        Dash.Dotted -> "···"
    }
    ArcItem(mark, null, "${d.name} line", on = current == d) { editor.setDash(d) }
}

/** One-tap values for a number, lit when the number matches. */
private fun presets(what: String, value: Float?, values: List<Pair<String, Float>>, set: (Float) -> Unit) = values.map { (label, v) ->
    ArcItem(label, null, "Set ${what.lowercase()} to $label", on = value != null && abs(value - v) < 0.5f) { set(v) }
}

/** The one value all [items] share, or null when they differ. */
private fun <T> List<Item>.same(of: (Item) -> T): T? {
    if (isEmpty()) return null
    val first = of(this[0])
    return if (all { of(it) == first }) first else null
}

/** The top row for what's picked. */
fun panelHeader(editor: BoardEditor): PanelHeader {
    val item = editor.selected
    val picked = editor.picked
    if (picked.isEmpty() && editor.drawing) {
        return PanelHeader(if (editor.erasing) ToolIcons.Eraser else ToolIcons.Draw, if (editor.erasing) "Eraser" else "Pencil", emptyList(), emptyList())
    }
    if (item == null) {
        val actions = buildList {
            if (editor.canUngroup) {
                add(ArcItem("Ungroup", ToolIcons.Ungroup, "Ungroup picked items") { editor.ungroup() })
            } else if (picked.size > 1) {
                add(ArcItem("Group", ToolIcons.Group, "Group picked items", enabled = editor.canGroup) { editor.group() })
            }
            if (editor.canStitchPicked) add(ArcItem("Stitch", ToolIcons.Stitch, "Stitch picked photos") { editor.stitchPicked() })
            if (editor.canCollagePicked) add(ArcItem("Collage", ToolIcons.Collage, "Make a collage of picked photos") { editor.collagePicked() })
        }
        return PanelHeader(ToolIcons.SelectMore, pickedTitle(editor) ?: "${picked.size} items", emptyList(), actions)
    }
    val kinds = when {
        item.locked -> emptyList()
        item.kind == ItemKind.Box -> Shape.picks.map { s -> ArcItem(s.label, shapeIcon(s), s.label, on = item.shape == s) { editor.setShape(s) } }
        // A frame takes a screen's size from here; drawn by hand, it starts any size.
        item.kind == ItemKind.Frame -> com.emilioeh.cudo.model.Device.entries.map { d ->
            ArcItem(d.label, deviceIcon(d), d.label, on = kotlin.math.abs(item.w - d.w) < 0.5f && kotlin.math.abs(item.h - d.h) < 0.5f) { editor.setFrameSize(d) }
        }
        item.kind == ItemKind.Sticky -> listOf(
            ArcItem("Square", ToolIcons.Sticky, "Square", on = !item.isWideNote) { editor.makeNotesWide(false) },
            ArcItem("Wide", ToolIcons.StickyWide, "Wide", on = item.isWideNote) { editor.makeNotesWide(true) },
        )
        else -> emptyList()
    }
    return PanelHeader(layerIcon(item), pickedTitle(editor) ?: kindName(item), kinds, emptyList())
}

/** The sections for what's picked, in Figma's order, each with its one-line summary for when it's folded. */
fun propSections(editor: BoardEditor, hooks: PanelHooks, compact: Boolean = false): List<PropSection> {
    val item = editor.selected
    val picked = editor.picked.filter { !it.locked }
    fun n(v: Float) = v.roundToInt().toString().replace('-', '−')
    fun colorName(c: ColorProp?): String? = when {
        c == null -> null
        c.current == null -> "Mixed"
        c.current == Look.NONE -> "None"
        c.current == Look.AUTO -> "Automatic"
        else -> c.choices.firstOrNull { it.swatch == c.current }?.label?.let { if (it == "Yours") "Your color" else it } ?: "Your color"
    }
    return buildSections(editor, hooks).map { s ->
        val color = s.rows.filterIsInstance<ColorRow>().firstOrNull()?.color
        val number = s.rows.filterIsInstance<NumberRow>().firstOrNull()?.number?.value
        val dash = picked.same { it.dash }?.name?.lowercase()
        val summary = when (s.title) {
            "Position" -> when {
                item != null && !item.isLine -> buildString {
                    append(n(item.x - item.w / 2f)).append(", ").append(n(item.y - item.h / 2f))
                    if (item.kind.turns) append(", ").append(n(((item.rotation % 360f) + 360f) % 360f)).append("°")
                }
                picked.size > 1 -> "${picked.size} items"
                else -> null
            }
            ARRANGE -> "${picked.size} items"
            "Layout" -> item?.let { if (it.kind == ItemKind.Text) "W ${n(it.w)}" else "${n(it.w)} × ${n(it.h)}" }
            "Appearance" -> number?.let { "Corners ${n(it)}" } ?: "Mixed"
            "Fill", "Color" -> colorName(color) ?: "None"
            "Border" -> if (color == null) "None" else listOfNotNull(number?.let { n(it) }, dash).joinToString(", ").ifEmpty { "Mixed" }
            "Line" -> if (picked.isEmpty() && editor.drawing) {
                n(editor.pen.borderWidth)
            } else {
                listOfNotNull(number?.let { n(it) }, dash).joinToString(", ").ifEmpty { "Mixed" }
            }
            "Tool" -> if (editor.erasing) "Eraser" else "Pencil"
            "Typography" -> {
                val font = s.rows.filterIsInstance<DrillRow>().firstOrNull()?.drill?.text
                // On the narrow cover screen the size alone fits beside the pencil.
                if (compact) number?.let { n(it) } ?: "Mixed" else listOfNotNull(font, number?.let { n(it) }).joinToString(", ")
            }
            "Frame" -> item?.frameTitle()
            else -> null
        }
        val swatch = color?.current?.takeIf { it != Look.NONE && it != Look.AUTO }
        PropSection(s.title, s.rows, s.actions, summary, swatch)
    }
}

/** The title of the section that arranges several picked things. */
internal const val ARRANGE = "Arrange"

private fun tidyIcon(how: Tidy): ImageVector = when (how) {
    Tidy.Best -> ToolIcons.Tidy
    Tidy.Grid -> ToolIcons.LayGrid
    Tidy.Type -> ToolIcons.LayType
    Tidy.Row -> ToolIcons.LayRow
    Tidy.Column -> ToolIcons.LayColumn
    Tidy.Flow -> ToolIcons.LayFlow
}

/** The six ways to arrange, then the space between things and how many go across, once there's a layout to change. */
private fun arrangeRows(editor: BoardEditor, ways: Set<Tidy>): List<PanelRow> = buildList {
    val now = editor.arranged
    fun tile(how: Tidy, says: String) =
        ArcItem(how.label, tidyIcon(how), says, enabled = how in ways, on = how == now) { editor.arrange(how) }
    add(TileRow(listOf(tile(Tidy.Best, "Arrange, best fit"), tile(Tidy.Grid, "Arrange in a grid"), tile(Tidy.Type, "Arrange by type")), lead = true))
    add(TileRow(listOf(tile(Tidy.Row, "Arrange in a row"), tile(Tidy.Column, "Arrange in a column"), tile(Tidy.Flow, "Arrange along the arrows"))))
    add(NumberRow(NumberProp("Space", null, "Space", editor.arrangeGap, high = BoardEditor.MAX_ARRANGE_GAP, step = 8f, enabled = now != null, set = editor::arrangeSpace)))
    if (now == Tidy.Grid) {
        add(NumberRow(NumberProp("Across", null, "Across", editor.arrangeAcross.toFloat(), low = 1f, high = editor.arrangePieces().toFloat(), set = { editor.arrangeColumns(it.roundToInt()) })))
    }
    add(LineRow)
}

private fun buildSections(editor: BoardEditor, hooks: PanelHooks): List<PropSection> {
    val item = editor.selected
    val picked = editor.picked
    val sh = hooks.style
    val sections = mutableListOf<PropSection>()
    if (picked.isEmpty()) {
        if (editor.drawing) sections += penSections(editor, sh)
        return sections
    }

    if (item != null && item.locked) {
        sections += PropSection("Locked", listOf(ButtonRow(ArcItem("Unlock", ToolIcons.Unlock, "Unlock") { editor.toggleLock() })))
        return sections
    }

    // Position: align (for more than one thing), where it is, its angle, and its layer order.
    val forward = editor.canBringForward
    val backward = editor.canSendBackward
    val ways = editor.arrangeWays
    sections += PropSection(
        // With several things picked, arranging them comes first and takes the numbers' place.
        if (ways.isEmpty()) "Position" else ARRANGE,
        buildList {
            if (ways.isNotEmpty()) addAll(arrangeRows(editor, ways))
            if (picked.size > 1) {
                add(
                    StripRow(
                        listOf(
                            listOf(
                                ArcItem("Left", ToolIcons.AlignItemsLeft, "Align left") { editor.align(Align.Left) },
                                ArcItem("Center", ToolIcons.AlignItemsCenter, "Align centers") { editor.align(Align.Center) },
                                ArcItem("Right", ToolIcons.AlignItemsRight, "Align right") { editor.align(Align.Right) },
                            ),
                            listOf(
                                ArcItem("Top", ToolIcons.AlignItemsTop, "Align top") { editor.align(Align.Top) },
                                ArcItem("Middle", ToolIcons.AlignItemsMiddle, "Align middles") { editor.align(Align.Middle) },
                                ArcItem("Bottom", ToolIcons.AlignItemsBottom, "Align bottom") { editor.align(Align.Bottom) },
                            ),
                        ),
                    ),
                )
                if (picked.size >= 3) {
                    add(
                        StripRow(
                            listOf(
                                listOf(
                                    ArcItem("Across", ToolIcons.SpaceAcross, "Space evenly across") { editor.spaceEvenly(across = true) },
                                    ArcItem("Down", ToolIcons.SpaceDown, "Space evenly down") { editor.spaceEvenly(across = false) },
                                ),
                            ),
                        ),
                    )
                }
            }
            if (item != null && !item.isLine) {
                add(NumberRow(NumberProp("X", null, "Left", item.x - item.w / 2f, low = -100_000f, high = 100_000f, step = 1f) { it, v -> it.withLeft(v) }))
                add(NumberRow(NumberProp("Y", null, "Top", item.y - item.h / 2f, low = -100_000f, high = 100_000f, step = 1f) { it, v -> it.withTop(v) }))
                if (item.kind.turns) {
                    add(
                        NumberRow(
                            NumberProp(null, ToolIcons.Angle, "Angle", ((item.rotation % 360f) + 360f) % 360f, "°", 0f, 359f, step = 1f) { it, v -> it.copy(rotation = v) },
                            side = ArcItem("Turn 90°", ToolIcons.Turn, "Turn 90 degrees") { editor.turnBy(90f) },
                        ),
                    )
                }
            }
            add(
                StripRow(
                    listOf(
                        listOf(
                            ArcItem("To front", ToolIcons.ToFront, "Bring to front", enabled = forward) { editor.bringToFront() },
                            ArcItem("Forward", ToolIcons.Forward, "Bring forward", enabled = forward) { editor.bringForward() },
                            ArcItem("Backward", ToolIcons.Backward, "Send backward", enabled = backward) { editor.sendBackward() },
                            ArcItem("To back", ToolIcons.ToBack, "Send to back", enabled = backward) { editor.sendToBack() },
                        ),
                    ),
                ),
            )
        },
    )

    // What the style sections show: one item, or many of the same kind.
    val kinds = picked.map { it.kind }.toSet()
    val all = picked.filter { !it.locked }
    val ref = item ?: all.firstOrNull()?.takeIf { kinds.size == 1 } ?: return sections
    val kind = ref.kind

    // Layout: the size, with the lock beside it.
    if (item != null && !item.isLine) {
        val lock = if (item.kind != ItemKind.Text && item.kind != ItemKind.Photo) {
            ArcItem("Keep shape", ToolIcons.Lock, "Lock proportions", on = item.keepShape) { editor.setKeepShape(!item.keepShape) }
        } else {
            null
        }
        sections += PropSection(
            "Layout",
            buildList {
                add(NumberRow(NumberProp("W", null, "Width", item.w, low = Defaults.MIN_ITEM, step = 1f) { it, v -> it.withWidth(v) }))
                if (item.kind != ItemKind.Text) add(NumberRow(NumberProp("H", null, "Height", item.h, low = Defaults.MIN_ITEM, step = 1f) { it, v -> it.withHeight(v) }, side = lock))
            },
            actions = if (item.kind == ItemKind.Frame) listOf(ArcItem("Fit", ToolIcons.FitAll, "Fit frame to what's on it") { editor.fitFrame(item.id) }) else emptyList(),
        )
    }

    // Appearance: the corners, with one-tap sizes.
    if (ref.hasCorners && kind != ItemKind.Text) {
        val corner = all.same { it.cornerRadius().roundToInt().toFloat() }
        val most = min(Defaults.MAX_CORNER, all.minOf { min(it.w, it.h) / 2f })
        sections += PropSection(
            "Appearance",
            listOf(
                NumberRow(NumberProp(null, ToolIcons.Corners, "Corners", corner, low = 0f, high = most, step = 1f) { it, v -> if (it.hasCorners) it.copy(corner = v) else it }),
                PresetRow(presets("Corners", corner, listOf("0" to 0f, "4" to 4f, "8" to 8f, "16" to 16f)) { v -> editor.setCorner(min(v, most)) }),
            ),
        )
    }

    // Points: a dot on each corner, to move it or round it on its own.
    if (item != null && item.hasPoints && !item.locked) {
        val i = editor.pickedVertex
        val most = min(Defaults.MAX_CORNER, min(item.w, item.h) / 2f)
        sections += PropSection(
            "Points",
            buildList {
                if (i >= 0) {
                    val r = item.roundAt(i).roundToInt().toFloat()
                    add(NumberRow(NumberProp(null, ToolIcons.Corners, "This corner", r, low = 0f, high = most, step = 1f) { it, v -> if (it.id == item.id) it.withRoundAt(i, v) else it }))
                    add(PresetRow(presets("This corner", r, listOf("0" to 0f, "4" to 4f, "8" to 8f, "16" to 16f)) { v -> editor.setVertexRound(i, min(v, most)) }))
                } else {
                    val corner = item.cornerRadius().roundToInt().toFloat()
                    add(NumberRow(NumberProp(null, ToolIcons.Corners, "All corners", corner, low = 0f, high = most, step = 1f) { it, v -> if (it.id == item.id) it.copy(corner = v, vertexRound = emptyList()) else it }))
                }
                if (item.customPoly) add(ButtonRow(ArcItem("Reset corners", ToolIcons.Undo, "Put the corners back") { editor.resetPoints() }))
            },
            summary = if (i >= 0) "Corner ${i + 1} of ${item.polygon().size}" else "Drag a dot to move a corner, tap one to round it",
        )
    }

    // Fill: the item's own color.
    when (kind) {
        ItemKind.Photo -> Unit
        // A frame's fill: white until changed, or none to see the board through it.
        ItemKind.Frame -> sections += PropSection(
            "Fill",
            listOf(ColorRow(ColorProp("Fill", all.same { it.fillColor }, frameFills(editor, sh, ref.fillColor), apply = { it, c -> if (it.kind == ItemKind.Frame) it.copy(fillArgb = c) else it }))),
        )
        ItemKind.Box -> {
            val filled = all.same { it.hasFill }
            val fill = if (filled == true) all.same { it.fillColor } else if (filled == false) Look.NONE else null
            val removable = filled == true && all.all { it.strokeColor != Look.NONE }
            sections += PropSection(
                "Fill",
                if (filled == false) emptyList() else listOf(ColorRow(ColorProp("Fill", fill, named(fillItems(editor, sh, ref), "Fill").filter { it.swatch != Look.NONE }, apply = { it, c -> if (it.kind != ItemKind.Box) it else if (it.hasFill) it.copy(fillArgb = c) else it.asFilled().copy(fillArgb = c) }))),
                actions = when (filled) {
                    false -> listOf(ArcItem("+", ToolIcons.Plus, "Add fill") { editor.restyle { if (it.kind == ItemKind.Box) it.asFilled() else it } })
                    true -> if (removable) listOf(ArcItem("−", ToolIcons.Minus, "Remove fill") { editor.restyle { if (it.kind == ItemKind.Box) it.asOutline() else it } }) else emptyList()
                    else -> emptyList()
                },
            )
        }
        ItemKind.Icon -> sections += PropSection(
            "Fill",
            listOf(
                ColorRow(ColorProp("Color", all.same { it.mainColor }, colorItems(editor, sh, "Color", ref.mainColor, none = false) { it, c -> it.withMainColor(c) }, apply = { it, c -> it.withMainColor(c) })),
                StripRow(listOf(fillItems(editor, sh, ref))),
            ),
        )
        else -> sections += PropSection(
            if (kind == ItemKind.Line || kind == ItemKind.Draw) "Color" else "Fill",
            listOf(ColorRow(ColorProp("Color", all.same { it.mainColor }, colorItems(editor, sh, "Color", ref.mainColor, none = false) { it, c -> it.withMainColor(c) }, apply = { it, c -> it.withMainColor(c) }))),
        )
    }

    // Border (Figma's stroke), or the line itself.
    val thickness = all.same { it.borderWidth.roundToInt().toFloat() }
    val thick = { name: String ->
        listOf(
            NumberRow(NumberProp(null, if (kind == ItemKind.Line) ToolIcons.Line else ToolIcons.Outline, name, thickness, low = 1f, high = Defaults.MAX_BORDER, step = 1f) { it, v -> it.copy(strokeWidth = max(1f, v)) }),
            PresetRow(presets(name, thickness, listOf("1" to 1f, "2" to 2f, "4" to 4f)) { v -> editor.restyle { it.copy(strokeWidth = v) } }),
        )
    }
    if (kind == ItemKind.Draw) {
        sections += PropSection(
            "Line",
            listOf(
                NumberRow(NumberProp(null, ToolIcons.Line, "Thickness", thickness, low = 1f, high = Defaults.MAX_BORDER, step = 1f) { it, v -> it.copy(strokeWidth = max(1f, v)) }),
                PresetRow(presets("Thickness", thickness, PEN_SIZES) { v -> editor.restyle { it.copy(strokeWidth = v) } }),
            ),
        )
    } else if (kind == ItemKind.Line) {
        val start = all.same { it.startHead }
        val end = all.same { it.endHead }
        val route = all.same { it.route }
        sections += PropSection(
            "Line",
            buildList {
                addAll(thick("Thickness"))
                add(StripRow(listOf(dashStrip(editor, all.same { it.dash }))))
                add(
                    StripRow(
                        listOf(
                            listOf(
                                ArcItem("Start", ToolIcons.EndsStart, "Arrow at the start", on = start == true) { editor.restyle { if (it.isLine) it.copy(startHead = !(start ?: false)) else it } },
                                ArcItem("End", ToolIcons.EndsEnd, "Arrow at the end", on = end == true) { editor.restyle { if (it.isLine) it.copy(endHead = !(end ?: false)) else it } },
                            ),
                            listOf(
                                ArcItem("Straight", ToolIcons.RouteStraight, "Straight", on = route == Route.Straight) { editor.setRoute(Route.Straight) },
                                ArcItem("Curved", ToolIcons.RouteCurved, "Curved", on = route == Route.Curved) { editor.setRoute(Route.Curved) },
                                ArcItem("Angled", ToolIcons.RouteAngled, "Angled", on = route == Route.Angled) { editor.setRoute(Route.Angled) },
                            ),
                        ),
                    ),
                )
            },
        )
    } else if (kind != ItemKind.Text && kind != ItemKind.Icon) {
        val has = all.same { it.strokeColor != Look.NONE }
        val mustKeep = all.any { outlineOnly(it) }
        sections += PropSection(
            "Border",
            if (has == false) {
                emptyList()
            } else {
                buildList {
                    add(
                        ColorRow(
                            ColorProp(
                                "Border color",
                                all.same { it.strokeColor },
                                named(colorItems(editor, sh, "Border color", ref.strokeColor, none = false) { it, c -> it.withBorderColor(c) }, "Border"),
                                apply = { it, c -> it.withBorderColor(c) },
                            ),
                        ),
                    )
                    addAll(thick("Border"))
                    add(StripRow(listOf(dashStrip(editor, all.same { it.dash }))))
                }
            },
            actions = when {
                has == false -> listOf(ArcItem("+", ToolIcons.Plus, "Add border") { editor.restyle { it.copy(strokeArgb = Palette.argb[Palette.BLACK], strokeWidth = max(1f, it.strokeWidth)) } })
                has == true && !mustKeep -> listOf(ArcItem("−", ToolIcons.Minus, "Remove border") { editor.restyle { if (outlineOnly(it)) it else it.copy(strokeArgb = Look.NONE) } })
                else -> emptyList()
            },
        )
    }

    // Typography.
    if (kind == ItemKind.Sticky || kind == ItemKind.Text) {
        val sticky = kind == ItemKind.Sticky
        val fontName = all.same { it.fontName.ifEmpty { Look.fonts.getOrElse(it.font) { "Font" } } }
        val family = if (ref.fontName.isNotEmpty()) Fonts.family(ref.fontName) else fontFamilyOf(ref.font)
        val size = all.same { (if (sticky && it.autoFit) sh.stickyFont(it) else it.fontSize).roundToInt().toFloat() }
        val bold = all.same { it.bold } == true
        val italic = all.same { it.italic } == true
        val underline = all.same { it.underline } == true
        val align = all.same { it.textAlign }
        val alignIcons = listOf(ToolIcons.AlignLeft, ToolIcons.AlignCenter, ToolIcons.AlignRight)
        val sizes = if (sticky) listOf("S" to 12f, "M" to 16f, "L" to 24f, "XL" to 36f) else listOf("S" to 14f, "M" to 20f, "L" to 32f, "XL" to 48f)
        sections += PropSection(
            "Typography",
            buildList {
                add(DrillRow(DrillProp("Font", fontName ?: "Mixed", if (fontName != null) TextStyle(fontFamily = family) else null, null, fonts = true) { sh.fonts() }))
                add(NumberRow(NumberProp(null, ToolIcons.Text, "Text size", size, low = 6f, high = if (sticky) 96f else 160f, step = 1f) { it, v -> it.copy(fontSize = v, autoFit = false) }))
                add(PresetRow(presets("Text size", size, sizes) { v -> editor.restyle { it.copy(fontSize = v, autoFit = false) } }))
                if (sticky) {
                    val fit = all.same { it.autoFit } == true
                    add(ButtonRow(ArcItem("Fit text to note", ToolIcons.FitAll, "Fit to note", on = fit) { editor.restyle { it.copy(autoFit = !fit, fontSize = sh.stickyFont(it)) } }))
                }
                add(
                    StripRow(
                        listOf(
                            listOf(
                                ArcItem("B", null, "Bold", on = bold, glyph = TextStyle(fontWeight = FontWeight.Bold)) { editor.restyle { it.copy(bold = !bold) } },
                                ArcItem("I", null, "Italic", on = italic, glyph = TextStyle(fontStyle = FontStyle.Italic)) { editor.restyle { it.copy(italic = !italic) } },
                                ArcItem("U", null, "Underline", on = underline, glyph = TextStyle(textDecoration = TextDecoration.Underline)) { editor.restyle { it.copy(underline = !underline) } },
                            ),
                            (0..2).map { a ->
                                ArcItem(Look.alignNames[a], alignIcons[a], "Text ${Look.alignNames[a].lowercase()}", on = align == a) { editor.restyle { it.copy(align = a) } }
                            },
                        ),
                    ),
                )
                if (sticky) {
                    add(
                        ColorRow(
                            ColorProp(
                                "Text color",
                                all.same { if (it.textArgb == Look.AUTO) Look.AUTO else it.inkColor },
                                named(colorItems(editor, sh, "Text color", ref.inkColor, none = false, auto = ref.textArgb == Look.AUTO) { it, c -> it.copy(textArgb = c) }, "Text"),
                                apply = { it, c -> it.copy(textArgb = c) },
                            ),
                        ),
                    )
                }
            },
            actions = if (item != null) listOf(ArcItem("Edit", ToolIcons.Pencil, "Edit text") { editor.startEditing(item.id) }) else emptyList(),
        )
    }

    // What's special to this kind of item.
    if (item != null) {
        when (item.kind) {
            ItemKind.Photo -> sections += PropSection(
                "Photo",
                listOf(
                    StripRow(
                        listOf(
                            buildList {
                                add(ArcItem("Crop", ToolIcons.Crop, "Crop photo") { editor.startCrop() })
                                add(ArcItem("Cut out", ToolIcons.CutOut, "Cut parts out of this photo") { hooks.cutOut(item) })
                                if (item.isStitch) add(ArcItem("Stitch", ToolIcons.Stitch, "Edit stitch") { editor.editStitch() })
                                if (item.isCollage) add(ArcItem("Collage", ToolIcons.Collage, "Edit collage") { editor.editCollage() })
                            },
                        ),
                    ),
                ),
            )
            ItemKind.Frame -> sections += PropSection(
                "Frame",
                listOf(
                    DrillRow(DrillProp("Name frame", item.frameTitle(), null, ToolIcons.Pencil, rename = { editor.setTitle(it) }, ideasFor = item.id) { hooks.nameFrame() }),
                    // Size: drawn freely, or a screen's size, which also turns Clip on.
                    StripRow(
                        listOf(
                            listOf(
                                ArcItem("Free", description = "Free size, clip off", on = com.emilioeh.cudo.model.Device.entries.none { d -> sameSize(item, d) }) { editor.setClip(false) },
                                ArcItem("Phone", description = "Phone size", on = sameSize(item, com.emilioeh.cudo.model.Device.Android)) { editor.setFrameSize(com.emilioeh.cudo.model.Device.Android) },
                                ArcItem("Tablet", description = "Tablet size", on = sameSize(item, com.emilioeh.cudo.model.Device.Tablet)) { editor.setFrameSize(com.emilioeh.cudo.model.Device.Tablet) },
                            ),
                        ),
                    ),
                    SwitchRow("Clip content", "Hides what spills past the edge", item.clip) { editor.setClip(!item.clip) },
                    ColorRow(
                        ColorProp(
                            "Name color",
                            if (item.titleArgb == Look.AUTO) Look.AUTO else item.titleArgb,
                            named(colorItems(editor, sh, "Name color", item.titleArgb, none = false, auto = item.titleArgb == Look.AUTO) { it, c -> it.copy(titleArgb = c) }, "Name"),
                            apply = { it, c -> it.copy(titleArgb = c) },
                        ),
                    ),
                ),
            )
            else -> Unit
        }
    }
    return sections
}

/** Whether a frame is exactly [d]'s size. */
private fun sameSize(item: Item, d: com.emilioeh.cudo.model.Device) = kotlin.math.abs(item.w - d.w) < 0.5f && kotlin.math.abs(item.h - d.h) < 0.5f

/** The pencil's three thicknesses. */
private val PEN_SIZES = listOf("2" to 2f, "4" to 4f, "8" to 8f)

/**
 * The panel while the pencil is out and nothing is picked: pencil or eraser, the stroke color
 * (with the eyedropper, as everywhere), and three thicknesses.
 */
private fun penSections(editor: BoardEditor, sh: StyleHooks): List<PropSection> {
    val pen = editor.pen
    val width = pen.borderWidth.roundToInt().toFloat()
    return listOf(
        PropSection(
            "Tool",
            listOf(
                StripRow(
                    listOf(
                        listOf(
                            ArcItem("Pencil", ToolIcons.Draw, "Pencil", on = !editor.erasing) { editor.erasing = false },
                            ArcItem("Eraser", ToolIcons.Eraser, "Eraser", on = editor.erasing) { editor.erasing = true },
                        ),
                    ),
                ),
            ),
        ),
        PropSection(
            "Color",
            listOf(ColorRow(ColorProp("Color", pen.strokeColor, colorItems(editor, sh, "Color", pen.strokeColor, none = false) { it, c -> it.withMainColor(c) }, apply = { it, c -> it.withMainColor(c) }))),
        ),
        PropSection(
            "Line",
            listOf(PresetRow(presets("Thickness", width, PEN_SIZES) { v -> editor.restyle { it.copy(strokeWidth = v) } })),
        ),
    )
}

/** Light tints a frame's fill can take, besides the usual colors: white, gray, cream, blue and lavender. */
private val FRAME_TINTS = listOf(
    "White" to 0xFFFFFFFFL,
    "Light gray" to 0xFFE9E8EEL,
    "Cream" to 0xFFFFF4D6L,
    "Light blue" to 0xFFE3ECFFL,
    "Lavender" to 0xFFEDE7FFL,
)

/** A frame's fill choices: None first (new frames start there), the light tints, then the usual colors. */
private fun frameFills(editor: BoardEditor, hooks: StyleHooks, current: Long): List<ArcItem> {
    val set = { c: Long -> editor.restyle { if (it.kind == ItemKind.Frame) it.copy(fillArgb = c) else it } }
    val usual = colorItems(editor, hooks, "Fill", current, none = false) { it, c -> if (it.kind == ItemKind.Frame) it.copy(fillArgb = c) else it }
        .filterNot { it.swatch == 0xFFFFFFFFL }
    return listOf(ArcItem("None", null, "No color", swatch = Look.NONE, on = current == Look.NONE, weight = 0.8f) { set(Look.NONE) }) +
        FRAME_TINTS.map { (name, c) -> ArcItem(name, null, name, swatch = c, on = current == c, weight = 0.8f) { set(c) } } +
        usual.filterNot { u -> FRAME_TINTS.any { it.second == u.swatch } }
}
