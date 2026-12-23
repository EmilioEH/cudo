package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.ItemKind
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.max
import kotlin.math.min

/**
 * A small map of the whole board with a box for what's on screen. Tap or drag on it to move the
 * view there.
 */
@Composable
fun MiniMap(
    editor: BoardEditor,
    modifier: Modifier = Modifier,
    mapW: Dp = 150.dp,
    mapH: Dp = 104.dp,
    collapsed: Boolean = false,
    onCollapse: (Boolean) -> Unit = {},
    framesOpen: Boolean = false,
    onFrames: (() -> Unit)? = null,
    alignEnd: Boolean = false,
) {
    // Folding: the map's box shrinks into the pill on the rail's spring; the map fades out early
    // and the pill's buttons fade in at the end. Unfolding is the same, backwards.
    val chromeColors = LocalCanvasColors.current
    val corner by androidx.compose.animation.core.animateDpAsState(if (collapsed) 22.dp else 16.dp, androidx.compose.animation.core.spring(PANEL_DAMPING, PANEL_STIFFNESS), label = "map corner")
    // One box that changes size, so the map visibly folds into the pill instead of vanishing.
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = RoundedCornerShape(corner),
        color = chromeColors.chrome,
        border = androidx.compose.foundation.BorderStroke(1.dp, chromeColors.chromeBorder),
        shadowElevation = 3.dp,
    ) {
    androidx.compose.animation.AnimatedContent(
        targetState = collapsed,
        transitionSpec = {
            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150, delayMillis = 90)) togetherWith
                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(90)) using
                androidx.compose.animation.SizeTransform(clip = true) { _, _ ->
                    androidx.compose.animation.core.spring(PANEL_DAMPING, PANEL_STIFFNESS, androidx.compose.ui.unit.IntSize.VisibilityThreshold)
                }
        },
        contentAlignment = if (alignEnd) Alignment.BottomEnd else Alignment.BottomStart,
        label = "map",
    ) { folded ->
        if (folded) {
            MapPill(editor, onOpen = { onCollapse(false) }, framesOpen = framesOpen, onFrames = onFrames)
        } else {
            FullMap(editor, Modifier, mapW, mapH, onCollapse, framesOpen, onFrames)
        }
    }
    }
}

@Composable
private fun FullMap(
    editor: BoardEditor,
    modifier: Modifier,
    mapW: Dp,
    mapH: Dp,
    onCollapse: (Boolean) -> Unit,
    framesOpen: Boolean,
    onFrames: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalCanvasColors.current
    // Read the camera so the map follows the view.
    editor.camera.value
    val items = editor.items
    val view = editor.viewBounds()
    val board = editor.extent()
    // The map shows the board and the view together, with a little room around them.
    val l0 = min(board?.get(0) ?: view[0], view[0])
    val t0 = min(board?.get(1) ?: view[1], view[1])
    val r0 = max(board?.get(2) ?: view[2], view[2])
    val b0 = max(board?.get(3) ?: view[3], view[3])
    val pad = max(r0 - l0, b0 - t0) * 0.06f
    val l = l0 - pad
    val t = t0 - pad
    val w = (r0 - l0) + pad * 2
    val h = (b0 - t0) + pad * 2

    Chrome(modifier, shape = RoundedCornerShape(16.dp)) {
      Column {
        Box(Modifier.size(width = mapW, height = mapH)) {
            Canvas(
                Modifier
                    .size(width = mapW, height = mapH)
                    .semantics { contentDescription = "Mini map. Tap to move the view there" }
                    .pointerInput(l, t, w, h) {
                        fun go(at: Offset) {
                            val s = min(size.width / w, size.height / h)
                            val ox = (size.width - w * s) / 2f
                            val oy = (size.height - h * s) / 2f
                            editor.lookAt(l + (at.x - ox) / s, t + (at.y - oy) / s)
                        }
                        detectTapGestures { go(it) }
                    }
                    .pointerInput(l, t, w, h) {
                        detectDragGestures { change, _ ->
                            val s = min(size.width / w, size.height / h)
                            val ox = (size.width - w * s) / 2f
                            val oy = (size.height - h * s) / 2f
                            editor.lookAt(l + (change.position.x - ox) / s, t + (change.position.y - oy) / s)
                        }
                    },
            ) {
                if (w <= 0f || h <= 0f) return@Canvas
                val s = min(size.width / w, size.height / h)
                val ox = (size.width - w * s) / 2f
                val oy = (size.height - h * s) / 2f
                fun x(v: Float) = ox + (v - l) * s
                fun y(v: Float) = oy + (v - t) * s
                val hid = com.emilioeh.cudo.model.hiddenIds(items)
                for (item in items) {
                    if (item.id in hid) continue
                    val bb = item.bounds()
                    val color = when (item.kind) {
                        ItemKind.Frame -> scheme.outline
                        ItemKind.Photo -> scheme.secondary
                        else -> scheme.primary.copy(alpha = 0.55f)
                    }
                    val topLeft = Offset(x(bb[0]), y(bb[1]))
                    val box = Size(max(2f, (bb[2] - bb[0]) * s), max(2f, (bb[3] - bb[1]) * s))
                    if (item.kind == ItemKind.Frame) {
                        drawRect(color, topLeft, box, style = Stroke(1.dp.toPx()))
                    } else {
                        drawRect(color, topLeft, box)
                    }
                }
                val viewAt = Offset(x(view[0]), y(view[1]))
                val viewSize = Size((view[2] - view[0]) * s, (view[3] - view[1]) * s)
                drawRect(colors.chromeContent.copy(alpha = 0.08f), viewAt, viewSize)
                drawRect(colors.chromeContent, viewAt, viewSize, style = Stroke(1.5.dp.toPx()))
            }
        }
        // Zoom back to 100%, or fit the whole board on screen.
        Row(Modifier.width(mapW).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button) { editor.camera.value = editor.camera.value.withZoom(1f) }
                    .semantics { contentDescription = "Zoom ${editor.camera.value.zoomPercent}%, tap for 100%" },
                contentAlignment = Alignment.Center,
            ) {
                Text("${editor.camera.value.zoomPercent}%", style = MaterialTheme.typography.labelLarge, color = colors.chromeContent)
            }
            Box(Modifier.width(1.dp).height(20.dp).background(colors.chromeBorder))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button) { editor.fitBoard() }
                    .semantics { contentDescription = "Fit board" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(ToolIcons.FitAll, contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.chromeContent)
            }
            if (onFrames != null) {
                Box(Modifier.width(1.dp).height(20.dp).background(colors.chromeBorder))
                FramesButton(framesOpen, onFrames, Modifier.weight(1f).fillMaxHeight())
            }
            Box(Modifier.width(1.dp).height(20.dp).background(colors.chromeBorder))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button) { onCollapse(true) }
                    .semantics { contentDescription = "Hide map" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(ToolIcons.Collapse, contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.chromeContent)
            }
        }
      }
    }
}

/** The map folded away: the zoom level, which brings the map back, and fit. */
@Composable
private fun MapPill(editor: BoardEditor, onOpen: () -> Unit, framesOpen: Boolean, onFrames: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = LocalCanvasColors.current
    Chrome(modifier, shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onOpen)
                    .semantics { contentDescription = "Show map, zoom ${editor.camera.value.zoomPercent}%" }
                    .padding(start = 14.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(ToolIcons.Map, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.chromeContent)
                Text(
                    "${editor.camera.value.zoomPercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.chromeContent,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Box(Modifier.width(1.dp).height(20.dp).background(colors.chromeBorder))
            Box(
                Modifier
                    .width(48.dp)
                    .fillMaxHeight()
                    .clickable(role = Role.Button) { editor.fitBoard() }
                    .semantics { contentDescription = "Fit board" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(ToolIcons.FitAll, contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.chromeContent)
            }
            if (onFrames != null) {
                Box(Modifier.width(1.dp).height(20.dp).background(colors.chromeBorder))
                FramesButton(framesOpen, onFrames, Modifier.width(48.dp).fillMaxHeight())
            }
        }
    }
}

/** Opens and closes the frame strip, which grows out of the map. */
@Composable
private fun FramesButton(open: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (open) "Hide frame strip" else "Frame strip" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(if (open) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ToolIcons.Frame, contentDescription = null, modifier = Modifier.size(20.dp), tint = if (open) scheme.onSecondaryContainer else colors.chromeContent)
        }
    }
}

/**
 * Under the map, where the thumb rests: Select or Pan, then undo and redo. Select picks and moves
 * items, and empty board moves the board; Pan only moves the board.
 */
@Composable
fun ToolDock(editor: BoardEditor, modifier: Modifier = Modifier, onMagnet: () -> Unit = { editor.switchSnapping(!editor.snapping) }) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    Chrome(modifier, shape = RoundedCornerShape(24.dp)) {
        Row(Modifier.height(48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable
            fun Choice(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, on: Boolean, onClick: () -> Unit) {
                Box(
                    Modifier
                        .size(width = 48.dp, height = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (on) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(20.dp))
                        .clickable(role = Role.Button, onClick = onClick)
                        .semantics {
                            contentDescription = description
                            selected = on
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = if (on) scheme.onSecondaryContainer else colors.chromeContent)
                }
            }
            ModeButton(editor)
            Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(22.dp).background(colors.chromeBorder))
            // The magnet: snapping to the dots and to other items, on or off. It stays as you leave it.
            Box(
                Modifier
                    .size(width = 48.dp, height = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(role = Role.Button, onClick = onMagnet)
                    .semantics {
                        contentDescription = if (editor.snapping) "Snapping on, tap to turn off" else "Snapping off, tap to turn on"
                        selected = editor.snapping
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (editor.snapping) ToolIcons.Magnet else ToolIcons.MagnetOff,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = if (editor.snapping) scheme.primary else colors.chromeContent.copy(alpha = 0.6f),
                )
            }
            Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(22.dp).background(colors.chromeBorder))
            @Composable
            fun Step(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
                Box(
                    Modifier
                        .size(width = 48.dp, height = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = colors.chromeContent.copy(alpha = if (enabled) 1f else 0.35f))
                }
            }
            Step(ToolIcons.Undo, "Undo", editor.canUndo) { editor.undo() }
            Step(ToolIcons.Redo, "Redo", editor.canRedo) { editor.redo() }
        }
    }
}

/** How each mode shows in the stack: its icon, its name and what it does. */
private fun modeIcon(m: com.emilioeh.cudo.edit.BoardMode) = when (m) {
    com.emilioeh.cudo.edit.BoardMode.Cudo -> ToolIcons.Select
    com.emilioeh.cudo.edit.BoardMode.Select -> ToolIcons.Marquee
    com.emilioeh.cudo.edit.BoardMode.Pan -> ToolIcons.Hand
}

private fun modeHelp(m: com.emilioeh.cudo.edit.BoardMode) = when (m) {
    com.emilioeh.cudo.edit.BoardMode.Cudo -> "Move and tap to pick"
    com.emilioeh.cudo.edit.BoardMode.Select -> "Drag a box to pick"
    com.emilioeh.cudo.edit.BoardMode.Pan -> "Move the board only"
}

/**
 * One button for the three ways one finger works. It shows the mode in use; a tap opens the three
 * stacked above it, and picking one closes the stack.
 */
@Composable
private fun ModeButton(editor: BoardEditor) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .size(width = 56.dp, height = 40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(scheme.secondaryContainer, RoundedCornerShape(20.dp))
                .clickable(role = Role.Button) { open = !open }
                .semantics { contentDescription = "Mode: ${editor.mode.name}, tap to change" },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The picked mode's icon swaps with a fade and a small scale, like the rail's icons.
                androidx.compose.animation.AnimatedContent(
                    targetState = editor.mode,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150, delayMillis = 75)) +
                            androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(150, delayMillis = 75), initialScale = 0.8f)) togetherWith
                            (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(75)) +
                                androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(75), targetScale = 0.8f))
                    },
                    label = "mode icon",
                ) { m -> Icon(modeIcon(m), contentDescription = null, modifier = Modifier.size(22.dp), tint = scheme.onSecondaryContainer) }
                Icon(ToolIcons.ChevronUp, contentDescription = null, modifier = Modifier.size(12.dp), tint = scheme.onSecondaryContainer)
            }
        }
        // The three choices grow up out of the button; the one nearest the thumb fades in first.
        var lingering by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        val reveal = rememberReveal(open) { lingering = false }
        androidx.compose.runtime.LaunchedEffect(open) { if (open) lingering = true }
        if (open || lingering) {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.ui.window.Popup(
                alignment = Alignment.BottomStart,
                offset = androidx.compose.ui.unit.IntOffset(with(d) { (-4).dp.roundToPx() }, with(d) { (-52).dp.roundToPx() }),
                onDismissRequest = { open = false },
                properties = androidx.compose.ui.window.PopupProperties(focusable = open),
            ) {
                Chrome(Modifier.reveal(reveal, { 0.08f }, { 1f }, corner = 20.dp), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(6.dp).width(IntrinsicSize.Max)) {
                        val modes = com.emilioeh.cudo.edit.BoardMode.entries
                        for ((k, m) in modes.withIndex()) {
                            val on = m == editor.mode
                            Row(
                                Modifier
                                    .graphicsLayer { alpha = reveal.row(modes.size - 1 - k) }
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (on) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable(role = Role.Button) {
                                        editor.switchMode(m)
                                        open = false
                                    }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "${m.name}: ${modeHelp(m)}"
                                        selected = on
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val tint = if (on) scheme.onSecondaryContainer else colors.chromeContent
                                Icon(modeIcon(m), contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
                                Column(Modifier.padding(start = 12.dp, end = 8.dp)) {
                                    Text(m.name, style = MaterialTheme.typography.labelLarge, color = tint)
                                    Text(modeHelp(m), style = MaterialTheme.typography.bodySmall, color = tint.copy(alpha = 0.75f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
