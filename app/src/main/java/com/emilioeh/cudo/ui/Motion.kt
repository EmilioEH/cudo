package com.emilioeh.cudo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * One way of moving for everything that opens: the style rail's Material numbers.
 * Open: the box grows out of what was tapped on a spring with a small overshoot (stiffness 271,
 * damping 0.8), and its lines fade in 30 ms apart. Close: the lines fade over 100 ms, then the box
 * shrinks back over 200 ms, with no bounce.
 */

private val outCubic = Easing { 1f - (1f - it) * (1f - it) * (1f - it) }

/** Material's emphasized decelerate, for things that arrive. */
internal val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private fun clamp01(v: Float) = v.coerceIn(0f, 1f)

/** The clock and size of one opening box; read [row] for each line's fade and [box] for the box's. */
class Reveal internal constructor() {
    internal val grow = Animatable(0f)
    internal val clock = Animatable(0f)
    internal var closing by mutableStateOf(false)

    /** Line [i] fades in 150 ms long, starting 80 ms in and 30 ms after the line before. */
    fun row(i: Int): Float =
        if (!closing) outCubic.transform(clamp01((clock.value - 80f - 30f * i) / 150f)) else 1f - clamp01(clock.value / 100f)

    /** The box itself shows over the first 50 ms, so it doesn't cover the button it grows from. */
    fun box(): Float = if (!closing) clamp01(clock.value / 50f) else 1f - clamp01((clock.value - 200f) / 50f)
}

/** Runs a [Reveal] for [open]; [onGone] is called once a close has finished. */
@Composable
fun rememberReveal(open: Boolean, onGone: () -> Unit = {}): Reveal {
    val r = remember { Reveal() }
    val reduce = rememberReduceMotion()
    LaunchedEffect(open) {
        if (open) {
            r.closing = false
            r.clock.snapTo(0f)
            if (reduce) {
                r.grow.snapTo(1f)
                r.clock.snapTo(1000f)
            } else {
                coroutineScope {
                    launch { r.grow.animateTo(1f, spring(PANEL_DAMPING, PANEL_STIFFNESS)) }
                    r.clock.animateTo(700f, tween(700, easing = LinearEasing))
                }
            }
        } else {
            if (r.grow.value > 0f) {
                r.closing = true
                r.clock.snapTo(0f)
                if (reduce) {
                    r.grow.snapTo(0f)
                } else {
                    coroutineScope {
                        launch { r.clock.animateTo(260f, tween(260, easing = LinearEasing)) }
                        r.grow.animateTo(0f, tween(200, delayMillis = 50, easing = FastOutSlowInEasing))
                    }
                }
            }
            onGone()
        }
    }
    return r
}

/** A rounded box inside the layer, from the small box at the button to the whole layer. */
private class RevealShape(val l: Float, val t: Float, val r: Float, val b: Float, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(l, t, r, b, CornerRadius(radius)))
}

/**
 * Grows the content out of the point ([originX], [originY]), given as parts of its width and
 * height: Material's container transform, clipped to a rounded box with [corner] corners.
 */
fun Modifier.reveal(r: Reveal, originX: () -> Float, originY: () -> Float, corner: Dp, startSize: Dp = 40.dp): Modifier =
    graphicsLayer {
        val g = r.grow.value
        val w = size.width
        val h = size.height
        val s = startSize.toPx()
        val ox = (originX() * w).coerceIn(s / 2, (w - s / 2).coerceAtLeast(s / 2))
        val oy = (originY() * h).coerceIn(s / 2, (h - s / 2).coerceAtLeast(s / 2))
        val l = ox - s / 2 + (0f - (ox - s / 2)) * g
        val t = oy - s / 2 + (0f - (oy - s / 2)) * g
        val rr = ox + s / 2 + (w - (ox + s / 2)) * g
        val bb = oy + s / 2 + (h - (oy + s / 2)) * g
        val rad = minOf(corner.toPx(), (bb - t) / 2f, (rr - l) / 2f).coerceAtLeast(0f)
        shape = RevealShape(l, t, rr, bb, rad)
        clip = true
        alpha = r.box()
        shadowElevation = 6.dp.toPx() * r.box()
    }

/** Lays its children out top to bottom, each fading in by its place in line. */
@Composable
private fun RevealColumn(r: Reveal, modifier: Modifier = Modifier, minWidth: Dp = 112.dp, maxWidth: Dp = 280.dp, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, c ->
        val minW = minWidth.roundToPx()
        val maxW = maxOf(minW, minOf(maxWidth.roundToPx(), c.maxWidth))
        val w = (measurables.maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0).coerceIn(minW, maxW)
        val ps = measurables.map { it.measure(Constraints(minWidth = w, maxWidth = w)) }
        layout(w, ps.sumOf { it.height }) {
            var y = 0
            ps.forEachIndexed { i, p ->
                p.placeWithLayer(0, y) { alpha = r.row(i) }
                y += p.height
            }
        }
    }
}

/** Puts a menu under its button (or above it, near the bottom), and notes where the button sits. */
private class MenuPosition(val origin: FloatArray, val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val w = popupContentSize.width
        val h = popupContentSize.height
        var x = anchorBounds.left
        if (x + w > windowSize.width - gap) x = (anchorBounds.right - w).coerceAtLeast(gap)
        var y = anchorBounds.bottom
        if (y + h > windowSize.height - gap) y = (anchorBounds.top - h).coerceAtLeast(gap)
        if (w > 0) origin[0] = ((anchorBounds.center.x - x).toFloat() / w).coerceIn(0f, 1f)
        if (h > 0) origin[1] = ((anchorBounds.center.y - y).toFloat() / h).coerceIn(0f, 1f)
        return IntOffset(x, y)
    }
}

/**
 * A drop-down menu that grows out of the button it belongs to, its lines fading in one after
 * another, and shrinks back into it when closed. Used like Material's DropdownMenu, with the
 * same colors and lines.
 */
@Composable
fun GrowMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable () -> Unit,
) {
    var lingering by remember { mutableStateOf(false) }
    val r = rememberReveal(expanded) { lingering = false }
    LaunchedEffect(expanded) { if (expanded) lingering = true }
    if (!expanded && !lingering) return
    val origin = remember { floatArrayOf(0f, 0f) }
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    Popup(
        popupPositionProvider = remember(gap) { MenuPosition(origin, gap) },
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = expanded),
    ) {
        Surface(
            modifier.reveal(r, { origin[0] }, { origin[1] }, corner = 16.dp),
            shape = shape,
            color = MenuDefaults.containerColor,
            tonalElevation = MenuDefaults.TonalElevation,
        ) {
            RevealColumn(r, Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp), content = content)
        }
    }
}

/** Fades a window in while it grows the last tenth to full size (Material's dialog entrance). */
@Composable
fun Modifier.windowEnter(): Modifier {
    val a = remember { Animatable(0f) }
    val reduce = rememberReduceMotion()
    LaunchedEffect(Unit) { if (reduce) a.snapTo(1f) else a.animateTo(1f, tween(250, easing = LinearEasing)) }
    return graphicsLayer {
        val t = a.value
        val e = EmphasizedDecelerate.transform(t)
        alpha = clamp01(t * 250f / 150f)
        scaleX = 0.9f + 0.1f * e
        scaleY = 0.9f + 0.1f * e
    }
}

/** A full screen arriving from the side: it fades in while moving the last 30dp into place. */
@Composable
fun Modifier.screenEnter(): Modifier {
    val a = remember { Animatable(0f) }
    val reduce = rememberReduceMotion()
    LaunchedEffect(Unit) { if (reduce) a.snapTo(1f) else a.animateTo(1f, tween(300, easing = LinearEasing)) }
    return graphicsLayer {
        val t = a.value
        alpha = clamp01((t * 300f - 60f) / 180f)
        translationX = 30.dp.toPx() * (1f - EmphasizedDecelerate.transform(t))
    }
}

/**
 * Cudo's messages, arriving 16dp from above (or below, when [fromTop] is false) while fading in,
 * and leaving with a quick fade. Takes the place of Material's SnackbarHost.
 */
@Composable
fun CudoMessageHost(state: SnackbarHostState, modifier: Modifier = Modifier, fromTop: Boolean = true) {
    val data = state.currentSnackbarData
    var last by remember { mutableStateOf<SnackbarData?>(null) }
    SideEffect { if (data != null) last = data }
    LaunchedEffect(data) {
        if (data == null) return@LaunchedEffect
        val ms = when (data.visuals.duration) {
            SnackbarDuration.Short -> 4000L
            SnackbarDuration.Long -> 10000L
            SnackbarDuration.Indefinite -> return@LaunchedEffect
        }
        delay(ms)
        data.dismiss()
    }
    val d = LocalDensity.current
    AnimatedVisibility(
        visible = data != null,
        modifier = modifier,
        enter = fadeIn(tween(150)) + slideInVertically(tween(150, easing = outCubic)) { with(d) { (if (fromTop) -16 else 16).dp.roundToPx() } },
        exit = fadeOut(tween(100)),
    ) {
        (data ?: last)?.let { CudoMessage(it) }
    }
}
