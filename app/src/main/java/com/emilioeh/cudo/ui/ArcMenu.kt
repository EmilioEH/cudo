package com.emilioeh.cudo.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.GenericShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One choice on the corner menu. A choice with a [menu] opens a short list beside it instead of
 * acting straight away.
 */
class ArcItem(
    val label: String,
    val icon: ImageVector,
    val description: String = label,
    val on: Boolean = false,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    val onClick: () -> Unit = {},
)

/** How big the corner menu is: the round button in the corner, and the ring around it. */
class ArcSize(val hub: Dp, val outer: Dp, val labelSp: Float) {
    /** Where the ring starts, a little out from the corner button. */
    val inner: Dp get() = hub + 8.dp

    companion object {
        /** The cover screen: sized for one thumb, with one-word labels. */
        val Small = ArcSize(hub = 58.dp, outer = 250.dp, labelSp = 11f)
        /** The open screen: bigger, with room for longer labels. */
        val Large = ArcSize(hub = 68.dp, outer = 300.dp, labelSp = 12f)
    }
}

/**
 * A quarter-circle menu in a bottom corner, made for the thumb. The round button in the corner
 * opens and closes it. One ring of choices shows at a time; a choice can swap the ring for
 * another, and the corner button then goes back.
 *
 * The first choice sits by the side of the screen and the last along the bottom, so the order
 * is the same on either side and on either screen.
 */
@Composable
fun ArcMenu(
    open: Boolean,
    items: List<ArcItem>,
    title: String?,
    hubIcon: ImageVector,
    hubDescription: String,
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
    val n = items.size.coerceAtLeast(1)
    val step = 90f / n

    /** The middle of choice [i], as an angle on screen: degrees clockwise from pointing right. */
    fun angleOf(i: Int): Float = if (left) 270f + step * (i + 0.5f) else 270f - step * (i + 0.5f)

    Box(modifier.size(size.outer)) {
        if (progress > 0f && items.isNotEmpty()) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val s = 0.6f + 0.4f * progress
                        scaleX = s
                        scaleY = s
                        alpha = progress
                        transformOrigin = TransformOrigin(if (left) 0f else 1f, 1f)
                    },
            ) {
                val ring = colors.chrome
                val edge = colors.chromeBorder
                val highlight = scheme.primaryContainer
                val onFlags = items.map { it.on }
                Canvas(Modifier.matchParentSize()) {
                    val topLeft = Offset(cx - mid, cy - mid)
                    val oval = Size(mid * 2, mid * 2)
                    val start = if (left) 270f else 180f
                    drawArc(Color.Black.copy(alpha = 0.10f), start, 90f, false, topLeft, oval, style = Stroke(thickness + 4.dp.toPx()))
                    drawArc(ring, start, 90f, false, topLeft, oval, style = Stroke(thickness))
                    onFlags.forEachIndexed { i, on ->
                        if (on) {
                            val s = if (left) 270f + step * i else 270f - step * (i + 1)
                            drawArc(highlight, s, step, false, topLeft, oval, style = Stroke(thickness - 6.dp.toPx()))
                        }
                    }
                    // Thin lines between the choices.
                    for (i in 1 until n) {
                        val a = (if (left) 270f + step * i else 270f - step * i) * (PI / 180f).toFloat()
                        val r0 = innerPx + 10.dp.toPx()
                        val r1 = outerPx - 10.dp.toPx()
                        drawLine(
                            edge,
                            Offset(cx + r0 * cos(a), cy + r0 * sin(a)),
                            Offset(cx + r1 * cos(a), cy + r1 * sin(a)),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    drawArc(edge, start, 90f, false, Offset(cx - outerPx, cy - outerPx), Size(outerPx * 2, outerPx * 2), style = Stroke(1.dp.toPx()))
                }

                // Each choice is as wide as its slice of the ring allows.
                val chord = 2f * mid * sin((step / 2f) * (PI / 180f).toFloat())
                val wPx = minOf(chord - with(d) { 4.dp.toPx() }, with(d) { 92.dp.toPx() })
                val hPx = minOf(thickness - with(d) { 16.dp.toPx() }, with(d) { 78.dp.toPx() })
                val wDp = with(d) { wPx.toDp() }
                val hDp = with(d) { hPx.toDp() }
                items.forEachIndexed { i, item ->
                    key(item.description) {
                        val a = angleOf(i) * (PI / 180f).toFloat()
                        val x = cx + mid * cos(a) - wPx / 2f
                        val y = cy + mid * sin(a) - hPx / 2f
                        Box(Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }) {
                            Wedge(item, wDp, hDp, size.labelSp)
                        }
                    }
                }

                if (title != null) {
                    // A small label outside the ring, halfway round, says what this ring is for.
                    val diag = (outerPx + with(d) { 6.dp.toPx() }) * 0.7071f
                    val px = if (left) cx + diag else cx - diag
                    val py = cy - diag
                    Layout(
                        content = {
                            Chrome(shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        },
                        modifier = Modifier.matchParentSize(),
                    ) { measurables, constraints ->
                        val p = measurables.first().measure(Constraints())
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            val x = if (left) px else px - p.width
                            p.place(x.roundToInt(), (py - p.height).roundToInt())
                        }
                    }
                }
            }
        }

        Hub(hubIcon, hubDescription, onHub, left, size, Modifier.align(if (left) Alignment.BottomStart else Alignment.BottomEnd))
    }
}

/** The round button in the corner: opens the menu, closes it, or goes back a ring. */
@Composable
private fun Hub(icon: ImageVector, description: String, onClick: () -> Unit, left: Boolean, size: ArcSize, modifier: Modifier) {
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
    val iconSize = 26.dp
    val iconPx = with(d) { iconSize.toPx() }
    // The icon sits halfway out from the corner, on the diagonal.
    val ix = if (left) r * 0.42f - iconPx / 2f else r - r * 0.42f - iconPx / 2f
    val iy = r - r * 0.42f - iconPx / 2f
    Box(
        modifier
            .size(size.hub)
            .clip(quarter)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = if (left) 0f else this.size.width
            drawArc(
                scheme.primary,
                if (left) 270f else 180f,
                90f,
                true,
                Offset(cx - r, 0f),
                Size(2 * r, 2 * r),
            )
        }
        Icon(
            icon,
            contentDescription = null,
            tint = scheme.onPrimary,
            modifier = Modifier
                .offset { IntOffset(ix.roundToInt(), iy.roundToInt()) }
                .size(iconSize),
        )
    }
}

/** One choice on the ring: its icon with its name under it. */
@Composable
private fun Wedge(item: ArcItem, w: Dp, h: Dp, labelSp: Float) {
    val scheme = MaterialTheme.colorScheme
    val tint = when {
        item.danger -> scheme.error
        item.on -> scheme.primary
        else -> LocalCanvasColors.current.chromeContent
    }
    var expanded by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier
                .size(w, h)
                .clickable(enabled = item.enabled, role = Role.Button) {
                    if (item.menu != null) expanded = true else item.onClick()
                }
                .semantics(mergeDescendants = true) {
                    contentDescription = item.description
                    selected = item.on
                }
                .alpha(if (item.enabled) 1f else 0.38f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            // Labels may run a little wider than their slice, and shrink a little more when a word
            // is long, so a whole word always shows.
            Layout(
                content = {
                    BasicText(
                        item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tint,
                            fontSize = labelSp.sp,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = (labelSp - 3f).sp,
                            maxFontSize = labelSp.sp,
                            stepSize = 0.5.sp,
                        ),
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                },
                modifier = Modifier.padding(top = 3.dp),
            ) { measurables, constraints ->
                val room = (constraints.maxWidth * 1.3f).roundToInt()
                val p = measurables.first().measure(Constraints(maxWidth = room))
                val width = constraints.maxWidth.coerceAtMost(p.width).coerceAtLeast(0)
                layout(width, p.height) { p.place((width - p.width) / 2, 0) }
            }
        }
        val menu = item.menu
        if (menu != null) {
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                menu { expanded = false }
            }
        }
    }
}
