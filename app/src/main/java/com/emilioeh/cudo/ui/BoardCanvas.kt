package com.emilioeh.cudo.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Camera
import kotlin.math.floor

/** How close to the view's edge, in dp, a dragged item starts taking the board along. */
private const val EDGE_ZONE_DP = 56f

/** The fastest the board moves under a dragged item at the very edge, in dp per frame. */
private const val EDGE_SPEED_DP = 14f

/** Board grid spacing in board units (dp at 100% zoom). */
const val GRID_STEP = 24f

private enum class Start { Tap, Drag, Multi, LongPress }

/**
 * The board: dot paper with its items. One finger uses the tool in hand (or draws a selection
 * box when it starts on empty paper), two fingers move and zoom, and a long press picks up any
 * item, locked ones too.
 */
@Composable
fun BoardCanvas(
    editor: BoardEditor,
    painter: ItemPainter,
    modifier: Modifier = Modifier,
    /** Called on a tap before the board acts on it; true means the tap closed something open and goes no further. */
    onTap: () -> Boolean = { false },
) {
    val colors = LocalCanvasColors.current
    val density = LocalDensity.current.density
    // Arranged items glide to their new places; the board already has them there.
    val stage = remember(editor) { FlyStage() }
    val calm = rememberReduceMotion()
    val flight = editor.flight
    // Sent off before this frame draws, so nothing shows at its new place first.
    if (flight != null && !calm && stage.sent !== flight) stage.send(flight, flight.from, editor.items, flight.leads)
    androidx.compose.runtime.LaunchedEffect(flight) {
        if (flight == null) return@LaunchedEffect
        var last = -1L
        while (!calm && stage.busy) {
            androidx.compose.runtime.withFrameNanos { t ->
                val ms = if (last < 0L) 0f else ((t - last) / 1e6f).coerceIn(0f, 34f)
                last = t
                stage.step(ms, editor.camera.value.zoom)
            }
        }
        if (editor.flight === flight) editor.flight = null
    }
    val labels = rememberTextMeasurer(cacheSize = 16)
    // Read out to screen readers (and tests): changes only when the whole percent does.
    val zoomPct by remember(editor) { derivedStateOf { kotlin.math.round(editor.camera.value.zoom * 100f).toInt() } }
    val tapFirst by androidx.compose.runtime.rememberUpdatedState(onTap)
    // A small tick each time a dragged item lines up with another one.
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.runtime.LaunchedEffect(editor.snapTicks) {
        if (editor.snapTicks > 0) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
    }
    // A two-finger tap undoes a moment later, unless a second one follows to fit the board.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pendingUndo = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    fun undoNow() {
        val job = pendingUndo[0] ?: return
        pendingUndo[0] = null
        if (job.isActive) {
            job.cancel()
            editor.fingerUndo()
        }
    }
    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged { editor.viewport(it.width.toFloat(), it.height.toFloat(), density) }
            .pointerInput(editor) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (editor.colorPick != null) undoNow()
                    if (editor.colorPick != null) {
                        // The eyedropper: what's under the finger, from a still picture of the board.
                        val w = size.width.coerceAtLeast(1)
                        val h = size.height.coerceAtLeast(1)
                        val still = ImageBitmap(w, h)
                        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(still), Size(w.toFloat(), h.toFloat())) {
                            drawScene(editor, painter, colors.background, colors.dot, stage, picks = false)
                        }
                        val pixels = still.asAndroidBitmap()
                        fun at(p: Offset): Long {
                            val x = p.x.toInt().coerceIn(0, w - 1)
                            val y = p.y.toInt().coerceIn(0, h - 1)
                            return pixels.getPixel(x, y).toLong() and 0xFFFFFFFFL
                        }
                        down.consume()
                        editor.colorPickAt(down.position.x, down.position.y, at(down.position))
                        while (true) {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull { it.id == down.id }
                            if (c == null || !c.pressed) break
                            c.consume()
                            editor.colorPickAt(c.position.x, c.position.y, at(c.position))
                        }
                        editor.finishColorPick()
                        return@awaitEachGesture
                    }
                    val slop = viewConfiguration.touchSlop
                    val start = down.position
                    var last = start
                    var fingers = 1
                    val how = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val ev = awaitPointerEvent()
                            fingers = ev.changes.count { it.pressed }
                            if (fingers >= 2) return@withTimeoutOrNull Start.Multi
                            val c = ev.changes.firstOrNull { it.id == down.id }
                            if (c == null || !c.pressed) {
                                c?.consume()
                                return@withTimeoutOrNull Start.Tap
                            }
                            if ((c.position - start).getDistance() > slop) return@withTimeoutOrNull Start.Drag
                        }
                        @Suppress("UNREACHABLE_CODE")
                        Start.Tap
                    } ?: Start.LongPress

                    // Anything but more fingers settles a waiting undo first, so the steps stay in order.
                    if (how != Start.Multi) undoNow()
                    when (how) {
                        Start.Tap -> if (!tapFirst()) editor.tap(start.x, start.y)
                        Start.LongPress -> {
                            editor.longPress(start.x, start.y)
                            waitForAllUp()
                            editor.longPressEnded()
                        }
                        Start.Multi -> when (transformLoop(editor, tapFrom = down, fingers = fingers)) {
                            2 -> {
                                val waiting = pendingUndo[0]
                                if (waiting != null && waiting.isActive) {
                                    waiting.cancel()
                                    pendingUndo[0] = null
                                    editor.fitBoard()
                                } else {
                                    pendingUndo[0] = scope.launch {
                                        delay(TWO_FINGER_DOUBLE_TAP_MS)
                                        pendingUndo[0] = null
                                        editor.fingerUndo()
                                    }
                                }
                            }
                            3 -> {
                                undoNow()
                                editor.fingerRedo()
                            }
                            else -> undoNow()
                        }
                        Start.Drag -> {
                            editor.dragStart(start.x, start.y)
                            // Near the edge of the view, a dragged item takes the board along with it.
                            val edge = EDGE_ZONE_DP * density
                            fun edgeScroll(p: Offset) {
                                if (!editor.dragScrolls) return
                                fun push(at: Float, size: Float): Float = when {
                                    at < edge -> (edge - at) / edge
                                    at > size - edge -> -(at - (size - edge)) / edge
                                    else -> 0f
                                }
                                val vx = push(p.x, size.width.toFloat())
                                val vy = push(p.y, size.height.toFloat())
                                if (vx == 0f && vy == 0f) return
                                val step = EDGE_SPEED_DP * density
                                editor.scrollBy(vx.coerceIn(-1f, 1f) * step, vy.coerceIn(-1f, 1f) * step)
                                editor.dragTo(p.x, p.y, 0f, 0f)
                            }
                            while (true) {
                                val ev = withTimeoutOrNull(16L) { awaitPointerEvent() }
                                if (ev == null) {
                                    edgeScroll(last)
                                    continue
                                }
                                if (ev.changes.count { it.pressed } >= 2) {
                                    editor.dragCancel()
                                    transformLoop(editor)
                                    break
                                }
                                val c = ev.changes.firstOrNull { it.id == down.id }
                                if (c == null || !c.pressed) {
                                    editor.dragEnd()
                                    break
                                }
                                val delta = c.position - last
                                last = c.position
                                c.consume()
                                editor.dragTo(c.position.x, c.position.y, delta.x, delta.y)
                                edgeScroll(c.position)
                            }
                        }
                    }
                }
            }
            .semantics {
                contentDescription = "Board"
                stateDescription = "Zoom ${zoomPct}%"
            },
    ) {
        drawScene(editor, painter, colors.background, colors.dot, stage)
        editor.snapView?.let { drawSnap(editor, it, labels) }
        val top = Loupe.TOP_ROOM_DP * density
        editor.loupe?.let { (fx, fy) ->
            val target = editor.loupeTarget?.let { (tx, ty) -> Offset(tx, ty) } ?: Offset(fx, fy)
            val center = Loupe.place(fx, fy, size.width, size.height, density, top = top)
            drawLoupe(target, center, colors.background) { drawScene(editor, painter, colors.background, colors.dot, stage, picks = editor.colorPick == null) }
            editor.pickedColor?.let { c ->
                // The eyedropper's color, as a ring around the magnifier.
                val r = Loupe.RADIUS_DP * density
                drawCircle(Color(c), radius = r + 7f * density, center = center, style = Stroke(9f * density))
                drawCircle(Color.White, radius = r + 11.5f * density, center = center, style = Stroke(1.5f * density))
            }
        }
        editor.readout?.let { r ->
            val center = Loupe.place(r.x, r.y, size.width, size.height, density, top = top)
            drawReadout(labels, r.text, center, below = if (editor.loupe != null) Loupe.RADIUS_DP * density else 0f, top = top)
        }
    }
}

/** Everything on the board: dot paper, items, and what shows which items are picked. */
private fun DrawScope.drawScene(editor: BoardEditor, painter: ItemPainter, background: Color, dot: Color, stage: FlyStage, picks: Boolean = true) {
    val cam = editor.camera.value
    drawRect(background)
    drawDots(cam, dot, density, editor.gridStep)
    painter.photos?.version // draws again when a picture finishes loading
    Fonts.generation // draws again when a downloaded font arrives
    val crop = editor.cropView()
    with(painter) {
        stage.frame // draws again while things are in flight
        drawBoard(stage.shown(editor.items), cam, density, hideTextOf = editor.editingId, crop = crop, croppingId = editor.croppingId, flying = stage.flying)
    }
    if (crop != null) {
        val corners = crop.second.corners().map { (x, y) -> editor.screenX(x) to editor.screenY(y) }
        drawCropFrame(corners, editor.cropHandles().map { it.first })
    } else if (picks && stage.outlines > 0.01f) {
        // The outlines fade out while arranged things move, and back in as they land.
        val fading = stage.outlines < 0.99f
        if (fading) {
            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint().apply { alpha = stage.outlines })
        }
        drawPicks(editor, stage)
        if (fading) drawContext.canvas.restore()
    }
    editor.attachHover?.let { id ->
        editor.items.firstOrNull { it.id == id }?.let { t ->
            drawAttachTarget(t.corners().map { (x, y) -> editor.screenX(x) to editor.screenY(y) })
        }
    }
    editor.selectBox?.let { b ->
        drawSelectBox(editor.screenX(b[0]), editor.screenY(b[1]), editor.screenX(b[2]), editor.screenY(b[3]))
    }
}

/** The outlines, handles and dots of what's picked. */
private fun DrawScope.drawPicks(editor: BoardEditor, stage: FlyStage) {
    val picked = if (stage.flying.isEmpty()) editor.picked else stage.shown(editor.items).filter { it.id in editor.selectedIds }
    val handles = editor.handles()
    val vertexDots = editor.vertexDots()
    // A group shows one box around it, not an outline per item.
    val grouped = editor.pickedGroup != null
    for (item in picked) {
        if (grouped || vertexDots.isNotEmpty()) break
        val shape = if (item.isLine) item.lineSamples() else item.corners()
        val corners = shape.map { (x, y) -> editor.screenX(x) to editor.screenY(y) }
        drawSelection(
            item,
            corners,
            if (picked.size == 1) handles else null,
            fitCorner = picked.size == 1 && item.kind == com.emilioeh.cudo.model.ItemKind.Frame,
        )
    }
    if (vertexDots.isNotEmpty()) drawVertexDots(vertexDots, editor.pickedVertex)
    drawConnectDots(editor.connectDots())
    if (picked.size > 1) {
        com.emilioeh.cudo.model.itemsBounds(picked)?.let { b ->
            drawGroupBox(
                editor.screenX(b[0]), editor.screenY(b[1]), editor.screenX(b[2]), editor.screenY(b[3]),
                grouped = editor.pickedGroup != null,
                corners = handles?.corners,
            )
        }
    }
}

private suspend fun AwaitPointerEventScope.waitForAllUp() {
    while (true) {
        val ev = awaitPointerEvent()
        ev.changes.forEach { it.consume() }
        if (ev.changes.none { it.pressed }) return
    }
}

/** How long after a two-finger tap a second one counts as a double tap that fits the board. */
private const val TWO_FINGER_DOUBLE_TAP_MS = 250L

/** Longest a two- or three-finger tap can take, from the first finger down to the last one up. */
private const val FINGER_TAP_MS = 400L

/**
 * Two or more fingers move and zoom the board. When the fingers started together ([tapFrom] is the
 * first one down) and all lift again quickly without moving, it was a tap instead: two fingers
 * undo, three redo. Anything that moves or zooms stays a pinch. Returns how many fingers tapped, or 0.
 */
private suspend fun AwaitPointerEventScope.transformLoop(editor: BoardEditor, tapFrom: PointerInputChange? = null, fingers: Int = 2): Int {
    val slop = viewConfiguration.touchSlop
    val starts = HashMap<PointerId, Offset>()
    tapFrom?.let { starts[it.id] = it.position }
    var moving = tapFrom == null
    var most = fingers
    while (true) {
        val ev: PointerEvent = awaitPointerEvent()
        for (c in ev.changes) if (c.pressed && c.id !in starts) starts[c.id] = c.position
        most = maxOf(most, ev.changes.count { it.pressed })
        if (!moving) {
            moving = ev.changes.any { c -> c.pressed && starts[c.id]?.let { (c.position - it).getDistance() > slop } == true }
        }
        if (ev.changes.none { it.pressed }) {
            if (!moving && tapFrom != null) {
                val took = ev.changes.maxOf { it.uptimeMillis } - tapFrom.uptimeMillis
                if (took <= FINGER_TAP_MS && most in 2..3) {
                    ev.changes.forEach { it.consume() }
                    return most
                }
            }
            ev.changes.forEach { it.consume() }
            editor.pinchEnded()
            return 0
        }
        if (moving) {
            val zoom = ev.calculateZoom()
            val pan = ev.calculatePan()
            val centroid = ev.calculateCentroid(useCurrent = true)
            if (centroid != Offset.Unspecified && (zoom != 1f || pan != Offset.Zero)) {
                editor.transform(centroid.x, centroid.y, pan.x, pan.y, zoom)
            }
        }
        ev.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
    }
}

/** A painter that lives as long as the screen, sharing its text cache. */
@Composable
fun rememberItemPainter(): ItemPainter {
    val resolver = androidx.compose.ui.platform.LocalFontFamilyResolver.current
    val density = LocalDensity.current
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    // A fresh text cache each time a downloaded font arrives, so text laid out with a
    // stand-in font is laid out again with the real one.
    val fonts = Fonts.generation
    val measurer = remember(resolver, density, direction, fonts) {
        androidx.compose.ui.text.TextMeasurer(resolver, density, direction, 64)
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val painter = remember { ItemPainter(measurer) }
    painter.useMeasurer(measurer)
    return painter.also { it.dark = dark }
}

private fun DrawScope.drawDots(cam: Camera, dotColor: Color, density: Float, grid: Float = GRID_STEP) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    // Skip every other dot when zoomed out, so the paper never turns into a gray haze, and let
    // the dots fade away as they thin out; far out there are none.
    val minGap = 12.dp.toPx()
    var step = grid
    var thinned = 1
    while (step * cam.zoom * density < minGap) {
        step *= 2f
        thinned *= 2
    }
    val fade = when {
        thinned <= 1 -> 1f
        thinned == 2 -> 0.7f
        thinned == 4 -> 0.4f
        else -> return
    }
    val color = dotColor.copy(alpha = dotColor.alpha * fade)

    val left = cam.toWorldX(0f, w, density)
    val right = cam.toWorldX(w, w, density)
    val top = cam.toWorldY(0f, h, density)
    val bottom = cam.toWorldY(h, h, density)
    val startX = floor(left / step) * step
    val startY = floor(top / step) * step

    val points = ArrayList<Offset>(((right - left) / step + 2).toInt() * ((bottom - top) / step + 2).toInt())
    var wx = startX
    while (wx <= right) {
        val sx = cam.toScreenX(wx, w, density)
        var wy = startY
        while (wy <= bottom) {
            points += Offset(sx, cam.toScreenY(wy, h, density))
            wy += step
        }
        wx += step
    }
    drawPoints(points, PointMode.Points, color, strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
}

/** Figma's red for lines that show alignment and distance. */
private val SnapRed = Color(0xFFF24822)

/** The pink for gaps that match each other. */
private val SnapPink = Color(0xFFE8318A)

/** The red guide lines and measured gaps over the board, each gap with its length on a small tag. */
private fun DrawScope.drawSnap(editor: BoardEditor, view: com.emilioeh.cudo.model.SnapView, labels: androidx.compose.ui.text.TextMeasurer) {
    val thin = 1.dp.toPx()
    view.target?.let { t ->
        val tl = Offset(editor.screenX(t[0]), editor.screenY(t[1]))
        val br = Offset(editor.screenX(t[2]), editor.screenY(t[3]))
        drawRect(SnapRed, tl, androidx.compose.ui.geometry.Size(br.x - tl.x, br.y - tl.y), style = Stroke(thin * 1.5f))
    }
    for (g in view.guides) {
        drawLine(SnapRed, Offset(editor.screenX(g.x1), editor.screenY(g.y1)), Offset(editor.screenX(g.x2), editor.screenY(g.y2)), thin)
    }
    val tick = 4.dp.toPx()
    for (g in view.gaps) {
        val color = if (g.equal) SnapPink else SnapRed
        val a = Offset(editor.screenX(g.x1), editor.screenY(g.y1))
        val b = Offset(editor.screenX(g.x2), editor.screenY(g.y2))
        drawLine(color, a, b, thin)
        val across = if (g.y1 == g.y2) Offset(0f, tick) else Offset(tick, 0f)
        drawLine(color, a - across, a + across, thin)
        drawLine(color, b - across, b + across, thin)
        val text = labels.measure(
            g.label,
            androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp), fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
        )
        val pad = Offset(5.dp.toPx(), 2.dp.toPx())
        val mid = (a + b) / 2f
        val tw = text.size.width + pad.x * 2
        val th = text.size.height + pad.y * 2
        // The tag sits on the middle of its line, however short the line is.
        val at = Offset(mid.x - tw / 2, mid.y - th / 2)
        drawRoundRect(color, at, androidx.compose.ui.geometry.Size(tw, th), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
        drawText(text, topLeft = at + pad)
    }
}
