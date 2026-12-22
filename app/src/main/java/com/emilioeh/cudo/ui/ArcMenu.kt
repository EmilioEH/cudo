package com.emilioeh.cudo.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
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
    /** How many rings deep the menu is. */
    level: Int = 1,
) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    val reduce = rememberReduceMotion()
    val mo = remember { ArcMotion() }
    mo.instant = reduce
    val view = LocalView.current
    val d = LocalDensity.current
    val outerPx = with(d) { size.outer.toPx() }
    val innerPx = with(d) { size.inner.toPx() }
    val hubPx = with(d) { size.hub.toPx() }
    val bandOut = innerPx - with(d) { 6.dp.toPx() }
    val bandIn = hubPx + with(d) { 5.dp.toPx() }
    val fullMid = (innerPx + outerPx) / 2f
    val bandMid = (bandIn + bandOut) / 2f
    val cx = if (left) 0f else outerPx
    val cy = outerPx

    // What each level showed while open, so a ring that's left can fold away, and the last open
    // state, so the menu can fold away after it closes. Neither takes taps then.
    val ringAt = remember { HashMap<Int, List<ArcItem>>() }
    val keep = remember { arrayOf<Any>(items, backItems, level) }
    if (open && items.isNotEmpty()) {
        ringAt[level] = items
        keep[0] = items
        keep[1] = backItems
        keep[2] = level
    }
    @Suppress("UNCHECKED_CAST", "NAME_SHADOWING") val items = if (open) items else keep[0] as List<ArcItem>
    @Suppress("UNCHECKED_CAST", "NAME_SHADOWING") val backItems = if (open) backItems else keep[1] as List<ArcItem>
    val shownLevel = if (open) level else keep[2] as Int
    var leaving by remember { mutableStateOf<List<ArcItem>>(emptyList()) }
    var backing by remember { mutableStateOf(false) }

    // The motion, as in the motion lab: open, close, a ring deeper, and back.
    val prev = remember { intArrayOf(if (open) 1 else 0, level) }
    val prevName = remember { arrayOf(name) }
    remember {
        mo.set("tp", Rope.circle)
        if (open) {
            for (key in listOf("cd", "sp", "r1", "e1")) mo.set(key, 1f)
            for (k in 0 until 16) mo.set("a$k", 1f)
            if (level >= 2) {
                for (key in listOf("band", "r2", "e2", "col", "bb")) mo.set(key, 1f)
                for (k in 0 until 16) mo.set("b$k", 1f)
                mo.set("tp", Rope.end)
                mo.set("tl", Rope.end - Rope.arrow)
            }
        }
        0
    }
    LaunchedEffect(open, level, name) {
        val wasOpen = prev[0] == 1
        val wasLevel = prev[1]
        val wasName = prevName[0]
        prev[0] = if (open) 1 else 0
        prev[1] = level
        prevName[0] = name
        val n = items.size
        fun cornerToArrow() {
            mo.msp("col", 1f, 0f, 1.3f, 1.6f)
            mo.mtw("pop", 1f, 260f, 150f, popCurve)
            mo.msp("tp", Rope.end, 200f, 0.5f, 0.85f, 0.5f)
            mo.msp("tl", Rope.end - Rope.arrow, 240f, 0.42f, 1.05f, 1f)
            mo.mtw("bb", 1f, 220f, 720f, easeOut)
        }
        fun cornerToCircles() {
            mo.mtw("bb", 0f, 140f, 0f, easeIn)
            mo.msp("tl", 0f, 60f, 0.6f, 1f, 1f)
            mo.msp("tp", Rope.circle, 110f, 0.75f, 1f, 1f)
            mo.msp("col", 0f, 560f, 1f, 1.5f)
        }
        fun ringBIn(count: Int) {
            mo.set("r2", 0f)
            mo.set("e2", 0f)
            for (k in 0 until 16) mo.set("b$k", 0f)
            mo.sp("r2", 1f, 130f, 0.9f)
            mo.tw("e2", 1f, 300f, 170f)
            for (k in 0 until count) mo.sp("b$k", 1f, 240f + k * 55f, 1.1f)
        }
        fun ringBOut(count: Int) {
            for (k in 0 until count) mo.tw("b$k", 0f, 140f, (count - 1 - k) * 28f, easeIn)
            mo.tw("e2", 0f, 200f, 50f)
            mo.tw("r2", 0f, 220f, 100f, easeIn)
        }
        when {
            open && !wasOpen -> {
                backing = false
                for (key in listOf("band", "r2", "e2", "col", "bb", "tl")) mo.set(key, 0f)
                mo.set("tp", Rope.circle)
                for (k in 0 until 16) {
                    mo.set("a$k", 0f)
                    mo.set("b$k", 0f)
                }
                mo.tw("cd", 1f, 200f)
                mo.msp("sp", 1f, 0f)
                mo.sp("r1", 1f, 50f, 0.9f)
                mo.tw("e1", 1f, 300f, 90f)
                for (k in 0 until n) mo.sp("a$k", 1f, 150f + k * 55f, 1.1f)
                if (level >= 2) {
                    mo.set("band", 1f)
                    ringBIn(n)
                    cornerToArrow()
                }
            }
            !open && wasOpen -> {
                backing = false
                val a = if (wasLevel >= 2) backItems.size else n
                val extra = if (wasLevel >= 2) 100f else 0f
                if (wasLevel >= 2) {
                    ringBOut(n)
                    cornerToCircles()
                }
                for (k in 0 until a) mo.tw("a$k", 0f, 150f, extra + (a - 1 - k) * 30f, easeIn)
                mo.tw("e1", 0f, 220f, extra + 80f)
                mo.tw("r1", 0f, 230f, extra + 130f, easeIn)
                mo.msp("sp", 0f, if (wasLevel >= 2) 600f else 170f)
                mo.tw("cd", 0f, 220f, if (wasLevel >= 2) 480f else 200f)
                launch {
                    delay(((if (wasLevel >= 2) 600f else 320f) / ArcFeel.SPEED).toLong())
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                }
            }
            open && level > wasLevel -> {
                backing = false
                // The ring that was up becomes the band: from full size, it squeezes down.
                if (wasLevel >= 2) {
                    mo.set("band", 0f)
                    mo.set("r1", 1f)
                    mo.set("e1", 1f)
                    for (k in 0 until 16) mo.set("a$k", 1f)
                }
                mo.sp("band", 1f, 0f, 0.9f)
                ringBIn(n)
                if (wasLevel == 1) cornerToArrow()
            }
            open && level < wasLevel -> {
                // The ring that's left folds away while the one it came from grows out of the band.
                leaving = ringAt[wasLevel] ?: emptyList()
                backing = true
                ringBOut(leaving.size)
                mo.sp("band", 0f, 140f, 0.9f)
                if (level == 1) cornerToCircles()
            }
            open && name != wasName -> {
                // Another ring at the same level: its choices come in again.
                val front = if (level >= 2) "b" else "a"
                for (k in 0 until 16) mo.set("$front$k", 0f)
                for (k in 0 until n) mo.sp("$front$k", 1f, k * 55f, 1.1f)
            }
        }
    }
    // Frames run only while something moves.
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
    LaunchedEffect(mo.running, backing) {
        if (!mo.running && backing) {
            // Back a ring: the ring before now shows as the band again, and this one in full.
            backing = false
            leaving = emptyList()
            if (level >= 2) {
                mo.set("band", 1f)
                mo.set("r2", 1f)
                mo.set("e2", 1f)
                for (k in 0 until 16) mo.set("b$k", 1f)
            }
        }
    }
    // Idle motion: the closed corner bobs and peeks, ring 1 sways, ring 2 nudges. Only drawing
    // reads it, so it repaints and never rebuilds the menu.
    val idleMs = remember { mutableFloatStateOf(0f) }
    val idleOn = !reduce && android.os.Build.FINGERPRINT != "robolectric"
    if (idleOn) {
        LaunchedEffect(Unit) {
            var base = -1L
            while (true) withFrameNanos { t ->
                if (base < 0L) base = t
                idleMs.floatValue = (t - base) / 1e6f
            }
        }
    }
    val mode = if (!open) 0 else if (level >= 2) 2 else 1

    val slotA = if (backing) items else if (shownLevel >= 2) backItems else items
    val slotB = if (backing) leaving else if (shownLevel >= 2) items else emptyList()
    val band = mo["band"]
    val r1 = mo["r1"]
    val r2 = mo["r2"]

    val latestOpen by rememberUpdatedState(open)
    val latestItems by rememberUpdatedState(items)
    val latestBack by rememberUpdatedState(backItems)
    /** Where each choice of [list] starts along the band, in degrees from the side of the screen. */
    fun startsOf(list: List<ArcItem>): FloatArray {
        val total = list.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(0.001f)
        val s = FloatArray(list.size + 1)
        list.forEachIndexed { i, it -> s[i + 1] = s[i] + 90f * it.weight / total }
        return s
    }
    val latestStarts by rememberUpdatedState(startsOf(items))
    fun screenAngle(deg: Float): Float = if (left) 270f + deg else 270f - deg
    fun along(deg: Float): Float = if (left) deg else -deg
    val showRing = mo["cd"] > 0f || r1 > 0f || r2 > 0f
    val bandShown = band > 0.001f && slotA.isNotEmpty()

    Box(modifier.size(size.outer)) {
        if (showRing && items.isNotEmpty()) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        // Only the band itself takes touches; the board shows and works around it.
                        clip = true
                        shape = GenericShape { box, _ ->
                            val x = if (left) 0f else box.width
                            val y = box.height
                            val o = outerPx + 4.dp.toPx()
                            val n = (if (bandShown || backItems.isNotEmpty()) bandIn - 2.dp.toPx() else innerPx - 4.dp.toPx()).coerceAtLeast(0f)
                            val start = if (left) 270f else 180f
                            arcTo(Rect(x - o, y - o, x + o, y + o), start, 90f, true)
                            arcTo(Rect(x - n, y - n, x + n, y + n), start + 90f, -90f, false)
                            close()
                        }
                    }
                    .pointerInput(left, outerPx, innerPx) {
                        // A tap picks the choice by where it falls along the band, so choices
                        // close together never catch each other's taps. Taps work while it moves.
                        detectTapGestures { p ->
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
                val dark = colors.background.luminance() < 0.5f
                val edgeLine = colors.chromeBorder
                val divider = if (dark) Color(0xFF3A3756) else colors.chromeBorder
                val fill = colors.chrome
                // Ring A: the first ring, or the ring before squeezed into the band.
                val inA = lerpF(innerPx, bandIn, band)
                val outA = inA + (lerpF(outerPx, bandOut, band) - inA) * max(0f, r1)
                val inB = innerPx
                val outB = innerPx + (outerPx - innerPx) * max(0f, r2)
                val startsA = startsOf(slotA)
                val startsB = startsOf(slotB)
                val e1 = mo["e1"]
                val e2 = mo["e2"]
                Canvas(Modifier.matchParentSize()) {
                    fun ring(ri: Float, ro: Float, alpha: Float) {
                        if (ro <= ri + 0.2f || alpha <= 0f) return
                        val m = (ri + ro) / 2f
                        val t = ro - ri
                        val tl = Offset(cx - m, cy - m)
                        val ov = Size(m * 2, m * 2)
                        drawArc(Color.Black.copy(alpha = 0.16f * alpha), 270f, along(90f), false, Offset(cx - m, cy - m), ov, style = Stroke(t + 6.dp.toPx()))
                        if (dark) {
                            val g = Brush.radialGradient(
                                0.4f to Color(0xFF211F33), 1f to Color(0xFF2A2840),
                                center = Offset(cx, cy), radius = outerPx * 1.1f,
                            )
                            drawArc(g, 270f, along(90f), false, tl, ov, style = Stroke(t), alpha = alpha)
                        } else {
                            drawArc(fill, 270f, along(90f), false, tl, ov, style = Stroke(t), alpha = alpha)
                        }
                    }
                    fun dividers(starts: FloatArray, list: List<ArcItem>, ri: Float, ro: Float, e: Float, fade: Float) {
                        val nd = list.size - 1
                        for (i in 1..nd) {
                            if (list[i].swatch != null && list[i - 1].swatch != null) continue
                            val p = cl(e * 1.3f - 0.2f * (i - 1) * 3f / nd) * fade
                            if (p <= 0f) continue
                            val a = screenAngle(starts[i]) * (PI / 180f).toFloat()
                            val r0 = ri + 6.dp.toPx()
                            val r1x = lerpF(r0, ro - 6.dp.toPx(), p)
                            drawLine(divider, Offset(cx + r0 * cos(a), cy + r0 * sin(a)), Offset(cx + r1x * cos(a), cy + r1x * sin(a)), 1.dp.toPx(), cap = StrokeCap.Round)
                        }
                    }
                    fun edge(r: Float, e: Float, alpha: Float) {
                        if (e < 0.015f || alpha <= 0f) return
                        val tl = Offset(cx - r, cy - r)
                        val ov = Size(r * 2, r * 2)
                        drawIntoCanvas { c ->
                            val glow = Paint().asFrameworkPaint().apply {
                                isAntiAlias = true
                                style = android.graphics.Paint.Style.STROKE
                                strokeWidth = 6.dp.toPx()
                                strokeCap = android.graphics.Paint.Cap.ROUND
                                color = ArcPurple.copy(alpha = 0.5f * alpha).toArgb()
                                maskFilter = android.graphics.BlurMaskFilter(3.dp.toPx(), android.graphics.BlurMaskFilter.Blur.NORMAL)
                            }
                            val start = 270f
                            c.nativeCanvas.drawArc(tl.x, tl.y, tl.x + ov.width, tl.y + ov.height, start, along(90f * min(1f, e)), false, glow)
                        }
                        drawArc(ArcPurple.copy(alpha = alpha), 270f, along(90f * min(1f, e)), false, tl, ov, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                    ring(inA, outA, cl(r1 * 3f))
                    if (slotA.isNotEmpty()) dividers(startsA, slotA, inA, outA, e1, 1f - cl(band))
                    edge(outA, e1, 1f - cl(band))
                    ring(inB, outB, cl(r2 * 3f))
                    if (slotB.isNotEmpty()) {
                        dividers(startsB, slotB, inB, outB, e2, 1f)
                        drawArc(edgeLine, 270f, along(90f), false, Offset(cx - inB, cy - inB), Size(inB * 2, inB * 2), style = Stroke(1.dp.toPx()), alpha = cl(r2 * 3f))
                    }
                    edge(outB, e2, 1f)
                }
                // The choices: chips that grow, then their icons draw on.
                val thick = outerPx - innerPx
                val hPx = thick - with(d) { 6.dp.toPx() }
                for (slot in 0..1) {
                    val list = if (slot == 0) slotA else slotB
                    val starts = if (slot == 0) startsA else startsB
                    val prefix = if (slot == 0) "a" else "b"
                    val squeezed = if (slot == 0) cl(band) else 0f
                    val idleShift = if (slot == 0) 0 else 2
                    list.forEachIndexed { k, item ->
                        key(prefix, item.description) {
                            val p = mo["$prefix$k"]
                            if (p > 0.001f) {
                                val sweep = starts[k + 1] - starts[k]
                                val equal = (k + 0.5f) * 90f / list.size
                                val centre = lerpF(starts[k] + sweep / 2f, equal, squeezed)
                                val r = lerpF(fullMid, bandMid, squeezed)
                                val chord = 2f * fullMid * sin((sweep / 2f) * (PI / 180f).toFloat())
                                val wPx = minOf(chord - with(d) { 2.dp.toPx() }, with(d) { 84.dp.toPx() }).coerceAtLeast(1f)
                                val a = screenAngle(centre) * (PI / 180f).toFloat()
                                val x = cx + r * cos(a) - wPx / 2f
                                val y = cy + r * sin(a) - hPx / 2f
                                val sc = lerpF(1f, 0.5f, squeezed) * (0.55f + 0.45f * p)
                                val op = cl(p * 3f) * lerpF(1f, 0.5f, squeezed)
                                val chipR = minOf(thick * 0.315f, wPx / 2f - with(d) { 1.dp.toPx() }).coerceAtLeast(0f)
                                Box(
                                    Modifier
                                        .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                                        .graphicsLayer {
                                            scaleX = max(0f, sc)
                                            scaleY = max(0f, sc)
                                            alpha = op
                                            val t = idleMs.floatValue
                                            if (mode != 0 && t > 0f) {
                                                translationY = sin(t / 800f + (k + idleShift) * 1.4f) * 0.9f * (1f - squeezed) * density
                                            }
                                        },
                                ) {
                                    Wedge(item, with(d) { wPx.toDp() }, with(d) { hPx.toDp() }, size.labelSp, p, with(d) { chipR.toDp() })
                                }
                            }
                        }
                    }
                }
            }
        }

        Hub(open, name, canGoBack, closedBack, onHub, left, size, mo, mode, idleMs, Modifier.align(if (left) Alignment.BottomStart else Alignment.BottomEnd))
    }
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

/**
 * The corner button, as in the motion lab. Closed, it's purple with three discs stacked at 45
 * degrees. Opening, it darkens and the discs slide apart into a trefoil. A ring deeper, the discs
 * gather into one circle, which unrolls as one line into the back arrow; going back, the line
 * runs back along the same path into the circle, and the discs spread out again.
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
    mo: ArcMotion,
    mode: Int,
    idleMs: androidx.compose.runtime.MutableFloatState,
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
    val d = LocalDensity.current
    val r = with(d) { size.hub.toPx() }
    val box = size.hub * 0.62f
    val boxPx = with(d) { box.toPx() }
    val bx = if (left) r * 0.30f - boxPx * 0.25f else r - r * 0.30f - boxPx * 0.75f
    val by = r - r * 0.30f - boxPx * 0.75f
    val closedArrow = !open && closedBack != null
    val barb = remember { BarbPath() }
    Box(
        modifier
            .size(size.hub)
            .clip(quarter)
            // No ripple: the corner's own change of color and mark shows the press.
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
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
            val corner = Offset(cx, r)
            val cd = cl(mo["cd"])
            // The corner: purple, then a darker shade drawn over it as it opens, with a faint rim.
            val tl = Offset(cx - r, 0f)
            val ov = Size(2 * r, 2 * r)
            val start = if (left) 270f else 180f
            drawArc(Brush.radialGradient(listOf(Color(0xFF8A77F0), Color(0xFFADA0FA)), corner, r * 90f / 82f), start, 90f, true, tl, ov)
            if (cd > 0f) {
                drawArc(Brush.radialGradient(listOf(Color(0xFF1F1D30), Color(0xFF2E2B47)), corner, r * 90f / 82f), start, 90f, true, tl, ov, alpha = cd)
                drawArc(Color.White.copy(alpha = 0.08f * cd), start, 90f, false, tl + Offset(0.5f, 0.5f), Size(ov.width - 1f, ov.height - 1f), style = Stroke(1.dp.toPx()))
            }
            if (closedArrow) return@Canvas
            drawMark(mo, mode, idleMs.floatValue, corner, r / 82f, left, barb)
        }
        if (closedArrow) {
            Icon(
                ToolIcons.BackArrow,
                contentDescription = null,
                tint = ArcDark,
                modifier = Modifier
                    .offset { IntOffset(bx.roundToInt(), by.roundToInt()) }
                    .size(box)
                    .padding(box * 0.14f),
            )
        }
    }
}

/** The arrow's lower barb, which flicks in last, trimmed by how far it's drawn. */
private class BarbPath {
    val path: android.graphics.Path = android.graphics.Path().apply {
        moveTo(-7f, 0.3f)
        cubicTo(-3f, 3f, 1f, 5.6f, 4.5f, 8.4f)
    }
    val measure = android.graphics.PathMeasure(path, false)
    val length = measure.length
    val part = android.graphics.Path()
}

/** Disc spots in the lab's units: stacked along the diagonal, and fanned into a trefoil; front last. */
private val Stacked = listOf(floatArrayOf(-9.5f, -9.5f), floatArrayOf(-4.75f, -4.75f), floatArrayOf(0f, 0f))
private val Fanned = listOf(floatArrayOf(0f, -8.5f), floatArrayOf(-8f, 5f), floatArrayOf(8f, 5f))

/** The corner mark, as the lab's render() draws it, at [u] pixels to a lab unit. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMark(
    mo: ArcMotion, mode: Int, t: Float, corner: Offset, u: Float, left: Boolean, barb: BarbPath,
) {
    val sx = if (left) -1f else 1f
    fun pulse(per: Float, ph: Float = 0f): Float {
        val q = ((t + ph) % per) / per
        return if (q < 0.14f) sin(q / 0.14f * PI.toFloat()).let { it * it } else 0f
    }
    var mx = -40f
    var rot = 0f
    var peek = 0f
    var bob = 0f
    if (t > 0f) {
        if (mode == 0) { peek = pulse(4200f) * 0.3f; bob = 1f }
        if (mode == 1) rot = sin(t / 1100f) * 9f
        if (mode == 2) mx -= pulse(3200f, 600f) * 3f
    }
    val sp = mo["sp"]
    val col = mo["col"]
    val sq = 1f + 0.12f * mo["pop"]
    val centre = corner + Offset(sx * mx * u, -40f * u)
    val spv = sp + peek
    val open = cl(sp)
    val vsp = mo.velocityOf("sp")
    val vcol = mo.velocityOf("col")
    val tl = mo["tl"]
    val tp = mo["tp"]
    val ropeOn = col > 0.85f && (tl > 0.05f || tp > Rope.circle + 0.05f)
    withTransform({
        translate(centre.x, centre.y)
        rotate(rot * sx, Offset.Zero)
        scale(sq * u, sq * u, Offset.Zero)
    }) {
        for (i in 0..2) {
            if (i < 2 && col > 0.92f) continue
            if (i == 2 && ropeOn) continue
            var x = lerpF(Stacked[i][0], Fanned[i][0], spv) * sx
            var y = lerpF(Stacked[i][1], Fanned[i][1], spv)
            y += bob * sin(t / 650f + i * 0.9f) * 1.1f
            x = lerpF(x, 0f, col)
            y = lerpF(y, 0f, col)
            val rad = lerpF(lerpF(11f, 8.4f, open), 8.4f, cl(col))
            // Squash and stretch along the way the disc is moving.
            val mvx = ((Fanned[i][0] - Stacked[i][0]) * vsp - Fanned[i][0] * vcol) * sx
            val mvy = (Fanned[i][1] - Stacked[i][1]) * vsp - Fanned[i][1] * vcol
            val m = hypot(mvx, mvy)
            val a = cl(1f + 0.02f * ArcFeel.SQUASH * m * 0.12f, 0.88f, 1.12f)
            val ang = atan2(mvy, mvx) * 180f / PI.toFloat()
            val c = Offset(x, y)
            val stroke = when {
                open < 0.02f -> Color(0xFFA596F7)
                open < 0.5f -> ArcPurple
                i == 2 && col < 0.35f -> Color(0xFFB6A9FF)
                else -> Color.White
            }
            val width = lerpF(2.6f, 2.3f, open)
            withTransform({
                if (m > 0.01f) {
                    rotate(ang, c)
                    scale(a, 1f / a, c)
                    rotate(-ang, c)
                }
            }) {
                if (open < 1f) drawCircle(Color(0xFF16151F).copy(alpha = 1f - open), rad, c)
                drawCircle(stroke, rad, c, style = Stroke(width))
            }
        }
        if (ropeOn) {
            val (a, b) = Rope.ends(tl, tp)
            val n = Rope.POINTS
            val pts = (0 until n).map { Rope.at(lerpF(a, b, it / (n - 1f))) }
            val path = Path()
            path.moveTo(pts[0][0], pts[0][1])
            for (i in 1 until n - 1) {
                val mx2 = (pts[i][0] + pts[i + 1][0]) / 2f
                val my2 = (pts[i][1] + pts[i + 1][1]) / 2f
                path.quadraticTo(pts[i][0], pts[i][1], mx2, my2)
            }
            path.lineTo(pts[n - 1][0], pts[n - 1][1])
            drawPath(path, Color.White, style = Stroke(2.6f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
        val bb = cl(mo["bb"])
        if (bb >= 0.015f) {
            barb.part.reset()
            barb.measure.getSegment(0f, barb.length * bb, barb.part, true)
            drawPath(barb.part.asComposePath(), Color.White, style = Stroke(2.6f, cap = StrokeCap.Round))
        }
    }
}

/** One choice on the band: a chip that grows, then its icon draws on, stroke by stroke. */
@Composable
private fun Wedge(item: ArcItem, w: Dp, h: Dp, labelSp: Float, p: Float = 1f, chipR: Dp = 0.dp) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalCanvasColors.current
    val dark = colors.background.luminance() < 0.5f
    val icon = item.icon
    val plainIcon = icon != null && item.swatch == null && !item.rainbow
    val tint = when {
        item.danger -> scheme.error
        item.on && plainIcon -> scheme.onPrimaryContainer
        item.on -> scheme.primary
        dark -> Color(0xFFF1EFFA)
        else -> colors.chromeContent
    }
    val chip = when {
        item.on -> scheme.primaryContainer
        dark -> Color(0xFF34314F)
        else -> scheme.surfaceVariant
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
            icon == null -> GlyphLabel(item, tint, labelSp)
            else -> {
                val strokes = remember(icon) { IconStrokes(icon) }
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val pc = cl(p)
                    val cr = chipR.toPx()
                    if (cr > 0f) drawCircle(chip.copy(alpha = chip.alpha * cl(p * 2f) * 0.9f), cr * cl(p * 1.4f, 0f, 1.2f) / 1.2f, c)
                    strokes.draw(this, c, 24.dp.toPx(), tint, pc)
                }
            }
        }
    }
}

/**
 * An icon's strokes, measured so they can be drawn on a bit at a time: each path starts a little
 * after the one before, as the motion lab draws them.
 */
private class IconStrokes(icon: ImageVector) {
    private class Part(val contours: List<android.graphics.Path>, val lengths: FloatArray, val stroke: Float, val fill: Boolean, val whole: android.graphics.Path)
    private val parts = ArrayList<Part>()
    private val viewport = icon.viewportWidth
    private val seg = android.graphics.Path()
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }

    init {
        fun walk(g: androidx.compose.ui.graphics.vector.VectorGroup) {
            for (node in g) {
                when (node) {
                    is androidx.compose.ui.graphics.vector.VectorGroup -> walk(node)
                    is androidx.compose.ui.graphics.vector.VectorPath -> {
                        val whole = androidx.compose.ui.graphics.vector.PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
                        val m = android.graphics.PathMeasure(whole, false)
                        val contours = ArrayList<android.graphics.Path>()
                        val lengths = ArrayList<Float>()
                        do {
                            val len = m.length
                            if (len > 0f) {
                                val one = android.graphics.Path()
                                m.getSegment(0f, len, one, true)
                                contours += one
                                lengths += len
                            }
                        } while (m.nextContour())
                        parts += Part(contours, lengths.toFloatArray(), node.strokeLineWidth, node.stroke == null && node.fill != null, whole)
                    }
                    else -> Unit
                }
            }
        }
        walk(icon.root)
    }

    fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope, centre: Offset, sizePx: Float, tint: Color, p: Float) {
        val s = sizePx / viewport
        scope.drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            nc.save()
            nc.translate(centre.x - sizePx / 2f, centre.y - sizePx / 2f)
            nc.scale(s, s)
            parts.forEachIndexed { i, part ->
                val q = cl((p - 0.15f - i * 0.1f) / 0.6f)
                if (q < 0.015f) return@forEachIndexed
                if (part.fill) {
                    paint.style = android.graphics.Paint.Style.FILL
                    paint.color = tint.copy(alpha = tint.alpha * q).toArgb()
                    nc.drawPath(part.whole, paint)
                    return@forEachIndexed
                }
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = part.stroke
                paint.color = tint.toArgb()
                if (q > 0.999f) {
                    part.contours.forEach { nc.drawPath(it, paint) }
                    return@forEachIndexed
                }
                var left = part.lengths.sum() * q
                part.contours.forEachIndexed { k, contour ->
                    if (left <= 0f) return@forEachIndexed
                    val len = part.lengths[k]
                    if (left >= len) {
                        nc.drawPath(contour, paint)
                    } else {
                        val m = android.graphics.PathMeasure(contour, false)
                        seg.reset()
                        m.getSegment(0f, left, seg, true)
                        nc.drawPath(seg, paint)
                    }
                    left -= len
                }
            }
            nc.restore()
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
