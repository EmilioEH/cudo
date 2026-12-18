package com.emilioeh.cudo.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import kotlin.math.atan2
import kotlin.math.hypot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.model.Look
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One choice on the corner menu. Every choice either acts, picks a value (shown [on] while it's
 * the current one), or opens another ring in the same place. Nothing opens a list or sheet.
 *
 * A choice shows as a [swatch] color dot, as its [label] alone in [glyph]'s style (a font, B, I,
 * an angle), or as its [icon] with its label under it. [weight] sets its share of the band.
 */
class ArcItem(
    val label: String,
    val icon: ImageVector? = null,
    val description: String = label,
    val on: Boolean = false,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val swatch: Long? = null,
    val rainbow: Boolean = false,
    val glyph: TextStyle? = null,
    val weight: Float = 1f,
    /** A [swatch] that also shows its label under it, for a choice that opens a ring of colors. */
    val labeled: Boolean = false,
    val onClick: () -> Unit = {},
)

/**
 * How big the corner menu is: the corner button, and the thin band of choices around it. The
 * band stays clear of the corner button so little of the board is covered.
 */
class ArcSize(val hub: Dp, val inner: Dp, val outer: Dp, val labelSp: Float) {
    companion object {
        /** The cover screen. */
        val Small = ArcSize(hub = 62.dp, inner = 104.dp, outer = 166.dp, labelSp = 10.5f)
        /** The open screen: a little bigger, same layout. */
        val Large = ArcSize(hub = 68.dp, inner = 116.dp, outer = 184.dp, labelSp = 11f)
    }
}

/**
 * A quarter-circle menu in a bottom corner, made for the thumb. The corner button only opens and
 * closes it, and shows the name of the ring that's up. One ring of choices shows at a time on a
 * thin band; a choice can bring up another ring in its place, and that ring ends with Back.
 *
 * The first choice sits by the side of the screen and the last along the bottom, so the order
 * is the same on either side and on either screen.
 */
@Composable
fun ArcMenu(
    open: Boolean,
    items: List<ArcItem>,
    name: String,
    onHub: () -> Unit,
    left: Boolean,
    size: ArcSize,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    val progress by animateFloatAsState(if (open) 1f else 0f, tween(170), label = "arc")
    val d = LocalDensity.current
    val outerPx = with(d) { size.outer.toPx() }
    val innerPx = with(d) { size.inner.toPx() }
    val thickness = outerPx - innerPx
    val mid = innerPx + thickness / 2f
    val cx = if (left) 0f else outerPx
    val cy = outerPx
    val total = items.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(0.001f)
    // Where each choice starts along the band, in degrees from the side of the screen.
    val starts = FloatArray(items.size + 1)
    items.forEachIndexed { i, it -> starts[i + 1] = starts[i] + 90f * it.weight / total }

    val latestItems by rememberUpdatedState(items)
    val latestStarts by rememberUpdatedState(starts)

    /** A point [deg] degrees along the band from the side, as an angle on screen. */
    fun screenAngle(deg: Float): Float = if (left) 270f + deg else 270f - deg

    Box(modifier.size(size.outer)) {
        if (progress > 0f && items.isNotEmpty()) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val s = 0.7f + 0.3f * progress
                        scaleX = s
                        scaleY = s
                        alpha = progress
                        transformOrigin = TransformOrigin(if (left) 0f else 1f, 1f)
                        // Only the band itself takes touches; the board shows and works around it.
                        clip = true
                        shape = GenericShape { box, _ ->
                            val x = if (left) 0f else box.width
                            val y = box.height
                            val o = outerPx + 4.dp.toPx()
                            val n = (innerPx - 4.dp.toPx()).coerceAtLeast(0f)
                            val start = if (left) 270f else 180f
                            arcTo(Rect(x - o, y - o, x + o, y + o), start, 90f, true)
                            arcTo(Rect(x - n, y - n, x + n, y + n), start + 90f, -90f, false)
                            close()
                        }
                    }
                    .pointerInput(left, outerPx, innerPx) {
                        // A tap picks the choice by where it falls along the band, so choices
                        // close together never catch each other's taps.
                        detectTapGestures { p ->
                            val dx = p.x - cx
                            val dy = p.y - cy
                            if (hypot(dx, dy) > outerPx + 4.dp.toPx()) return@detectTapGestures
                            val ang = (atan2(dy, dx) * 180f / PI.toFloat() + 360f) % 360f
                            val deg = if (left) ang - 270f else 270f - ang
                            if (deg < 0f || deg > 90f) return@detectTapGestures
                            val now = latestItems
                            val ends = latestStarts
                            val i = now.indices.firstOrNull { deg >= ends[it] && deg <= ends[it + 1] } ?: return@detectTapGestures
                            val item = now[i]
                            if (item.enabled) item.onClick()
                        }
                    },
            ) {
                val ring = colors.chrome
                val edge = colors.chromeBorder
                val highlight = scheme.primaryContainer
                val onFlags = items.map { it.on && (it.swatch == null || it.labeled) }
                Canvas(Modifier.matchParentSize()) {
                    val topLeft = Offset(cx - mid, cy - mid)
                    val oval = Size(mid * 2, mid * 2)
                    val start = if (left) 270f else 180f
                    drawArc(Color.Black.copy(alpha = 0.10f), start, 90f, false, topLeft, oval, style = Stroke(thickness + 3.dp.toPx()))
                    drawArc(ring, start, 90f, false, topLeft, oval, style = Stroke(thickness))
                    onFlags.forEachIndexed { i, on ->
                        if (on) {
                            val a0 = starts[i]
                            val sweep = starts[i + 1] - a0
                            val s = if (left) 270f + a0 else 270f - a0 - sweep
                            drawArc(highlight, s + 1f, sweep - 2f, false, topLeft, oval, style = Stroke(thickness - 8.dp.toPx()))
                        }
                    }
                    for (i in 1 until items.size) {
                        // A thin line between choices, except between color dots.
                        if (items[i].swatch != null && items[i - 1].swatch != null) continue
                        val a = screenAngle(starts[i]) * (PI / 180f).toFloat()
                        val r0 = innerPx + 9.dp.toPx()
                        val r1 = outerPx - 9.dp.toPx()
                        drawLine(
                            edge,
                            Offset(cx + r0 * cos(a), cy + r0 * sin(a)),
                            Offset(cx + r1 * cos(a), cy + r1 * sin(a)),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    drawArc(edge, start, 90f, false, Offset(cx - outerPx, cy - outerPx), Size(outerPx * 2, outerPx * 2), style = Stroke(1.dp.toPx()))
                    drawArc(edge, start, 90f, false, Offset(cx - innerPx, cy - innerPx), Size(innerPx * 2, innerPx * 2), style = Stroke(1.dp.toPx()))
                }

                val hPx = thickness - with(d) { 6.dp.toPx() }
                items.forEachIndexed { i, item ->
                    key(item.description) {
                        val sweep = starts[i + 1] - starts[i]
                        val chord = 2f * mid * sin((sweep / 2f) * (PI / 180f).toFloat())
                        val wPx = minOf(chord - with(d) { 2.dp.toPx() }, with(d) { 84.dp.toPx() }).coerceAtLeast(1f)
                        val a = screenAngle(starts[i] + sweep / 2f) * (PI / 180f).toFloat()
                        val x = cx + mid * cos(a) - wPx / 2f
                        val y = cy + mid * sin(a) - hPx / 2f
                        Box(Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }) {
                            Wedge(item, with(d) { wPx.toDp() }, with(d) { hPx.toDp() }, size.labelSp)
                        }
                    }
                }
            }
        }

        Hub(open, name, onHub, left, size, Modifier.align(if (left) Alignment.BottomStart else Alignment.BottomEnd))
    }
}

/** The corner button: opens the menu, or folds it away. While open it shows the ring's name. */
@Composable
private fun Hub(open: Boolean, name: String, onClick: () -> Unit, left: Boolean, size: ArcSize, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val quarter = remember(left) {
        GenericShape { s, _ ->
            val r = s.width
            val cx = if (left) 0f else r
            moveTo(cx, r)
            arcTo(androidx.compose.ui.geometry.Rect(cx - r, 0f, cx + r, 2 * r), if (left) 0f else 180f, if (left) -90f else 90f, false)
            close()
        }
    }
    val d = LocalDensity.current
    val r = with(d) { size.hub.toPx() }
    // The name sits in the part of the quarter circle away from the corner's edges.
    val box = size.hub * 0.62f
    val boxPx = with(d) { box.toPx() }
    val bx = if (left) r * 0.30f - boxPx * 0.25f else r - r * 0.30f - boxPx * 0.75f
    val by = r - r * 0.30f - boxPx * 0.75f
    Box(
        modifier
            .size(size.hub)
            .clip(quarter)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = if (open) "Close menu" else "Open menu"
                if (open) stateDescription = name
            },
    ) {
        val ink = scheme.onPrimary
        Canvas(Modifier.fillMaxSize()) {
            val cx = if (left) 0f else this.size.width
            drawArc(scheme.primary, if (left) 270f else 180f, 90f, true, Offset(cx - r, 0f), Size(2 * r, 2 * r))
            if (!open) {
                // Three dots along a small curve, like the band that opens from here.
                val rr = r * 0.52f
                for (k in 0..2) {
                    val deg = (if (left) 270f + 18f + k * 27f else 270f - 18f - k * 27f) * (PI / 180f).toFloat()
                    drawCircle(ink, radius = 3.4.dp.toPx(), center = Offset(cx + rr * cos(deg), r + rr * sin(deg)))
                }
            } else {
                // A small mark pointing into the corner: tap to fold the menu away.
                val m = 5.dp.toPx()
                val px = if (left) r * 0.20f else this.size.width - r * 0.20f
                val py = r - r * 0.20f
                val dir = if (left) -1f else 1f
                val p = Path().apply {
                    moveTo(px - dir * m, py)
                    lineTo(px, py)
                    lineTo(px, py - m)
                }
                drawPath(p, ink, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        if (open) {
            BasicText(
                name,
                style = TextStyle(color = ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 11.sp),
                // A single word shrinks to fit rather than breaking in the middle.
                maxLines = if (' ' in name) 2 else 1,
                softWrap = ' ' in name,
                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 11.sp, stepSize = 0.5.sp),
                modifier = Modifier
                    .offset { IntOffset(bx.roundToInt(), by.roundToInt()) }
                    .size(box)
                    .clearAndSetSemantics { },
            )
        }
    }
}

/** One choice on the band. */
@Composable
private fun Wedge(item: ArcItem, w: Dp, h: Dp, labelSp: Float) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalCanvasColors.current
    val tint = when {
        item.danger -> scheme.error
        item.on -> scheme.primary
        else -> colors.chromeContent
    }
    Column(
        Modifier
            .size(w, h)
            .semantics(mergeDescendants = true) {
                contentDescription = item.description
                selected = item.on
                role = Role.Button
                if (item.enabled) onClick { item.onClick(); true } else disabled()
            }
            .alpha(if (item.enabled) 1f else 0.35f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            item.labeled && item.swatch != null -> {
                Swatch(item, 22.dp, ringed = false)
                FitLabel(item.label, tint, labelSp, Modifier.padding(top = 2.dp))
            }
            item.swatch != null || item.rainbow -> Swatch(item, minOf(w, h, 26.dp))
            item.icon == null -> GlyphLabel(item, tint, labelSp)
            else -> {
                Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                FitLabel(item.label, tint, labelSp, Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** A color dot on the band; the picked one has a ring around it. */
@Composable
private fun Swatch(item: ArcItem, size: Dp, ringed: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val outline = LocalCanvasColors.current.chromeBorder
    val dot = (size - 6.dp).coerceAtLeast(12.dp)
    Box(
        Modifier
            .size(size)
            .then(if (item.on && ringed) Modifier.border(2.dp, scheme.primary, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val c = item.swatch
        val fill = when {
            item.rainbow -> Modifier.background(Brush.sweepGradient(RainbowStops), CircleShape)
            c == Look.NONE || c == Look.AUTO -> Modifier.background(scheme.surface, CircleShape)
            c != null -> Modifier.background(Color(c), CircleShape)
            else -> Modifier
        }
        Box(Modifier.size(dot).clip(CircleShape).then(fill).border(1.dp, outline, CircleShape), contentAlignment = Alignment.Center) {
            when (c) {
                Look.NONE -> Canvas(Modifier.fillMaxSize()) {
                    drawLine(scheme.error, Offset(this.size.width * 0.2f, this.size.height * 0.8f), Offset(this.size.width * 0.8f, this.size.height * 0.2f), 2.dp.toPx())
                }
                Look.AUTO -> BasicText("A", style = TextStyle(color = scheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                else -> Unit
            }
        }
    }
}

private val RainbowStops = listOf(
    Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF00C7BE),
    Color(0xFF007AFF), Color(0xFFAF52DE), Color(0xFFFF3B30),
)

/** A choice shown as its own word, like a font name, B, or 45°. */
@Composable
private fun GlyphLabel(item: ArcItem, tint: Color, labelSp: Float) {
    val base = item.glyph ?: TextStyle(fontWeight = FontWeight.Medium)
    val big = if (item.glyph != null) (labelSp + 4f) else (labelSp + 1f)
    BasicText(
        item.label,
        style = base.copy(color = tint, textAlign = TextAlign.Center),
        maxLines = if (' ' in item.label) 2 else 1,
        softWrap = ' ' in item.label,
        autoSize = TextAutoSize.StepBased(minFontSize = (labelSp - 4f).sp, maxFontSize = big.sp, stepSize = 0.5.sp),
        modifier = Modifier
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .clearAndSetSemantics { },
    )
}

/** A label under an icon. It may run a little wider than its slice, and shrinks to fit a whole word. */
@Composable
private fun FitLabel(text: String, tint: Color, labelSp: Float, modifier: Modifier = Modifier) {
    Layout(
        content = {
            BasicText(
                text,
                style = MaterialTheme.typography.labelSmall.copy(color = tint, fontSize = labelSp.sp, textAlign = TextAlign.Center),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = (labelSp - 4f).sp, maxFontSize = labelSp.sp, stepSize = 0.5.sp),
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val room = (constraints.maxWidth * 1.5f).roundToInt()
        val p = measurables.first().measure(Constraints(maxWidth = room))
        val width = constraints.maxWidth.coerceAtMost(p.width).coerceAtLeast(0)
        layout(width, p.height) { p.place((width - p.width) / 2, 0) }
    }
}
