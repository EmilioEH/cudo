package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.edit.BoardEditor
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The style rail and its small panel, moving with the corner menu's feel: the same springs and
 * tweens (ArcMotion), at Emilio's speed 1.0, bounce 1.0, squash 1.4 and icon speed 0.8.
 *
 * Open: the tapped icon leads. It flies to the panel's back-arrow spot while the panel grows out
 * behind it with the arc's overshoot, its shape (never its rows) squashing along the slide. Once
 * landed, the icon gathers and redraws itself into the back arrow, at the icon speed. On the
 * cover screen the other icons tuck toward the tapped one, one after another, and hide behind the
 * panel. Back plays it all in reverse. On the open screen, switching sections slides the rail's
 * highlight to the new icon, stretching as it goes, and the panel's rows swap as it lands.
 */

@Composable
fun RailStage(
    editor: BoardEditor,
    sections: List<PropSection>,
    focusedTitle: String?,
    openScreen: Boolean,
    onOpen: (String?) -> Unit,
    onFull: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = rememberReduceMotion()
    val mo = remember { ArcMotion() }
    mo.instant = reduce
    val d = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val colors = LocalCanvasColors.current

    // Where things are, in the stage's own space.
    var stageAt by remember { mutableStateOf(Offset.Zero) }
    var railTop by remember { mutableStateOf(Offset.Zero) }
    val slots = remember { mutableStateMapOf<String, Offset>() }

    // The section the panel shows (kept while it slides away), and the one the icon flies for.
    var shown by remember { mutableStateOf<String?>(null) }
    var flyer by remember { mutableStateOf<String?>(null) }
    var flyFrom by remember { mutableStateOf(Offset.Zero) }
    var prev by remember { mutableStateOf<String?>(null) }
    var switchTo by remember { mutableStateOf<String?>(null) }
    // Going back, the icon leaves from where the arrow was, not from the panel as it slides away.
    var arrowLeft by remember { mutableStateOf<Offset?>(null) }
    // The panel's place before the motion slides it, in the root's space.
    var panelAt by remember { mutableStateOf<Offset?>(null) }

    val focusedNow by rememberUpdatedState(focusedTitle)
    val titles = sections.map { it.title }
    fun rank(of: String, from: String): Int {
        val a = titles.indexOf(of)
        val b = titles.indexOf(from)
        return if (a < 0 || b < 0) 0 else abs(a - b)
    }

    val panelW = with(d) { panelWidth(openScreen).toPx() }
    val railRoomPx = if (openScreen) with(d) { (RAIL_WIDTH + RAIL_GAP).toPx() } else 0f
    val edgePx = with(d) { 24.dp.toPx() }
    fun panelTx(p: Float) = if (openScreen) (1f - p) * (panelW * 0.55f + railRoomPx * 0.3f) else (1f - min(p, 1f)) * (panelW + edgePx)
    // The back arrow's middle on the panel, wherever the motion has slid it.
    val arrowIn = with(d) { Offset((2.dp + 24.dp).toPx(), (4.dp + 24.dp).toPx()) }
    fun arrowNow(): Offset? = panelAt?.let { it + arrowIn + Offset(panelTx(mo["pn"]), 0f) }

    LaunchedEffect(focusedTitle) {
        val was = prev
        prev = focusedTitle
        when {
            // Open from the rail.
            was == null && focusedTitle != null -> {
                shown = focusedTitle
                flyer = focusedTitle
                arrowLeft = null
                flyFrom = slots[focusedTitle] ?: Offset.Zero
                mo.set("ic", 0f)
                mo.set("mk", 0f)
                mo.set("pn", 0f)
                mo.sp("ic", 1f, stiff = 0.9f, zf = 1.6f)
                mo.sp("pn", 1f, delay = 70f, zf = 1.4f)
                mo.mtw("mk", 1f, 300f, delay = 300f)
                if (!openScreen) {
                    for (t in titles) if (t != focusedTitle) mo.sp("tk:$t", 1f, delay = 30f * rank(t, focusedTitle), stiff = 1.1f, zf = 1.6f)
                    // The rail's outline draws in round the tapped icon with the others, never left empty.
                    mo.tw("rb", 1f, 240f, delay = 0f)
                } else {
                    mo.set("hy", slotY(slots[focusedTitle], railTop))
                    mo.tw("hl", 1f, 180f, delay = 120f)
                }
            }
            // Back to the rail.
            was != null && focusedTitle == null -> {
                flyer = shown
                flyFrom = slots[shown] ?: flyFrom
                arrowLeft = arrowNow()
                mo.mtw("mk", 0f, 220f)
                mo.tw("pn", 0f, 240f, delay = 180f)
                mo.sp("ic", 0f, delay = 320f, stiff = 0.9f, zf = 1.6f)
                if (!openScreen) {
                    val from = shown ?: ""
                    val far = titles.maxOfOrNull { rank(it, from) } ?: 0
                    for (t in titles) if (t != from) mo.sp("tk:$t", 0f, delay = 320f + 30f * (far - rank(t, from)), stiff = 1.1f, zf = 1.6f)
                    mo.tw("rb", 0f, 260f, delay = 300f)
                } else {
                    mo.tw("hl", 0f, 200f, delay = 160f)
                }
            }
            // Another section on the open screen: the highlight slides, the rows swap as it lands.
            was != null && focusedTitle != null -> {
                flyer = null
                switchTo = focusedTitle
                mo.sp("hy", slotY(slots[focusedTitle], railTop))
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
    // At rest: closed, the panel goes; open, the icon has become the back arrow.
    LaunchedEffect(mo.running, focusedTitle) {
        if (mo.running) return@LaunchedEffect
        flyer = null
        switchTo?.let { shown = it }
        switchTo = null
        if (focusedTitle == null) shown = null else if (shown == null || !openScreen) shown = focusedTitle
    }

    // Switching on the open screen: swap the rows once the highlight is nearly there.
    val pending = switchTo
    if (openScreen && pending != null && shown != null && shown != pending) {
        val target = slotY(slots[pending], railTop)
        val from = slotY(slots[shown], railTop)
        val span = abs(target - from).coerceAtLeast(1f)
        if (abs(mo["hy"] - target) < span * 0.3f) {
            shown = pending
            switchTo = null
        }
    }

    val section = sections.firstOrNull { it.title == shown } ?: sections.firstOrNull { it.title == focusedTitle }
    val flying = flyer != null && (mo.running)

    val railLook = remember(openScreen) {
        RailLook(
            railAt = { railTop = it },
            slotAt = { t, at -> slots[t] = at },
            shift = { t ->
                if (openScreen) Offset.Zero else {
                    // Tucked: drawn toward the tapped icon's slot.
                    val k = cl(mo["tk:$t"], 0f, 1.2f)
                    val to = slots[flyer ?: shown ?: ""]
                    val me = slots[t]
                    if (to == null || me == null) Offset.Zero else (to - me) * k
                }
            },
            alpha = { t ->
                when {
                    !openScreen && t == (flyer ?: shown) && (flyer != null || shown != null) -> if (mo["pn"] > 0.001f || mo.running) 0f else 1f
                    !openScreen -> 1f - cl((mo["tk:$t"] - 0.55f) / 0.45f)
                    else -> 1f
                }
            },
            capsule = { h ->
                // Cover screen: the outline closes in round the tapped icon as the others tuck in, then goes.
                val k = if (openScreen) 0f else inOut(cl(mo["rb"]))
                val half = 26.dp.value * d.density
                val y = slotY(slots[flyer ?: shown ?: ""], railTop)
                floatArrayOf(1f - cl((k - 0.55f) / 0.45f), lerpF(0f, y - half, k), lerpF(h, y + half, k))
            },
            highlight = {
                if (!openScreen) null else {
                    val a = cl(mo["hl"])
                    if (a <= 0f) null else {
                        val v = abs(mo.velocityOf("hy"))
                        val base = 48.dp.value * d.density
                        val h = (base + v * 0.018f * ArcFeel.SQUASH).coerceIn(base, base * 2f)
                        Triple(mo["hy"], h, a)
                    }
                }
            },
        )
    }
    val panelLook = remember(openScreen) {
        PanelLook(
            scaleX = {
                // The arc's overshoot goes into the shape, and it stretches along the slide.
                val p = mo["pn"]
                val over = if (p > 1f) 1f + (p - 1f) * 0.6f else 1f
                // Only on the way out: going back it slides away clean.
                val v = if (focusedNow == null) 0f else abs(mo.velocityOf("pn"))
                over * cl(1f + 0.012f * ArcFeel.SQUASH * v, 1f, 1.12f)
            },
            scaleY = {
                val v = if (focusedNow == null) 0f else abs(mo.velocityOf("pn"))
                1f / cl(1f + 0.012f * ArcFeel.SQUASH * v, 1f, 1.12f)
            },
            backAt = { },
            backAlpha = { if (flyer != null && mo.running) 0f else 1f },
        )
    }

    Box(
        modifier.onGloballyPositioned { stageAt = it.positionInRoot() },
        contentAlignment = Alignment.CenterEnd,
    ) {
        // On the open screen the panel grows out from under the rail; on the cover screen it slides over it.
        @Composable
        fun Panel() {
        // The panel, under the rail on the open screen so it grows out from behind it.
        if (section != null) {
            FocusPanel(
                editor,
                section,
                openScreen,
                onBack = { onOpen(null) },
                edge = !openScreen,
                motion = panelLook,
                modifier = Modifier
                    .padding(end = if (openScreen) RAIL_WIDTH + RAIL_GAP else 0.dp)
                    .onGloballyPositioned { panelAt = it.positionInRoot() }
                    .graphicsLayer {
                        val p = mo["pn"]
                        translationX = panelTx(p)
                        if (openScreen) alpha = cl(p * 2.5f)
                    },
            )
        }
        }
        @Composable
        fun Rail() {
        StyleRail(
            sections = sections,
            open = focusedTitle,
            onOpen = onOpen,
            onFull = onFull,
            enabled = openScreen || focusedTitle == null,
            modifier = Modifier
                .padding(end = if (openScreen) 0.dp else RAIL_GAP)
                .graphicsLayer {
                    // Hidden behind the panel on the cover screen, and out of reach there.
                    if (!openScreen && focusedTitle != null && !mo.running) alpha = 0f
                },
            look = railLook,
        )
        }
        if (openScreen) {
            Panel()
            Rail()
        } else {
            Rail()
            Panel()
        }
        // The flying icon: it leads to the back arrow's spot, then redraws itself into the arrow.
        val fs = sections.firstOrNull { it.title == flyer }
        if (flying && fs != null) {
            val tint = colors.chromeContent
            val arrowTint = scheme.onSurface
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        val p = ghostAt(flyFrom - stageAt, ((if (focusedTitle == null) arrowLeft else null) ?: arrowNow() ?: flyFrom) - stageAt, mo["ic"], 24.dp.toPx(), if (openScreen) railTop.x - stageAt.x - RAIL_GAP.toPx() / 2f else null)
                        val half = 24.dp.toPx()
                        IntOffset((p.x - half).roundToInt(), (p.y - half).roundToInt())
                    }
                    .size(48.dp)
                    .graphicsLayer {
                        // Squash and stretch only while it flies, capped like the arc's discs so it stays
                        // round; landed and while it redraws into the arrow, it's a circle.
                        val travelling = mo["mk"] <= 0.001f && abs(mo["ic"] - (if (focusedTitle == null) 0f else 1f)) > 0.04f
                        if (travelling) {
                            val v = mo.velocityOf("ic")
                            val dv = ((arrowLeft ?: arrowNow() ?: flyFrom) - flyFrom) * v
                            val m = hypot(dv.x, dv.y) / density
                            val a = cl(1f + 0.00025f * ArcFeel.SQUASH * m, 1f, 1.08f)
                            val ang = atan2(dv.y, dv.x)
                            val sx = 1f + (a - 1f) * abs(kotlin.math.cos(ang))
                            val sy = 1f + (a - 1f) * abs(kotlin.math.sin(ang))
                            scaleX = sx / kotlin.math.sqrt(sy)
                            scaleY = sy / kotlin.math.sqrt(sx)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                // The icon gathers in…
                Box(
                    Modifier.graphicsLayer {
                        val g = cl(mo["mk"] / 0.45f)
                        val s = 1f - 0.55f * easeIn(g)
                        scaleX = s
                        scaleY = s
                        alpha = 1f - cl((mo["mk"] - 0.25f) / 0.25f)
                    },
                ) { RailIcon(fs, tint) }
                // …then the arrow draws on: the shaft from right to left, then the barbs flick out.
                Canvas(Modifier.size(24.dp)) {
                    val m2 = mo["mk"]
                    val shaft = easeOut(cl((m2 - 0.3f) / 0.45f))
                    val barbs = easeOut(cl((m2 - 0.68f) / 0.32f))
                    if (shaft <= 0f) return@Canvas
                    val u = size.width / 24f
                    val w = 2f * u
                    val tipX = lerpF(19f, 5f, shaft)
                    drawLine(arrowTint, Offset(19f * u, 12f * u), Offset(tipX * u, 12f * u), w, StrokeCap.Round)
                    if (barbs > 0f) {
                        drawLine(arrowTint, Offset(5f * u, 12f * u), Offset(lerpF(5f, 11f, barbs) * u, lerpF(12f, 6f, barbs) * u), w, StrokeCap.Round)
                        drawLine(arrowTint, Offset(5f * u, 12f * u), Offset(lerpF(5f, 11f, barbs) * u, lerpF(12f, 18f, barbs) * u), w, StrokeCap.Round)
                    }
                }
            }
        }
    }
}

/** An icon's middle, measured from the rail's top. */
private fun slotY(slot: Offset?, railTop: Offset): Float = (slot?.y ?: railTop.y) - railTop.y

/**
 * The flying icon's path, from its slot to the back arrow: along the rail's line (cover) or
 * the seam between panel and rail (open screen) to the header's height, round soft corners,
 * then along the header. It never cuts across the panel's rows. Past the arrow it carries on
 * with the spring.
 */
private fun ghostAt(from: Offset, to: Offset, t: Float, corner: Float, seamX: Float?): Offset {
    val pts = if (seamX != null) {
        listOf(from, Offset(seamX, from.y), Offset(seamX, to.y), to)
    } else {
        listOf(from, Offset(from.x, to.y), to)
    }
    // Straight runs between rounded corners.
    data class Seg(val a: Offset, val b: Offset, val c: Offset?, val len: Float)
    val segs = ArrayList<Seg>()
    var start = pts[0]
    for (i in 1 until pts.size - 1) {
        val p = pts[i]
        val inLen = hypot(p.x - pts[i - 1].x, p.y - pts[i - 1].y)
        val outLen = hypot(pts[i + 1].x - p.x, pts[i + 1].y - p.y)
        val r = minOf(corner, inLen / 2f, outLen / 2f)
        val uIn = if (inLen > 0f) (p - pts[i - 1]) / inLen else Offset.Zero
        val uOut = if (outLen > 0f) (pts[i + 1] - p) / outLen else Offset.Zero
        val a = p - uIn * r
        val b = p + uOut * r
        segs += Seg(start, a, null, hypot(a.x - start.x, a.y - start.y))
        segs += Seg(a, b, p, hypot(b.x - a.x, b.y - a.y) * 1.1f)
        start = b
    }
    val end = pts.last()
    segs += Seg(start, end, null, hypot(end.x - start.x, end.y - start.y))
    val total = segs.sumOf { it.len.toDouble() }.toFloat()
    if (total < 1f) return to
    var d = cl(t) * total
    var at = end
    for (sg in segs) {
        if (d <= sg.len || sg === segs.last()) {
            val k = if (sg.len > 0f) cl(d / sg.len) else 1f
            at = if (sg.c == null) sg.a + (sg.b - sg.a) * k else {
                val q1 = sg.a + (sg.c - sg.a) * k
                val q2 = sg.c + (sg.b - sg.c) * k
                q1 + (q2 - q1) * k
            }
            break
        }
        d -= sg.len
    }
    val last = segs.last()
    val dir = if (last.len > 0f) (last.b - last.a) / last.len else Offset.Zero
    return at + dir * total * (max(t, 1f) - 1f)
}
