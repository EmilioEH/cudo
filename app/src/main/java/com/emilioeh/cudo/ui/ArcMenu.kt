package com.emilioeh.cudo.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlin.math.abs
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
        val Small = ArcSize(hub = 64.dp, inner = 122.dp, outer = 184.dp, labelSp = 10.5f)
        /** The open screen: a little bigger, same layout. */
        val Large = ArcSize(hub = 68.dp, inner = 126.dp, outer = 190.dp, labelSp = 11f)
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
    canGoBack: Boolean = false,
    /** What the closed corner button does instead of opening, like "Stop drawing"; it then shows back. */
    closedBack: String? = null,
    /**
     * The ring this one came from, shown faded on a thin band inside it. A tap there opens that
     * choice straight away.
     */
    backItems: List<ArcItem> = emptyList(),
    /** How many rings deep the menu is; a change swings the new ring in. */
    level: Int = 1,
    /** Whether the closed corner gives a small wiggle now and then. */
    wiggle: Boolean = false,
) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    val reduce = rememberReduceMotion()
    // One clock for opening and closing: opening runs the full stagger, closing runs it back faster.
    val clock = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open, reduce) {
        val target = if (open) 1f else 0f
        if (reduce) {
            clock.snapTo(target)
        } else {
            val ms = (abs(target - clock.value) * (if (open) OPEN_MS else CLOSE_MS)).roundToInt()
            clock.animateTo(target, tween(ms, easing = LinearEasing))
        }
    }
    val progress = clock.value
    // A change of ring: the ring before squeezes into the thin band while the new one swings out.
    val swing = remember { Animatable(1f) }
    var deeper by remember { mutableStateOf(true) }
    var lastLevel by remember { mutableIntStateOf(level) }
    LaunchedEffect(level) {
        if (level == lastLevel) return@LaunchedEffect
        deeper = level > lastLevel
        lastLevel = level
        if (!open || reduce) {
            swing.snapTo(1f)
        } else {
            swing.snapTo(0f)
            swing.animateTo(1f, tween(LEVEL_MS, easing = FastOutSlowInEasing))
        }
    }
    // The choice under the finger, which squishes while it's held.
    var pressed by remember { mutableIntStateOf(-1) }
    val d = LocalDensity.current
    val outerPx = with(d) { size.outer.toPx() }
    val innerPx = with(d) { size.inner.toPx() }
    val thickness = outerPx - innerPx
    val mid = innerPx + thickness / 2f
    val cx = if (left) 0f else outerPx
    val cy = outerPx
    // While it closes, the last ring stays up to zip back into the corner; it takes no taps then.
    val keep = remember { arrayOf(items, backItems) }
    if (open && items.isNotEmpty()) {
        keep[0] = items
        keep[1] = backItems
    }
    @Suppress("NAME_SHADOWING") val items = if (open) items else keep[0]
    @Suppress("NAME_SHADOWING") val backItems = if (open) backItems else keep[1]
    val latestOpen by rememberUpdatedState(open)
    val total = items.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(0.001f)
    // Where each choice starts along the band, in degrees from the side of the screen.
    val starts = FloatArray(items.size + 1)
    items.forEachIndexed { i, it -> starts[i + 1] = starts[i] + 90f * it.weight / total }

    val latestItems by rememberUpdatedState(items)
    val latestStarts by rememberUpdatedState(starts)
    val latestBack by rememberUpdatedState(backItems)
    // The thin band of the ring before, between the corner button and this ring.
    val hubPx = with(d) { size.hub.toPx() }
    val bandOut = innerPx - with(d) { 6.dp.toPx() }
    val bandIn = hubPx + with(d) { 5.dp.toPx() }
    val hasBack = backItems.isNotEmpty()

    /** A point [deg] degrees along the band from the side, as an angle on screen. */
    fun screenAngle(deg: Float): Float = if (left) 270f + deg else 270f - deg

    Box(modifier.size(size.outer)) {
        if (progress > 0f && items.isNotEmpty()) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        // The band pops out with a little overshoot, and slips back in when closing.
                        val f = (progress * OPEN_MS / BAND_MS).coerceIn(0f, 1f)
                        val e = if (open) backOut(f) else FastOutSlowInEasing.transform(progress)
                        val s = 0.7f + 0.3f * e
                        scaleX = s
                        scaleY = s
                        alpha = (progress * 3f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(if (left) 0f else 1f, 1f)
                        // Only the band itself takes touches; the board shows and works around it.
                        clip = true
                        shape = GenericShape { box, _ ->
                            val x = if (left) 0f else box.width
                            val y = box.height
                            val o = outerPx + 4.dp.toPx()
                            val n = (if (hasBack) bandIn - 2.dp.toPx() else innerPx - 4.dp.toPx()).coerceAtLeast(0f)
                            val start = if (left) 270f else 180f
                            arcTo(Rect(x - o, y - o, x + o, y + o), start, 90f, true)
                            arcTo(Rect(x - n, y - n, x + n, y + n), start + 90f, -90f, false)
                            close()
                        }
                    }
                    .pointerInput(left, outerPx, innerPx, hasBack) {
                        // A tap picks the choice by where it falls along the band, so choices
                        // close together never catch each other's taps.
                        fun choiceAt(p: Offset): Int {
                            if (!latestOpen) return -1
                            val dx = p.x - cx
                            val dy = p.y - cy
                            val dist = hypot(dx, dy)
                            if (dist > outerPx + 4.dp.toPx() || dist < innerPx - 3.dp.toPx()) return -1
                            val ang = (atan2(dy, dx) * 180f / PI.toFloat() + 360f) % 360f
                            val deg = if (left) ang - 270f else 270f - ang
                            val ends = latestStarts
                            return latestItems.indices.firstOrNull { deg >= ends[it] && deg <= ends[it + 1] } ?: -1
                        }
                        detectTapGestures(
                            onPress = { p ->
                                pressed = choiceAt(p)
                                tryAwaitRelease()
                                pressed = -1
                            },
                        ) { p ->
                            if (!latestOpen) return@detectTapGestures
                            val dx = p.x - cx
                            val dy = p.y - cy
                            if (hypot(dx, dy) > outerPx + 4.dp.toPx()) return@detectTapGestures
                            val ang = (atan2(dy, dx) * 180f / PI.toFloat() + 360f) % 360f
                            val deg = if (left) ang - 270f else 270f - ang
                            if (deg < 0f || deg > 90f) return@detectTapGestures
                            if (hypot(dx, dy) < innerPx - 3.dp.toPx()) {
                                // The thin band: the ring before, in equal slices.
                                val back = latestBack
                                if (back.isEmpty()) return@detectTapGestures
                                val k = (deg / 90f * back.size).toInt().coerceIn(0, back.size - 1)
                                if (back[k].enabled) back[k].onClick()
                                return@detectTapGestures
                            }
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
                val accent = ArcPurple
                val onFlags = items.map { it.on && (it.swatch == null || it.labeled) }
                val sw = swing.value
                if (hasBack) {
                    // The ring before: squeezing down from full size into the thin band.
                    val squeeze = if (deeper) sw else 1f
                    Canvas(Modifier.matchParentSize()) {
                        val start = if (left) 270f else 180f
                        val o = outerPx + (bandOut - outerPx) * squeeze
                        val n = innerPx + (bandIn - innerPx) * squeeze
                        val bm = (o + n) / 2f
                        val c = androidx.compose.ui.graphics.lerp(ring, ArcBand, squeeze)
                        drawArc(c, start, 90f, false, Offset(cx - bm, cy - bm), Size(bm * 2, bm * 2), style = Stroke(o - n))
                    }
                }
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            // The new ring swings out along the corner, or back the other way.
                            val turn = (1f - sw) * (if (deeper) -SWING_DEG else SWING_DEG) * (if (left) -1f else 1f)
                            rotationZ = turn
                            val grow = if (deeper) 1f else 0.8f + 0.2f * sw
                            scaleX = grow
                            scaleY = grow
                            alpha = 0.25f + 0.75f * sw
                            transformOrigin = TransformOrigin(if (left) 0f else 1f, 1f)
                        },
                ) {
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
                    // The ring that's up has the brand purple along its outer edge.
                    drawArc(accent, start, 90f, false, Offset(cx - outerPx, cy - outerPx), Size(outerPx * 2, outerPx * 2), style = Stroke(2.5.dp.toPx()))
                    drawArc(edge, start, 90f, false, Offset(cx - innerPx, cy - innerPx), Size(innerPx * 2, innerPx * 2), style = Stroke(1.dp.toPx()))
                }
                val hPx = thickness - with(d) { 6.dp.toPx() }
                val n = items.size
                val stagger = if (n > 1) minOf(ITEM_GAP_MS, ITEM_SPREAD_MS / (n - 1)) else 0f
                items.forEachIndexed { i, item ->
                    key(item.description) {
                        val sweep = starts[i + 1] - starts[i]
                        val chord = 2f * mid * sin((sweep / 2f) * (PI / 180f).toFloat())
                        val wPx = minOf(chord - with(d) { 2.dp.toPx() }, with(d) { 84.dp.toPx() }).coerceAtLeast(1f)
                        val a = screenAngle(starts[i] + sweep / 2f) * (PI / 180f).toFloat()
                        // Each choice flies out from the corner after the one before, with a small bounce.
                        val f = ((progress * OPEN_MS - ITEM_LEAD_MS - i * stagger) / ITEM_MS).coerceIn(0f, 1f)
                        val e = if (open) backOut(f) else FastOutSlowInEasing.transform(f)
                        val r = hubPx * 0.7f + (mid - hubPx * 0.7f) * e
                        val x = cx + r * cos(a) - wPx / 2f
                        val y = cy + r * sin(a) - hPx / 2f
                        val squish by animateFloatAsState(
                            if (pressed == i) PRESS_SCALE else 1f,
                            if (reduce) snap() else spring(dampingRatio = 0.4f, stiffness = 900f),
                            label = "press",
                        )
                        Box(
                            Modifier
                                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                                .graphicsLayer {
                                    val s = (0.5f + 0.5f * e) * squish
                                    scaleX = s
                                    scaleY = s
                                    alpha = (f * 2.5f).coerceIn(0f, 1f)
                                },
                        ) {
                            Wedge(item, with(d) { wPx.toDp() }, with(d) { hPx.toDp() }, size.labelSp)
                        }
                    }
                }
                }
                if (hasBack) {
                    val bm = (bandIn + bandOut) / 2f
                    val icon = with(d) { 20.dp.toPx() }
                    backItems.forEachIndexed { i, item ->
                        val a = screenAngle((i + 0.5f) * 90f / backItems.size) * (PI / 180f).toFloat()
                        val x = cx + bm * cos(a) - icon / 2f
                        val y = cy + bm * sin(a) - icon / 2f
                        val glyph = item.icon
                        if (glyph != null) {
                            Icon(
                                glyph,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.45f * (if (deeper) sw else 1f)),
                                modifier = Modifier
                                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                                    .size(20.dp)
                                    .semantics {
                                        contentDescription = item.description
                                        role = Role.Button
                                        onClick { item.onClick(); true }
                                    },
                            )
                        }
                    }
                }

            }
        }

        Hub(open, name, canGoBack, closedBack, onHub, left, size, wiggle && closedBack == null, reduce, Modifier.align(if (left) Alignment.BottomStart else Alignment.BottomEnd))
    }
}

/** How long the menu takes to open, with every choice out, and to close. */
private const val OPEN_MS = 300f
private const val CLOSE_MS = 180f
/** How long the band takes to pop out. */
private const val BAND_MS = 150f
/** When the first choice starts to fly out, how long each takes, and the most time between two. */
private const val ITEM_LEAD_MS = 40f
private const val ITEM_MS = 150f
private const val ITEM_GAP_MS = 25f
private const val ITEM_SPREAD_MS = 110f
/** A change of ring. */
private const val LEVEL_MS = 260
private const val SWING_DEG = 28f
/** How small a held choice squishes. */
private const val PRESS_SCALE = 0.86f
/** The corner's wiggle: how often, at least, and how long. */
private const val WIGGLE_EVERY_MS = 9_000L
private const val WIGGLE_MS = 320

/** Eases out past the end and back, for a small bounce. */
internal fun backOut(f: Float): Float {
    val c = 1.9f
    val x = f - 1f
    return 1f + (c + 1f) * x * x * x + c * x * x
}

/** True when the phone's "Remove animations" setting is on: everything then jumps to its end. */
@Composable
internal fun rememberReduceMotion(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** The brand purple the corner button wears when closed, and the border of the open ring. */
private val ArcPurple = Color(0xFF9D8CF5)

/** The dark the corner button turns when the menu is open. */
private val ArcDark = Color(0xFF24213A)

/** The thin band of the ring before: one shade lighter than the corner, so the two read apart. */
private val ArcBand = Color(0xFF353150)

/**
 * The corner button. Closed, it's purple with three discs stacked at 45 degrees, like layers. Open,
 * it turns dark and the discs fan apart and go hollow; a ring deeper in, it shows a return arrow
 * that steps back one ring.
 */
@Composable
private fun Hub(
    open: Boolean,
    name: String,
    canGoBack: Boolean,
    closedBack: String?,
    onClick: () -> Unit,
    left: Boolean,
    size: ArcSize,
    wiggle: Boolean,
    reduce: Boolean,
    modifier: Modifier,
) {
    val quarter = remember(left) {
        GenericShape { s, _ ->
            val r = s.width
            val cx = if (left) 0f else r
            moveTo(cx, r)
            arcTo(androidx.compose.ui.geometry.Rect(cx - r, 0f, cx + r, 2 * r), if (left) 0f else 180f, if (left) -90f else 90f, false)
            close()
        }
    }
    // Opening, the discs pop apart past their spots and settle; closing, they snap back
    // together with a soft click.
    val hub = remember { Animatable(if (open) 1f else 0f) }
    val view = LocalView.current
    LaunchedEffect(open, reduce) {
        if (reduce) {
            hub.snapTo(if (open) 1f else 0f)
        } else if (open) {
            hub.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 520f))
        } else if (hub.value > 0f) {
            val wasOpen = hub.value > 0.5f
            hub.animateTo(0f, tween(150, easing = FastOutLinearInEasing))
            if (wasOpen) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        }
    }
    val t = hub.value
    // Now and then, the closed discs give a small wiggle, when it's turned on in Settings.
    val wobble = remember { Animatable(0f) }
    if (wiggle && !open && !reduce) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(WIGGLE_EVERY_MS + kotlin.random.Random.nextLong(4_000))
                wobble.snapTo(0f)
                wobble.animateTo(1f, tween(WIGGLE_MS, easing = LinearEasing))
                wobble.snapTo(0f)
            }
        }
    }
    val w = wobble.value
    val wobbleDeg = 14f * sin(w * 3f * PI.toFloat()) * (1f - w)
    // A press squishes the corner toward the screen's corner, and it springs back.
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val held by press.collectIsPressedAsState()
    val squish by animateFloatAsState(if (held) 0.9f else 1f, if (reduce) snap() else spring(dampingRatio = 0.4f, stiffness = 900f), label = "hubPress")
    val d = LocalDensity.current
    val r = with(d) { size.hub.toPx() }
    // The arrow sits in the part of the quarter circle away from the corner's edges.
    val box = size.hub * 0.62f
    val boxPx = with(d) { box.toPx() }
    val bx = if (left) r * 0.30f - boxPx * 0.25f else r - r * 0.30f - boxPx * 0.75f
    val by = r - r * 0.30f - boxPx * 0.75f
    val arrow = (open && canGoBack) || (!open && closedBack != null)
    Box(
        modifier
            .size(size.hub)
            .graphicsLayer {
                scaleX = squish
                scaleY = squish
                transformOrigin = TransformOrigin(if (left) 0f else 1f, 1f)
            }
            .clip(quarter)
            // No ripple: the corner's own change of color and icon shows the press.
            .clickable(
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = when {
                    !open && closedBack != null -> closedBack
                    !open -> "Open menu"
                    canGoBack -> "Back"
                    else -> "Close menu"
                }
                if (open) stateDescription = name
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = if (left) 0f else this.size.width
            val fill = androidx.compose.ui.graphics.lerp(ArcPurple, ArcDark, t.coerceIn(0f, 1f))
            drawArc(fill, if (left) 270f else 180f, 90f, true, Offset(cx - r, 0f), Size(2 * r, 2 * r))
            if (!arrow) {
                val sign = if (left) 1f else -1f
                val diag = (45f * PI / 180f).toFloat()
                val pivot = Offset(cx + sign * 0.44f * r * cos(diag), r - 0.44f * r * sin(diag))
                rotate(wobbleDeg, pivot) { drawDiscs(cx, r, left, t) }
            }
        }
        if (arrow) {
            Icon(
                ToolIcons.BackArrow,
                contentDescription = null,
                tint = if (open) Color.White else ArcDark,
                modifier = Modifier
                    .offset { IntOffset(bx.roundToInt(), by.roundToInt()) }
                    .size(box)
                    .padding(box * 0.14f),
            )
        }
    }
}

/**
 * Three discs along the corner's 45 degree line. At [t] 0 they stack: a solid front disc with two
 * thick crescents behind it, pointing into the screen. At 1 they fan apart along an arc and go
 * hollow, the front one in purple.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDiscs(cx: Float, r: Float, left: Boolean, raw: Float) {
    val rad = 8.5.dp.toPx()
    val gap = 1.8.dp.toPx()
    // [raw] can pass 1 for a moment as the discs pop apart; only their spots go past.
    val t = raw.coerceIn(0f, 1f)
    val ink = androidx.compose.ui.graphics.lerp(ArcDark, Color.White, t)
    // Back to front. Stacked, each disc sits 5.5 dp further from the corner along the diagonal;
    // fanned, they open into a small cluster of three around the middle of the quarter circle.
    val sign = if (left) 1f else -1f
    val diag = (45f * PI / 180f).toFloat()
    val mid = Offset(cx + sign * 0.44f * r * cos(diag), r - 0.44f * r * sin(diag))
    val spread = 6.5.dp.toPx()
    // Cluster spots: the front disc low toward the screen's side, one low toward the corner's
    // other side, one on top.
    val fan = listOf(Offset(-sign * 0.87f, 0.5f), Offset(sign * 0.87f, 0.5f), Offset(0f, -1f))
    for (k in 2 downTo 0) {
        val stackDist = 0.36f * r + k * 5.5.dp.toPx()
        val stacked = Offset(cx + sign * stackDist * cos(diag), r - stackDist * sin(diag))
        val fanned = mid + fan[k] * spread
        val x = stacked.x + (fanned.x - stacked.x) * raw
        val y = stacked.y + (fanned.y - stacked.y) * raw
        val c = Offset(x, y)
        // A ring of the button's color around each disc keeps the one behind a crescent.
        if (t < 0.5f) drawCircle(androidx.compose.ui.graphics.lerp(ArcPurple, ArcDark, t), rad + gap * (1f - 2 * t), c)
        val front = k == 0
        val color = if (front && t > 0.5f) ArcPurple else ink
        val width = (rad * 2) * (1f - t) + 2.2.dp.toPx() * t
        if (width >= rad * 2 - 0.5f) {
            drawCircle(color, rad, c)
        } else {
            drawCircle(color, rad - width / 2f, c, style = Stroke(width))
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
            item.swatch != null || item.rainbow -> Swatch(item, minOf(w, h, 26.dp))
            item.icon == null -> GlyphLabel(item, tint, labelSp)
            else -> Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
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
