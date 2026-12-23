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
import kotlin.math.abs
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
    // The band of the ring two back, fading out going deeper than ring 2 and in coming back.
    var fading by remember { mutableStateOf<List<ArcItem>>(emptyList()) }

    // The motion, as in the motion lab: open, close, a ring deeper, and back.
    val prev = remember { intArrayOf(if (open) 1 else 0, level) }
    val prevName = remember { arrayOf(name) }
    remember {
        mo.set("tp", Rope.circle)
        if (open) {
            for (key in listOf("cd", "sp", "hol", "r1", "e1")) mo.set(key, 1f)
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
        fun ringBIn(count: Int, lead: Float = 130f) {
            mo.set("r2", 0f)
            mo.set("e2", 0f)
            for (k in 0 until 16) mo.set("b$k", 0f)
            mo.sp("r2", 1f, lead, 0.9f)
            mo.tw("e2", 1f, 300f, lead + 40f)
            for (k in 0 until count) mo.sp("b$k", 1f, lead + 110f + k * 55f, 1.1f)
        }
        fun ringBOut(count: Int) {
            for (k in 0 until count) mo.tw("b$k", 0f, 140f, (count - 1 - k) * 28f, easeIn)
            mo.tw("e2", 0f, 200f, 50f)
            mo.tw("r2", 0f, 220f, 100f, easeIn)
        }
        when {
            open && !wasOpen -> {
                backing = false
                fading = emptyList()
                for (key in listOf("band", "r2", "e2", "col", "bb", "tl", "zf")) mo.set(key, 0f)
                mo.set("tp", Rope.circle)
                for (k in 0 until 16) {
                    mo.set("a$k", 0f)
                    mo.set("b$k", 0f)
                }
                mo.tw("cd", 1f, 200f)
                mo.msp("sp", 1f, 0f)
                // The discs stay solid while they slide and turn hollow as the corner turns dark, so
                // dark discs never sit unseen on the dark corner.
                mo.set("hol", 0f)
                mo.tw("hol", 1f, 100f, 100f)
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
                fading = emptyList()
                mo.set("zf", 0f)
                val deep = wasLevel >= 2
                val a = if (deep) backItems.size else n
                val extra = if (deep) 100f else 0f
                if (deep) {
                    ringBOut(n)
                    // From a deep ring the arrow runs back into the circle and the discs spread out
                    // before the corner turns purple again, so no white circle sits on the purple.
                    mo.mtw("bb", 0f, 120f, 0f, easeIn)
                    mo.msp("tl", 0f, 0f, 0.6f, 1f, 1f)
                    mo.msp("tp", Rope.circle, 40f, 0.75f, 1f, 1f)
                    mo.msp("col", 0f, 220f, 1f, 1.5f)
                }
                for (k in 0 until a) mo.tw("a$k", 0f, 150f, extra + (a - 1 - k) * 30f, easeIn)
                mo.tw("e1", 0f, 220f, extra + 80f)
                mo.tw("r1", 0f, 230f, extra + 130f, easeIn)
                mo.msp("sp", 0f, if (deep) 420f else 170f)
                mo.tw("hol", 0f, 100f, if (deep) 620f else 250f)
                mo.tw("cd", 0f, 220f, if (deep) 560f else 200f)
                launch {
                    delay(((if (deep) 700f else 320f) / ArcFeel.SPEED).toLong())
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                }
            }
            open && level > wasLevel -> {
                backing = false
                // The ring that was up becomes the band: from full size, it squeezes down.
                if (wasLevel >= 2) {
                    // Deeper than ring 2: the band before fades away while ring 2 squeezes into its
                    // place and the new ring grows out at the same time, in one step.
                    fading = ringAt[wasLevel - 1] ?: emptyList()
                    mo.set("zf", 1f)
                    mo.tw("zf", 0f, 220f)
                    mo.set("band", 0f)
                    mo.set("r1", 1f)
                    mo.set("e1", 1f)
                    for (k in 0 until 16) mo.set("a$k", 1f)
                    mo.sp("band", 1f, 0f, 0.9f)
                    ringBIn(n, lead = 0f)
                } else {
                    mo.sp("band", 1f, 0f, 0.9f)
                    ringBIn(n)
                    cornerToArrow()
                }
            }
            open && level < wasLevel -> {
                // The ring that's left folds away while the one it came from grows out of the band.
                leaving = ringAt[wasLevel] ?: emptyList()
                backing = true
                ringBOut(leaving.size)
                if (level >= 2) {
                    // Back to ring 2 or deeper: the mirror of going deeper, in one step, with the
                    // band before fading in once the ring has grown out of its place.
                    mo.sp("band", 0f, 0f, 0.9f)
                    fading = ringAt[level - 1] ?: emptyList()
                    mo.set("zf", 0f)
                    mo.tw("zf", 1f, 240f, 180f)
                } else {
                    mo.sp("band", 0f, 140f, 0.9f)
                    cornerToCircles()
                }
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
            fading = emptyList()
            mo.set("zf", 0f)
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
                // The look is the menu's own (0.1.60); only the way it moves comes from the motion lab.
                val edge = colors.chromeBorder
                val ring = colors.chrome
                val highlight = scheme.primaryContainer
                // Ring A: the first ring, or the ring before squeezed into the band.
                val inA = lerpF(innerPx, bandIn, band)
                val outA = inA + (lerpF(outerPx, bandOut, band) - inA) * max(0f, r1)
                val inB = innerPx
                val outB = innerPx + (outerPx - innerPx) * max(0f, r2)
                val startsA = startsOf(slotA)
                val startsB = startsOf(slotB)
                val e1 = mo["e1"]
                val e2 = mo["e2"]
                val onA = slotA.mapIndexed { k, it -> if (it.on && (it.swatch == null || it.labeled)) cl(mo["a$k"] * 3f) else 0f }
                val onB = slotB.mapIndexed { k, it -> if (it.on && (it.swatch == null || it.labeled)) cl(mo["b$k"] * 3f) else 0f }
                Canvas(Modifier.matchParentSize()) {
                    fun body(ri: Float, ro: Float, alpha: Float, color: Color, starts: FloatArray, on: List<Float>, list: List<ArcItem>, e: Float, lines: Float) {
                        if (ro <= ri + 0.2f || alpha <= 0f) return
                        val m = (ri + ro) / 2f
                        val t = ro - ri
                        val tl = Offset(cx - m, cy - m)
                        val ov = Size(m * 2, m * 2)
                        drawArc(Color.Black.copy(alpha = 0.10f * alpha * lines), 270f, along(90f), false, tl, ov, style = Stroke(t + 3.dp.toPx()))
                        drawArc(color, 270f, along(90f), false, tl, ov, style = Stroke(t), alpha = alpha)
                        on.forEachIndexed { i, f ->
                            if (f > 0f && t > 8.dp.toPx()) {
                                val a0 = starts[i]
                                val sweep = starts[i + 1] - a0
                                drawArc(highlight, screenAngle(a0 + 1f), along(sweep - 2f), false, tl, ov, style = Stroke(t - 8.dp.toPx()), alpha = f * alpha * lines)
                            }
                        }
                        // A thin line between choices, except between color dots; each grows out as the edge draws on.
                        val nd = list.size - 1
                        for (i in 1..nd) {
                            if (list[i].swatch != null && list[i - 1].swatch != null) continue
                            // Staggered as the edge draws on, and every line reaches full length once the edge is done.
                            val off = 0.2f * (i - 1) * 3f / nd
                            val p = cl(e * (1f + 0.2f * 3f) - off) * lines
                            if (p <= 0f) continue
                            val a = screenAngle(starts[i]) * (PI / 180f).toFloat()
                            val r0 = ri + 9.dp.toPx()
                            val r1x = lerpF(r0, ro - 9.dp.toPx(), p)
                            if (r1x <= r0) continue
                            drawLine(edge, Offset(cx + r0 * cos(a), cy + r0 * sin(a)), Offset(cx + r1x * cos(a), cy + r1x * sin(a)), 1.dp.toPx())
                        }
                        drawArc(edge, 270f, along(90f), false, Offset(cx - ri, cy - ri), Size(ri * 2, ri * 2), style = Stroke(1.dp.toPx()), alpha = alpha * lines)
                    }
                    fun edgeOn(r: Float, e: Float, alpha: Float) {
                        if (e < 0.015f || alpha <= 0f) return
                        // The brand purple along the outer edge, drawn on like a pen with a round tip.
                        drawArc(
                            ArcPurple.copy(alpha = alpha), 270f, along(90f * min(1f, e)), false, Offset(cx - r, cy - r), Size(r * 2, r * 2),
                            style = Stroke(2.5.dp.toPx(), cap = if (e < 0.999f) StrokeCap.Round else StrokeCap.Butt),
                        )
                    }
                    // The band of the ring two back, fading out or in.
                    val zf = cl(mo["zf"])
                    if (zf > 0f && fading.isNotEmpty()) {
                        val bm = (bandIn + bandOut) / 2f
                        drawArc(ArcBand, 270f, along(90f), false, Offset(cx - bm, cy - bm), Size(bm * 2, bm * 2), style = Stroke(bandOut - bandIn), alpha = zf)
                    }
                    val fadeA = 1f - cl(band)
                    body(inA, outA, cl(r1 * 3f), androidx.compose.ui.graphics.lerp(ring, ArcBand, cl(band)), startsA, onA, slotA, e1, fadeA)
                    edgeOn(outA, e1, fadeA)
                    body(inB, outB, cl(r2 * 3f), ring, startsB, onB, slotB, e2, 1f)
                    edgeOn(outB, e2, 1f)
                }
                val zfade = cl(mo["zf"])
                if (zfade > 0f) {
                    val iconPx = with(d) { 20.dp.toPx() }
                    fading.forEachIndexed { k, item ->
                        val glyph = item.icon ?: return@forEachIndexed
                        val a = screenAngle((k + 0.5f) * 90f / fading.size) * (PI / 180f).toFloat()
                        val x = cx + bandMid * cos(a) - iconPx / 2f
                        val y = cy + bandMid * sin(a) - iconPx / 2f
                        Icon(
                            glyph,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.45f * zfade),
                            modifier = Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(20.dp).clearAndSetSemantics { },
                        )
                    }
                }
                // The choices: each grows in, its icon drawing on; the ring before rides down into the
                // band, its icons shrinking and fading to the band's faint white.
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
                                val a = screenAngle(centre) * (PI / 180f).toFloat()
                                val sc = 0.55f + 0.45f * p
                                val op = cl(p * 3f)
                                val float = Modifier.graphicsLayer {
                                    scaleX = max(0f, sc)
                                    scaleY = max(0f, sc)
                                    alpha = op
                                    val t = idleMs.floatValue
                                    if (mode != 0 && t > 0f) {
                                        translationY = sin(t / 800f + (k + idleShift) * 1.4f) * 0.9f * (1f - squeezed) * density
                                    }
                                }
                                if (squeezed > 0.001f) {
                                    // In the band, as 0.1.60 draws it: the icon alone, faint white.
                                    val glyph = item.icon
                                    if (glyph != null) {
                                        val r = lerpF(fullMid, bandMid, squeezed)
                                        val iconDp = 26.dp + (20.dp - 26.dp) * squeezed
                                        val icon = with(d) { iconDp.toPx() }
                                        val x = cx + r * cos(a) - icon / 2f
                                        val y = cy + r * sin(a) - icon / 2f
                                        Icon(
                                            glyph,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 1f - 0.55f * squeezed),
                                            modifier = Modifier
                                                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                                                .then(float)
                                                .size(iconDp)
                                                .semantics {
                                                    contentDescription = item.description
                                                    role = Role.Button
                                                    onClick { item.onClick(); true }
                                                },
                                        )
                                    }
                                } else {
                                    val chord = 2f * fullMid * sin((sweep / 2f) * (PI / 180f).toFloat())
                                    val wPx = minOf(chord - with(d) { 2.dp.toPx() }, with(d) { 84.dp.toPx() }).coerceAtLeast(1f)
                                    val x = cx + fullMid * cos(a) - wPx / 2f
                                    val y = cy + fullMid * sin(a) - hPx / 2f
                                    Box(Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.then(float)) {
                                        Wedge(item, with(d) { wPx.toDp() }, with(d) { hPx.toDp() }, size.labelSp, p)
                                    }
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
internal val ArcPurple = Color(0xFF9D8CF5)

/** The thin band of the ring before: one shade lighter than the corner, so the two read apart. */
internal val ArcBand = Color(0xFF353150)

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
            // The corner: purple, turning dark as the menu opens.
            drawArc(androidx.compose.ui.graphics.lerp(ArcPurple, ArcDark, cd), if (left) 270f else 180f, 90f, true, Offset(cx - r, 0f), Size(2 * r, 2 * r))
            if (closedArrow) return@Canvas
            drawMark(mo, mode, idleMs.floatValue, cx, r, left, cd, Offset(bx, by), boxPx)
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

/** The motion lab's trail coordinates, mapped onto the back arrow icon's 24 grid. */
internal fun labToIcon(x: Float, y: Float) = Offset(0.67426f * x + 0.19932f * y + 9.66002f, 0.02733f * x + 0.71754f * y + 11.97608f)

/**
 * The corner mark: 0.1.60's discs and back arrow, moving as the motion lab moves them. The discs
 * slide between the stack and the cluster; a ring deeper they gather into one circle, which runs
 * out as one line into the arrow, and the arrow's lower stroke flicks in last.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMark(
    mo: ArcMotion, mode: Int, t: Float, cx: Float, r: Float, left: Boolean, cd: Float, at: Offset, box: Float,
) {
    fun pulse(per: Float, ph: Float = 0f): Float {
        val q = ((t + ph) % per) / per
        return if (q < 0.14f) sin(q / 0.14f * PI.toFloat()).let { it * it } else 0f
    }
    val u = r / 82f
    var nudge = 0f
    var rot = 0f
    var peek = 0f
    var bob = 0f
    if (t > 0f) {
        if (mode == 0) { peek = pulse(4200f) * 0.3f; bob = 1f }
        if (mode == 1) rot = sin(t / 1100f) * 9f
        if (mode == 2) nudge = pulse(3200f, 600f) * 3f * u
    }
    val sp = mo["sp"]
    val col = mo["col"]
    val hol = mo["hol"]
    val pop = 1f + 0.12f * mo["pop"]
    val spv = sp + peek
    val open = cl(sp)
    val vsp = mo.velocityOf("sp")
    val vcol = mo.velocityOf("col")
    val tl = mo["tl"]
    val tp = mo["tp"]
    val bb = cl(mo["bb"])
    val ropeOn = col > 0.85f && (tl > 0.05f || tp > Rope.circle + 0.05f)
    // The arrow icon's grid, as 0.1.60 places the back arrow in the corner.
    val inset = box * 0.14f
    val unit = box * 0.72f / 24f
    fun icon(o: Offset) = Offset(at.x + inset + o.x * unit - nudge, at.y + inset + o.y * unit)
    val gather = icon(labToIcon(0f, 0f))
    val gatherR = 8.4f * 0.6743f * unit
    val arrowW = 2f * unit
    // 0.1.60's discs: stacked along the diagonal, fanned into a cluster around the quarter's middle.
    val rad = 8.5.dp.toPx()
    val gap = 1.8.dp.toPx()
    val sign = if (left) 1f else -1f
    val diag = (45f * PI / 180f).toFloat()
    val mid = Offset(cx + sign * 0.44f * r * cos(diag), r - 0.44f * r * sin(diag))
    val spread = 6.5.dp.toPx()
    val fan = listOf(Offset(-sign * 0.87f, 0.5f), Offset(sign * 0.87f, 0.5f), Offset(0f, -1f))
    val button = androidx.compose.ui.graphics.lerp(ArcPurple, ArcDark, cd)
    withTransform({ rotate(rot * -sign, mid) }) {
        for (k in 2 downTo 0) {
            val front = k == 0
            if (!front && col > 0.92f) continue
            if (front && ropeOn) continue
            val stackDist = 0.36f * r + k * 5.5.dp.toPx()
            val stacked = Offset(cx + sign * stackDist * cos(diag), r - stackDist * sin(diag))
            val fanned = mid + fan[k] * spread
            var c = stacked + (fanned - stacked) * spv
            c += Offset(0f, bob * sin(t / 650f + k * 0.9f) * 1.1f * u)
            c += (gather - c) * col
            // Squash and stretch along the way the disc is moving.
            val mv = (fanned - stacked) * vsp + (gather - fanned) * vcol
            val m = hypot(mv.x, mv.y) / u
            val a = cl(1f + 0.02f * ArcFeel.SQUASH * m * 0.12f, 0.88f, 1.12f)
            val ang = atan2(mv.y, mv.x) * 180f / PI.toFloat()
            withTransform({
                if (m > 0.01f) {
                    rotate(ang, c)
                    scale(a, 1f / a, c)
                    rotate(-ang, c)
                }
                if (pop != 1f) scale(pop, pop, gather)
            }) {
                // Closed, solid discs with a ring of the button's color around each, so the one behind
                // shows as a crescent; open, hollow rings. The two cross-fade quickly once the discs
                // have slid into place, so they never go grey on the way.
                val h = cl(hol)
                val g = cl(col * 4f)
                // Both looks stay strong through the short cross-fade, so the discs never look faint.
                val solid = cl((1f - h) * 2.5f) * (1f - g)
                val hollow = max(cl(h * 2.5f), g)
                if (solid > 0f) {
                    drawCircle(button.copy(alpha = solid), rad + gap, c)
                    drawCircle(ArcDark.copy(alpha = solid), rad, c)
                }
                if (hollow > 0f) {
                    var color = if (front) ArcPurple else Color.White
                    if (col > 0f) color = androidx.compose.ui.graphics.lerp(color, Color.White, cl(col / 0.35f))
                    val width0 = 2.2.dp.toPx()
                    val ringR = lerpF(rad - width0 / 2f, gatherR, cl(col))
                    val w = lerpF(width0, arrowW, cl(col))
                    drawCircle(color.copy(alpha = hollow), ringR, c, style = Stroke(w))
                }
            }
        }
    }
    val atRest = abs(tp - Rope.end) < 0.01f && abs(tl - (Rope.end - Rope.arrow)) < 0.01f && bb >= 0.999f && col >= 0.999f
    if (atRest) {
        // Settled, it's 0.1.60's back arrow exactly.
        val path = Path().apply {
            val a0 = icon(Offset(19f, 12f)); moveTo(a0.x, a0.y)
            val a1 = icon(Offset(5f, 12f)); lineTo(a1.x, a1.y)
            val a2 = icon(Offset(11f, 6f)); moveTo(a2.x, a2.y)
            lineTo(a1.x, a1.y)
            val a3 = icon(Offset(11f, 18f)); lineTo(a3.x, a3.y)
        }
        drawPath(path, Color.White, style = Stroke(arrowW, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        return
    }
    if (ropeOn) {
        val (a, b) = Rope.ends(tl, tp)
        val n = Rope.POINTS
        val pts = (0 until n).map { val q = Rope.at(lerpF(a, b, it / (n - 1f))); icon(labToIcon(q[0], q[1])) }
        val path = Path()
        path.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until n - 1) {
            val m = (pts[i] + pts[i + 1]) / 2f
            path.quadraticTo(pts[i].x, pts[i].y, m.x, m.y)
        }
        path.lineTo(pts[n - 1].x, pts[n - 1].y)
        drawPath(path, Color.White, style = Stroke(arrowW, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
    if (bb >= 0.015f) {
        // The arrow's lower stroke flicks in last.
        val s0 = icon(Offset(5f, 12f))
        val s1 = icon(Offset(11f, 18f))
        drawLine(Color.White, s0, s0 + (s1 - s0) * bb, arrowW, cap = StrokeCap.Round)
    }
}

/** One choice on the band. While it comes in, its icon draws on stroke by stroke. */
@Composable
private fun Wedge(item: ArcItem, w: Dp, h: Dp, labelSp: Float, p: Float = 1f) {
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
        val icon = item.icon
        when {
            item.swatch != null || item.rainbow -> Swatch(item, minOf(w, h, 26.dp))
            icon == null -> GlyphLabel(item, tint, labelSp)
            p >= 1f -> Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
            else -> {
                val strokes = remember(icon) { IconStrokes(icon) }
                Canvas(Modifier.size(26.dp)) {
                    strokes.draw(this, Offset(size.width / 2f, size.height / 2f), size.width, tint, cl(p))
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
