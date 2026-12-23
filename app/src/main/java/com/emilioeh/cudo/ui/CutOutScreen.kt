package com.emilioeh.cudo.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.model.CutMask
import kotlin.math.min
import kotlin.math.roundToInt

/** The ways Cut out takes things away. */
enum class CutTool(val label: String, val hint: String) {
    Tap("Tap", "Tap what to remove. Pinch to zoom"),
    Circle("Circle", "Draw a loop around what to remove"),
    Brush("Brush", "Paint over what to remove"),
    BringBack("Bring back", "Paint over what to bring back"),
}

/** How wide the brush paints, on screen. */
private val BRUSH_RADIUS = 14.dp

/** How far the photo zooms in. */
private const val MAX_ZOOM = 8f

/**
 * Cut out: the photo opens with nothing removed. Tap takes away the whole thing you tap (tap it
 * again to bring it back), Circle takes away what's inside a loop, Brush paints bits away and
 * Bring back paints them back. Undo and redo sit at the top; Done adds the photo.
 */
@Composable
fun CutOutScreen(work: Bitmap, mask: CutMask, saving: Boolean, onClose: () -> Unit, onDone: () -> Unit) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    var tool by remember { mutableStateOf(CutTool.Tap) }
    var note by remember { mutableStateOf<String?>(null) }
    // Bumped on every change, so the picture draws again.
    var version by remember { mutableIntStateOf(0) }
    val shownPixels = remember(mask) { IntArray(mask.w * mask.h) }
    val shown = remember(mask) { Bitmap.createBitmap(mask.w, mask.h, Bitmap.Config.ARGB_8888) }
    val image = remember(mask, version) {
        mask.shown(shownPixels)
        shown.setPixels(shownPixels, 0, mask.w, 0, 0, mask.w, mask.h)
        shown.asImageBitmap()
    }
    val loop = remember { mutableStateListOf<Offset>() }
    var finger by remember { mutableStateOf<Offset?>(null) }
    // Pinch zoom on the photo, and where it has been moved to.
    var zoom by remember(mask) { mutableFloatStateOf(1f) }
    var panX by remember(mask) { mutableFloatStateOf(0f) }
    var panY by remember(mask) { mutableFloatStateOf(0f) }
    fun bump() {
        version = mask.version
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF15141B))) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(colors.chrome)
                        .clickable(enabled = !saving, role = Role.Button, onClick = onClose)
                        .semantics { contentDescription = "Close Cut out" },
                    contentAlignment = Alignment.Center,
                ) { Icon(ToolIcons.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                Text("Cut out", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 12.dp).weight(1f))
                IconButton(onClick = { mask.undo(); note = null; bump() }, enabled = mask.canUndo && !saving) {
                    Icon(ToolIcons.Undo, contentDescription = "Undo", tint = if (mask.canUndo) Color.White else Color.White.copy(alpha = 0.35f))
                }
                IconButton(onClick = { mask.redo(); note = null; bump() }, enabled = mask.canRedo && !saving) {
                    Icon(ToolIcons.Redo, contentDescription = "Redo", tint = if (mask.canRedo) Color.White else Color.White.copy(alpha = 0.35f))
                }
                TextButton(onClick = onDone, enabled = !saving && !mask.everythingRemoved) {
                    Text("Done", color = if (!mask.everythingRemoved) Color(0xFF9D8CF5) else Color.White.copy(alpha = 0.35f), fontWeight = FontWeight.SemiBold)
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(12.dp).clipToBounds(), contentAlignment = Alignment.Center) {
                val d = LocalDensity.current
                val boxW = with(d) { maxWidth.toPx() }
                val boxH = with(d) { maxHeight.toPx() }
                val scale = min(boxW / mask.w, boxH / mask.h)
                val pw = mask.w * scale
                val ph = mask.h * scale
                val left = (boxW - pw) / 2
                val top = (boxH - ph) / 2
                val brushPx = with(d) { BRUSH_RADIUS.toPx() }
                // Two fingers pinch and move the photo; one finger uses the tool.
                fun keepInView() {
                    zoom = zoom.coerceIn(1f, MAX_ZOOM)
                    if (zoom <= 1.01f) {
                        zoom = 1f
                        panX = 0f
                        panY = 0f
                        return
                    }
                    // Some of the photo always stays on screen.
                    val w = pw * zoom
                    val h = ph * zoom
                    panX = panX.coerceIn(-(left + w) + boxW * 0.25f, boxW * 0.75f - left)
                    panY = panY.coerceIn(-(top + h) + boxH * 0.25f, boxH * 0.75f - top)
                }
                // From the screen to the working copy's pixels.
                fun toImage(p: Offset) = Offset((p.x - left - panX) / (scale * zoom), (p.y - top - panY) / (scale * zoom))
                Box(
                    Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = "Photo to cut out" }
                        .pointerInput(tool, scale) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                if (saving) return@awaitEachGesture
                                val start = down.position
                                var last = start
                                var moved = false
                                var stroking = false
                                var pinched = false
                                loop.clear()
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.size >= 2) {
                                        // A second finger: whatever the first began is dropped, and the photo zooms.
                                        if (stroking) {
                                            mask.endStroke()
                                            mask.undo()
                                            stroking = false
                                            bump()
                                        }
                                        loop.clear()
                                        finger = null
                                        pinched = true
                                        val pz = ev.calculateZoom()
                                        val pan = ev.calculatePan()
                                        val c = ev.calculateCentroid(useCurrent = true)
                                        val before = zoom
                                        zoom = (zoom * pz).coerceIn(1f, MAX_ZOOM)
                                        val k = zoom / before
                                        // The spot between the fingers stays under them.
                                        panX = (c.x - left) - ((c.x - left) - panX) * k + pan.x
                                        panY = (c.y - top) - ((c.y - top) - panY) * k + pan.y
                                        keepInView()
                                        ev.changes.forEach { it.consume() }
                                        continue
                                    }
                                    val c = ev.changes.firstOrNull { it.id == down.id }
                                    if (c == null || !c.pressed) {
                                        if (pressed.isEmpty()) break
                                        continue
                                    }
                                    if (pinched) continue
                                    val p = c.position
                                    if ((p - start).getDistance() > viewConfiguration.touchSlop) moved = true
                                    when (tool) {
                                        CutTool.Circle -> {
                                            if (loop.isEmpty()) loop += start
                                            if ((p - last).getDistance() > 2f) loop += p
                                        }
                                        CutTool.Brush, CutTool.BringBack -> if (moved) {
                                            val back = tool == CutTool.BringBack
                                            val r = brushPx / (scale * zoom)
                                            if (!stroking) {
                                                mask.startStroke()
                                                val s0 = toImage(start)
                                                mask.brush(s0.x, s0.y, r, back)
                                                stroking = true
                                            }
                                            val a = toImage(last)
                                            val b = toImage(p)
                                            mask.brushLine(a.x, a.y, b.x, b.y, r, back)
                                            bump()
                                        }
                                        CutTool.Tap -> Unit
                                    }
                                    finger = p
                                    last = p
                                    c.consume()
                                }
                                finger = null
                                if (pinched) {
                                    loop.clear()
                                    return@awaitEachGesture
                                }
                                when (tool) {
                                    CutTool.Tap -> if (!moved) {
                                        val q = toImage(start)
                                        val r = mask.tap(q.x.toInt(), q.y.toInt())
                                        if (r != null) {
                                            val what = if (r.background) "Background" else "That part"
                                            note = if (r.broughtBack) "$what brought back" else "$what removed. Tap it again to bring it back"
                                            bump()
                                        }
                                    }
                                    CutTool.Circle -> {
                                        val n = if (loop.size >= 3) mask.lasso(loop.map { val q = toImage(it); q.x to q.y }) else 0
                                        note = if (n > 0) "Removed what you circled" else "Draw a bigger loop around what to remove"
                                        loop.clear()
                                        bump()
                                    }
                                    CutTool.Brush, CutTool.BringBack -> {
                                        if (!stroking && !moved) {
                                            // A tap with the brush paints one dot.
                                            val q = toImage(start)
                                            mask.startStroke()
                                            mask.brush(q.x, q.y, brushPx / (scale * zoom), tool == CutTool.BringBack)
                                            stroking = true
                                        }
                                        if (stroking) mask.endStroke()
                                        note = null
                                        bump()
                                    }
                                }
                            }
                        },
                ) {
                    Box(
                        Modifier
                            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                            .size(with(d) { pw.toDp() }, with(d) { ph.toDp() })
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panX
                                translationY = panY
                                shape = RoundedCornerShape(10.dp)
                                clip = true
                            },
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            // A checked ground where things are taken out.
                            val cell = 10.dp.toPx() / zoom
                            drawRect(Color(0xFF2A2833))
                            var y = 0f
                            var row = 0
                            while (y < size.height) {
                                var x = if (row % 2 == 0) 0f else cell
                                while (x < size.width) {
                                    drawRect(Color(0xFF353241), Offset(x, y), Size(cell, cell))
                                    x += cell * 2
                                }
                                y += cell
                                row++
                            }
                            drawImage(image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), dstOffset = IntOffset.Zero)
                        }
                    }
                    // The loop and the brush, on top in screen terms, so they stay the same size when zoomed.
                    Canvas(Modifier.fillMaxSize()) {
                        if (loop.size > 1) {
                            val path = Path().apply {
                                moveTo(loop[0].x, loop[0].y)
                                for (k in 1 until loop.size) lineTo(loop[k].x, loop[k].y)
                            }
                            drawPath(path, Color.Black.copy(alpha = 0.5f), style = Stroke(3.dp.toPx()))
                            drawPath(path, Color.White, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
                        }
                        finger?.let {
                            if (tool == CutTool.Brush || tool == CutTool.BringBack) {
                                drawCircle(Color.White.copy(alpha = 0.25f), brushPx, it)
                                drawCircle(Color.White, brushPx, it, style = Stroke(1.5.dp.toPx()))
                            }
                        }
                    }
                }
                if (saving) CircularProgressIndicator(color = Color(0xFF9D8CF5))
            }
            Text(
                note ?: tool.hint,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
            )
            Row(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(colors.chrome)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CutTool.entries.forEach { t ->
                    val on = t == tool
                    Column(
                        Modifier
                            .width(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (on) scheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent)
                            .clickable(role = Role.Tab) { tool = t; note = null }
                            .semantics { contentDescription = t.label; selected = on }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            when (t) {
                                CutTool.Tap -> ToolIcons.TapFinger
                                CutTool.Circle -> ToolIcons.Lasso
                                CutTool.Brush -> ToolIcons.Brush
                                CutTool.BringBack -> ToolIcons.BringBack
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(t.label, color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
