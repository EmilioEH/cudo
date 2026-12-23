package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** The back button under the finger. */
private val PRESS_HUB = 44.dp

/** Where the band of choices starts and ends, from the finger. */
private val PRESS_INNER = 30.dp
private val PRESS_OUTER = 96.dp

/** How much of a circle the band covers, in degrees: half, opening toward the middle of the screen. */
private const val PRESS_SWEEP = 180f

/**
 * The arc a long press on empty board opens under the finger: the corner menu's look and spring,
 * in a half band that unfolds toward the middle of the screen. The back button sits under the
 * finger; it steps back a ring, then closes. [at] is the finger's spot on screen, in pixels.
 */
@Composable
fun QuickRing(at: Pair<Float, Float>, items: List<ArcItem>, canGoBack: Boolean, onHub: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalCanvasColors.current
    val reduce = rememberReduceMotion()
    val mo = remember { ArcMotion() }
    mo.instant = reduce
    val ringKey = items.map { it.description }
    // The same steps as the corner menu: the hub appears, the band grows out, its purple edge
    // draws on, then each choice springs in, 55 ms apart. Another ring brings its choices in again.
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(ringKey) {
        for (k in 0 until 16) mo.set("a$k", 0f)
        if (first[0]) {
            first[0] = false
            mo.tw("cd", 1f, 160f)
            mo.sp("r1", 1f, 50f, 0.9f)
            mo.tw("e1", 1f, 300f, 90f)
            for (k in items.indices) mo.sp("a$k", 1f, 150f + k * 55f, 1.1f)
        } else {
            for (k in items.indices) mo.sp("a$k", 1f, k * 55f, 1.1f)
        }
    }
    LaunchedEffect(mo.running) {
        if (!mo.running) return@LaunchedEffect
        var base = -1L
        var last = -1L
        while (mo.running) {
            withFrameNanos { t ->
                if (base < 0L) base = t
                val dt = if (last < 0L) 0f else (t - last) / 1e9f
                last = t
                mo.step((t - base) / 1e6f, dt)
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val d = LocalDensity.current
        val wPx = with(d) { maxWidth.toPx() }
        val hPx = with(d) { maxHeight.toPx() }
        val inner = with(d) { PRESS_INNER.toPx() }
        val outer = with(d) { PRESS_OUTER.toPx() }
        val margin = with(d) { 8.dp.toPx() }
        // The band faces the middle of the screen.
        val dir = Math.toDegrees(atan2((hPx / 2 - at.second).toDouble(), (wPx / 2 - at.first).toDouble())).toFloat()
        val start = dir - PRESS_SWEEP / 2
        // Kept whole on screen: the finger's spot moves in as little as it takes.
        var cx = at.first
        var cy = at.second
        run {
            var l = cx; var r = cx; var t = cy; var b = cy
            var a = 0f
            while (a <= PRESS_SWEEP) {
                val rad = Math.toRadians((start + a).toDouble())
                val x = cx + outer * cos(rad).toFloat()
                val y = cy + outer * sin(rad).toFloat()
                l = minOf(l, x); r = maxOf(r, x); t = minOf(t, y); b = maxOf(b, y)
                a += 15f
            }
            val hub = with(d) { PRESS_HUB.toPx() } / 2
            l = minOf(l, cx - hub); r = maxOf(r, cx + hub); t = minOf(t, cy - hub); b = maxOf(b, cy + hub)
            if (l < margin) cx += margin - l
            if (r > wPx - margin) cx -= r - (wPx - margin)
            if (t < margin) cy += margin - t
            if (b > hPx - margin) cy -= b - (hPx - margin)
        }
        val n = items.size.coerceAtLeast(1)
        val latestItems by rememberUpdatedState(items)
        val r1 = mo["r1"]
        val e1 = mo["e1"]
        val ring = colors.chrome
        val edge = colors.chromeBorder
        val out = inner + (outer - inner) * r1.coerceAtLeast(0f)
        // Only the square around the band takes touches, so the board works around it.
        val box = outer + with(d) { 8.dp.toPx() }
        val boxDp = with(d) { (box * 2).toDp() }
        Canvas(
            Modifier
                .offset { IntOffset((cx - box).roundToInt(), (cy - box).roundToInt()) }
                .size(boxDp)
                .pointerInput(cx, cy, start, n) {
                    // A tap picks the choice by where it falls along the band.
                    detectTapGestures { p ->
                        val dx = p.x - box
                        val dy = p.y - box
                        val dist = hypot(dx, dy)
                        if (dist < inner - 4.dp.toPx() || dist > outer + 6.dp.toPx()) return@detectTapGestures
                        var deg = (Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() - start) % 360f
                        if (deg < 0f) deg += 360f
                        if (deg > PRESS_SWEEP) return@detectTapGestures
                        val list = latestItems
                        val k = (deg / PRESS_SWEEP * list.size).toInt().coerceIn(0, list.size - 1)
                        if (list.isNotEmpty() && list[k].enabled) list[k].onClick()
                    }
                },
        ) {
            if (out <= inner + 0.5f) return@Canvas
            val cx = box
            val cy = box
            val m = (inner + out) / 2f
            val t = out - inner
            val tl = Offset(cx - m, cy - m)
            val ov = Size(m * 2, m * 2)
            val alpha = cl(r1 * 3f)
            drawArc(Color.Black.copy(alpha = 0.12f * alpha), start, PRESS_SWEEP, false, tl, ov, style = Stroke(t + 3.dp.toPx()))
            drawArc(ring, start, PRESS_SWEEP, false, tl, ov, style = Stroke(t), alpha = alpha)
            drawArc(edge, start, PRESS_SWEEP, false, Offset(cx - inner, cy - inner), Size(inner * 2, inner * 2), style = Stroke(1.dp.toPx()), alpha = alpha)
            if (e1 > 0.015f) {
                // The brand purple along the outer edge, drawn on like a pen.
                drawArc(
                    ArcPurple, start, PRESS_SWEEP * minOf(1f, e1), false, Offset(cx - out, cy - out), Size(out * 2, out * 2),
                    style = Stroke(2.5.dp.toPx(), cap = if (e1 < 0.999f) StrokeCap.Round else StrokeCap.Butt),
                )
            }
        }
        val mid = (inner + outer) / 2f
        val iconPx = with(d) { 40.dp.toPx() }
        items.forEachIndexed { i, item ->
            val a = Math.toRadians((start + (i + 0.5f) * PRESS_SWEEP / n).toDouble())
            val x = cx + mid * cos(a).toFloat() - iconPx / 2
            val y = cy + mid * sin(a).toFloat() - iconPx / 2
            val tint = when {
                item.danger -> scheme.error
                item.on -> scheme.primary
                else -> colors.chromeContent
            }
            Box(
                Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .size(40.dp)
                    .graphicsLayer {
                        val p = mo["a$i"]
                        scaleX = 0.4f + 0.6f * p
                        scaleY = 0.4f + 0.6f * p
                        alpha = cl(p * 2.5f) * (if (item.enabled) 1f else 0.35f)
                    }
                    .semantics {
                        contentDescription = item.description
                        selected = item.on
                        role = Role.Button
                        onClick { if (item.enabled) item.onClick(); true }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val icon = item.icon
                if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            }
        }
        val hubIn = mo["cd"]
        Box(
            Modifier
                .offset { IntOffset((cx - with(d) { PRESS_HUB.toPx() } / 2).roundToInt(), (cy - with(d) { PRESS_HUB.toPx() } / 2).roundToInt()) }
                .size(PRESS_HUB)
                .graphicsLayer {
                    scaleX = 0.6f + 0.4f * hubIn
                    scaleY = 0.6f + 0.4f * hubIn
                    alpha = cl(hubIn * 2f)
                }
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(ArcBand)
                .border(1.5.dp, ArcPurple, CircleShape)
                .clickable(role = Role.Button, onClick = onHub)
                .semantics { contentDescription = if (canGoBack) "Back" else "Close the add ring" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(ToolIcons.BackArrow, contentDescription = null, tint = Color.White, modifier = Modifier.padding(10.dp))
        }
    }
}
