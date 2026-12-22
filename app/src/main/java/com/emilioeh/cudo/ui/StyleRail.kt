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
        // A size mark, not a dashed box: the dashed box is the Select mode's icon.
        "Layout" -> Text("W×H", color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
        "Appearance" -> RailGlyph(ToolIcons.Corners, tint)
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
        else -> Text(s.title.take(1), color = tint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RailGlyph(icon: ImageVector, tint: Color) = Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))

/** The name of the icon a section gets in a focused panel's top row. */
private fun headerIcon(title: String): ImageVector? = when (title) {
    "Appearance" -> ToolIcons.Corners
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
    Box(
        modifier
            .width(panelWidth(openScreen))
            .semantics(mergeDescendants = false) { isTraversalGroup = true }
            // Like a surface: touches on the panel stay on the panel.
            .pointerInput(Unit) {},
    ) {
        // The panel's shape: only it squashes and stretches, never the rows on it.
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val sx = motion?.scaleX?.invoke() ?: 1f
                    scaleX = sx
                    scaleY = motion?.scaleY?.invoke() ?: 1f
                    transformOrigin = TransformOrigin(1f, 0.5f)
                    shadowElevation = 6.dp.toPx()
                    this.shape = shape
                    clip = true
                }
                .background(scheme.surfaceContainerLow),
        )
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
        Column(Modifier.heightIn(max = 640.dp).clip(shape)) {
            Row(Modifier.fillMaxWidth().padding(start = 2.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = if (motion != null) {
                        Modifier
                            .onGloballyPositioned { motion.backAt(it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)) }
                            .graphicsLayer { alpha = motion.backAlpha() }
                    } else {
                        Modifier
                    },
                ) {
                    Icon(ToolIcons.BackArrow, contentDescription = if (edge) "Back to style rail" else "Close ${section.title}")
                }
                headerIcon(section.title)?.let {
                    Icon(it, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                }
                Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                // The section's own buttons, like + to add a border, sit at the end of the top row.
                for (a in section.actions) {
                    Box(
                        Modifier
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
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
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
                                val r = m.row(k)
                                alpha = cl(r * 1.8f)
                                translationX = (1f - r) * 20.dp.toPx()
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

/** How the rail's motion moves a small panel's shape and its back arrow. */
class PanelLook(
    val scaleX: () -> Float,
    val scaleY: () -> Float,
    val backAt: (Offset) -> Unit,
    val backAlpha: () -> Float,
    /** How far each row has come in, from 0 to 1 (and a touch past with the spring). */
    val row: (Int) -> Float = { 1f },
)
