package com.emilioeh.cudo.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import com.emilioeh.cudo.edit.BoardEditor

/** The rail's width: one thumb-sized icon with a little room round it. */
val RAIL_WIDTH = 56.dp

/** The room between the rail and a focused panel, and round them both. */
val RAIL_GAP = 8.dp

/** How much of the board's right side the rail and a focused panel take. */
fun railRoom(openScreen: Boolean, focused: Boolean): Dp = when {
    // On the cover screen the small panel replaces the rail, against the edge.
    !openScreen && focused -> panelWidth(openScreen)
    else -> RAIL_WIDTH + RAIL_GAP + if (focused) panelWidth(openScreen) + RAIL_GAP else 0.dp
}

/**
 * The style rail: one icon for each section the picked item has, in the full panel's Figma order.
 * Each icon shows its value where it can (the fill as a dot of its color, the border as a square
 * in its color). A tap opens that one section beside the rail; a tap on another icon switches
 * straight to it; a long press opens the full panel with every section.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StyleRail(
    sections: List<PropSection>,
    open: String?,
    onOpen: (String?) -> Unit,
    onFull: () -> Unit,
    modifier: Modifier = Modifier,
    /** The motion's hold on the rail: where its icons are, how they move and fade, the sliding highlight. */
    look: RailLook? = null,
    /** Off while the rail hides behind a panel: touches go past it. */
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalCanvasColors.current
    val shape = RoundedCornerShape(28.dp)
    val highlight = scheme.secondaryContainer
    Column(
        modifier
            .width(RAIL_WIDTH)
            .then(
                if (look != null) {
                    Modifier
                        .onGloballyPositioned { look.railAt(it.positionInRoot()) }
                        .drawBehind {
                            // The capsule closes in round the tapped icon as the others tuck away (cover screen).
                            val c = look.capsule(size.height)
                            val a = c[0]
                            if (a > 0f) {
                                val top = c[1].coerceIn(0f, size.height)
                                val bottom = c[2].coerceIn(top, size.height)
                                val r = CornerRadius(minOf(28.dp.toPx(), (bottom - top) / 2f))
                                drawRoundRect(colors.chrome.copy(alpha = colors.chrome.alpha * a), topLeft = Offset(0f, top), size = Size(size.width, bottom - top), cornerRadius = r)
                                drawRoundRect(colors.chromeBorder.copy(alpha = colors.chromeBorder.alpha * a), topLeft = Offset(0f, top), size = Size(size.width, bottom - top), cornerRadius = r, style = Stroke(1.dp.toPx()))
                            }
                            // One highlight that slides from icon to icon and stretches as it goes.
                            look.highlight()?.let { (y, h, a2) ->
                                val w = 48.dp.toPx() * (48.dp.toPx() / h).let { r -> kotlin.math.sqrt(r) }
                                drawRoundRect(
                                    highlight.copy(alpha = a2),
                                    topLeft = Offset((size.width - w) / 2f, y - h / 2f),
                                    size = Size(w, h),
                                    cornerRadius = CornerRadius(16.dp.toPx()),
                                )
                            }
                        }
                } else {
                    Modifier.clip(shape).background(colors.chrome).border(1.dp, colors.chromeBorder, shape)
                },
            )
            .semantics { contentDescription = "Style rail" }
            // The gaps between icons belong to the rail too: a tap there does nothing, a long press opens the full panel.
            .then(if (enabled) Modifier.pointerInput(onFull) { detectTapGestures(onLongPress = { onFull() }) } else Modifier)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (s in sections) {
            val on = s.title == open
            Box(
                Modifier
                    .then(
                        if (look != null) {
                            Modifier
                                .onGloballyPositioned { look.slotAt(s.title, it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)) }
                                .graphicsLayer {
                                    val o = look.shift(s.title)
                                    translationX = o.x
                                    translationY = o.y
                                    alpha = look.alpha(s.title)
                                }
                        } else {
                            Modifier
                        },
                    )
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (on && look == null) scheme.secondaryContainer else Color.Transparent)
                    .combinedClickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClick = { onOpen(if (on) null else s.title) },
                        onLongClick = onFull,
                    )
                    .semantics {
                        contentDescription = s.title
                        selected = on
                        s.summary?.let { stateDescription = it }
                    },
                contentAlignment = Alignment.Center,
            ) {
                RailIcon(s, if (on) scheme.onSecondaryContainer else colors.chromeContent)
            }
        }
    }
}

/** A section's icon on the rail, showing its value where it can. */
@Composable
internal fun RailIcon(s: PropSection, tint: Color) {
    val swatch = s.swatch
    when (s.title) {
        "Position" -> Text("XY", color = tint, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
        ARRANGE -> Icon(ToolIcons.Tidy, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        // A size mark, not a dashed box: the dashed box is the Select mode's icon.
        "Layout" -> Text("W×H", color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
        "Appearance" -> RailGlyph(ToolIcons.Corners, tint)
        "Points" -> RailGlyph(ToolIcons.Points, tint)
        "Fill", "Color" -> Box(
            Modifier.size(24.dp).drawBehind {
                val r = size.minDimension / 2f
                if (swatch == null) {
                    drawCircle(tint, r - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                    drawLine(tint, Offset(size.width * 0.2f, size.height * 0.8f), Offset(size.width * 0.8f, size.height * 0.2f), 1.5.dp.toPx())
                } else {
                    drawCircle(Color(swatch.toInt()), r)
                    drawCircle(tint.copy(alpha = 0.35f), r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
                }
            },
        )
        "Border" -> Box(
            Modifier.size(24.dp).drawBehind {
                val w = 3.dp.toPx()
                val c = if (swatch == null) tint.copy(alpha = 0.5f) else Color(swatch.toInt())
                drawRoundRect(c, Offset(w / 2f, w / 2f), Size(size.width - w, size.height - w), CornerRadius(4.dp.toPx()), style = Stroke(w))
                if (swatch == null) drawLine(tint, Offset(0f, size.height), Offset(size.width, 0f), 1.5.dp.toPx())
            },
        )
        "Line" -> Box(
            Modifier.size(24.dp).drawBehind {
                val c = if (swatch == null) tint else Color(swatch.toInt())
                drawLine(c, Offset(size.width * 0.15f, size.height * 0.85f), Offset(size.width * 0.85f, size.height * 0.15f), 3.dp.toPx())
            },
        )
        "Typography" -> Text("Aa", color = tint, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        "Photo" -> RailGlyph(ToolIcons.Crop, tint)
        "Frame" -> RailGlyph(ToolIcons.Frame, tint)
        "Tool" -> RailGlyph(ToolIcons.Draw, tint)
        "Locked" -> RailGlyph(ToolIcons.Lock, tint)
        STOP_DRAWING -> Box(
            Modifier.size(24.dp).drawBehind {
                // Light red, so it reads as the way out of drawing.
                val red = Color(0xFFFF8A80)
                val r = size.minDimension / 2f
                drawCircle(red, r - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                val q = r * 0.42f
                drawRoundRect(red, Offset(center.x - q, center.y - q), Size(q * 2, q * 2), CornerRadius(2.dp.toPx()))
            },
        )
        else -> Text(s.title.take(1), color = tint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RailGlyph(icon: ImageVector, tint: Color) = Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))

/** The name of the icon a section gets in a focused panel's top row. */
private fun headerIcon(title: String): ImageVector? = when (title) {
    "Appearance" -> ToolIcons.Corners
    "Points" -> ToolIcons.Points
    "Photo" -> ToolIcons.Crop
    "Frame" -> ToolIcons.Frame
    "Tool" -> ToolIcons.Draw
    else -> null
}

/** One section on its own beside the rail: a back arrow and its name on top, then its rows. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusPanel(
    editor: BoardEditor,
    section: PropSection,
    openScreen: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Set against the screen's edge, in the rail's place: rounded on the board's side only. */
    edge: Boolean = false,
    /** The rail's motion, when it moves the panel. */
    motion: PanelLook? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val numbers = section.rows.filterIsInstance<NumberRow>().map { it.number.name }
    var editing by remember(section.title) { mutableStateOf<String?>(null) }
    val shape = if (edge) RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp) else RoundedCornerShape(24.dp)
    val hd = if (motion != null) Modifier.graphicsLayer { alpha = cl(motion.header()) } else Modifier
    Box(
        modifier
            .width(panelWidth(openScreen))
            .semantics(mergeDescendants = false) { isTraversalGroup = true }
            // Like a surface: touches on the panel stay on the panel.
            .pointerInput(Unit) {},
    ) {
        // The panel's container. Moving with the rail, it grows out of the tapped icon's button into
        // the full panel (Material's container transform), and only it stretches, never the rows.
        val r24 = with(LocalDensity.current) { 24.dp.toPx() }
        Box(
            Modifier
                .matchParentSize()
                .layout { m, c ->
                    val w = c.maxWidth
                    val h = c.maxHeight
                    val f = motion?.let { panelFrame(it, w.toFloat(), h.toFloat()) }
                    val p = m.measure(
                        if (f == null) Constraints.fixed(w, h)
                        else Constraints.fixed(f.width.roundToInt().coerceAtLeast(1), f.height.roundToInt().coerceAtLeast(1)),
                    )
                    layout(w, h) { p.place(f?.left?.roundToInt() ?: 0, f?.top?.roundToInt() ?: 0) }
                }
                .graphicsLayer {
                    if (motion != null) {
                        val g = motion.grow()
                        if (motion.from() == null && g < 0.999f) alpha = 0f
                        val st = motion.stretch()
                        scaleX = st
                        scaleY = 1f / st
                        transformOrigin = TransformOrigin(1f, 0.5f)
                        // Round like the icon's button at first, then the panel's own corners.
                        val e = if (edge) lerpF(r24, 0f, cl(g)) else r24
                        this.shape = RoundedCornerShape(topStart = r24, bottomStart = r24, topEnd = e, bottomEnd = e)
                    } else {
                        this.shape = shape
                    }
                    shadowElevation = 6.dp.toPx()
                    clip = true
                }
                .background(scheme.surfaceContainerLow),
        )
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
        Column(
            Modifier
                .heightIn(max = 640.dp)
                .then(
                    if (motion == null) Modifier.clip(shape) else Modifier.graphicsLayer {
                        // What's on the panel shows only inside the growing container.
                        val f = panelFrame(motion, size.width, size.height)
                        if (motion.from() == null && motion.grow() < 0.999f) alpha = 0f
                        val e = if (edge) lerpF(r24, 0f, cl(motion.grow())) else r24
                        this.shape = FrameShape(f, r24, e)
                        clip = true
                    },
                ),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 2.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = if (motion != null) {
                        // The back arrow swaps in for the section's icon: it fades and grows in.
                        Modifier.graphicsLayer {
                            val b = motion.back()
                            alpha = cl(b)
                            scaleX = 0.8f + 0.2f * b
                            scaleY = 0.8f + 0.2f * b
                        }
                    } else {
                        Modifier
                    },
                ) {
                    Icon(ToolIcons.BackArrow, contentDescription = if (edge) "Back to style rail" else "Close ${section.title}")
                }
                headerIcon(section.title)?.let {
                    Icon(it, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = hd.padding(end = 6.dp).size(18.dp))
                }
                Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = hd.weight(1f))
                // The section's own buttons, like + to add a border, sit at the end of the top row.
                for (a in section.actions) {
                    Box(
                        hd
                            .size(PANEL_TAP)
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(enabled = a.enabled, role = Role.Button, onClick = a.onClick)
                            .semantics { contentDescription = a.description },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (a.icon != null) Icon(a.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                        else Text(a.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            HorizontalDivider(hd, color = scheme.outlineVariant.copy(alpha = 0.5f))
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SectionBody(
                    editor, section, openScreen, numbers, editing, { editing = it }, inline = true,
                    rowMod = motion?.let { m ->
                        { k ->
                            Modifier.graphicsLayer {
                                // Rows only fade, never bounce or slide (Material's clean fades).
                                alpha = cl(m.row(k))
                            }
                        }
                    },
                )
            }
        }
        }
    }
}

/** How the rail's motion moves the rail: lambdas read only while drawing, so frames never rebuild it. */
class RailLook(
    val railAt: (Offset) -> Unit,
    val slotAt: (String, Offset) -> Unit,
    val shift: (String) -> Offset,
    val alpha: (String) -> Float,
    /** For the rail's height: the outline's strength, then its top and bottom. */
    val capsule: (Float) -> FloatArray,
    /** The highlight's middle (from the rail's top), its height, and its strength; null for none. */
    val highlight: () -> Triple<Float, Float, Float>?,
)

/** How the rail's motion moves a small panel: its container, back arrow, header and rows. */
class PanelLook(
    /** How far the container has grown out of the tapped icon, 0 to 1 (a touch past with the spring). */
    val grow: () -> Float = { 1f },
    /** The tapped icon's button in the panel's own space, where the container starts; null if not known yet. */
    val from: () -> Rect? = { null },
    /** Stretch along the growth; 1 for none. */
    val stretch: () -> Float = { 1f },
    /** The back arrow, 0 (gone, at 80% size) to 1. */
    val back: () -> Float = { 1f },
    /** The header's title, icon and buttons. */
    val header: () -> Float = { 1f },
    /** How far each row has faded in, from 0 to 1. */
    val row: (Int) -> Float = { 1f },
)

/** The container's rect inside a panel of [w] by [h]: from the icon's button to the whole panel. */
internal fun panelFrame(m: PanelLook, w: Float, h: Float): Rect {
    val full = Rect(0f, 0f, w, h)
    val a = m.from() ?: return full
    val g = m.grow()
    return Rect(lerpF(a.left, full.left, g), lerpF(a.top, full.top, g), lerpF(a.right, full.right, g), lerpF(a.bottom, full.bottom, g))
}

/** A rounded rect at [r] (not filling the layer), [start] corners on the left and [end] on the right. */
private class FrameShape(val r: Rect, val start: Float, val end: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(
            RoundRect(
                r.left, r.top, r.right, r.bottom,
                topLeftCornerRadius = CornerRadius(start), topRightCornerRadius = CornerRadius(end),
                bottomRightCornerRadius = CornerRadius(end), bottomLeftCornerRadius = CornerRadius(start),
            ),
        )
}
