package com.emilioeh.cudo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.edit.BoardEditor
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The style rail and its small panel, after Material 3's motion guide, at the arc's speed.
 *
 * Open (container transform): the tapped icon's own button grows into the panel with a spatial
 * spring at the arc icons' speed and Material's small overshoot (damping 0.8). The section icon
 * fades and shrinks out at once; the panel's header and rows fade in from a quarter of the way,
 * 30 ms apart, never bouncing; the back arrow fades and grows in as the panel lands. On the cover
 * screen the other rail icons tuck away together.
 * Back: the arrow and rows fade out first, then the panel shrinks back into the icon in a 200 ms
 * tween with no bounce, and the icon fades back in: about 250 ms in all.
 * Switch (open screen): the rows fade out, the highlight slides to the new icon, the new rows fade in.
 */

/** Material's default spatial damping (0.8) on the arc's spring, whose own damping is 0.32. */
private const val PANEL_ZF = 2.5f
/** The arc icons' speed. */
private const val PANEL_STIFF = 1.1f
/** Material's fast spatial damping (0.6), for the small highlight. */
private const val SMALL_ZF = 1.9f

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
    val colors = LocalCanvasColors.current

    // Where things are, in the root's space.
    var stageAt by remember { mutableStateOf(Offset.Zero) }
    var railTop by remember { mutableStateOf(Offset.Zero) }
    val slots = remember { mutableStateMapOf<String, Offset>() }

    // The section the panel shows (kept while it closes).
    var shown by remember { mutableStateOf<String?>(null) }
    var prev by remember { mutableStateOf<String?>(null) }
    var switchTo by remember { mutableStateOf<String?>(null) }
    // Bumped when the open screen swaps sections, so the new rows fade in.
    var restagger by remember { mutableStateOf(0) }
    // The panel's place, in the root's space.
    var panelAt by remember { mutableStateOf<Offset?>(null) }

    val focusedNow by rememberUpdatedState(focusedTitle)
    val titles = sections.map { it.title }
    val half = with(d) { 24.dp.toPx() }

    fun rowsOut() { for (k in 0 until 16) mo.set("rw$k", 0f) }
    fun rowsIn(start: Float) {
        val n = (sections.firstOrNull { it.title == (switchTo ?: shown ?: focusedTitle) }?.rows?.size ?: 0).coerceAtMost(16)
        for (k in 0 until 16) if (k >= n) mo.set("rw$k", 1f)
        // Effects never overshoot: a short fade each, 30 ms apart, the gaps capped past six rows.
        for (k in 0 until n) mo.tw("rw$k", 1f, 150f, delay = start + min(k, 6) * 30f, ease = easeOut)
    }
    fun fadeOutRows(dur: Float) { for (k in 0 until 16) mo.tw("rw$k", 0f, dur, ease = easeIn) }

    // The icons that have come in; one that joins while the rail is already on comes in by itself.
    val entered = remember { HashSet<String>() }

    // When the rail comes on (an item picked), its icons come in one after another, like the ring's.
    LaunchedEffect(Unit) {
        for (k in 0 until 16) mo.set("rw$k", 1f)
        mo.set("hd", 1f)
        mo.set("ba", 1f)
        entered += titles
        if (android.os.Build.FINGERPRINT == "robolectric" && !RailTesting.enter) {
            // Tests that aren't about this start with the rail already in.
            mo.set("re", 1f)
            titles.forEach { mo.set("en:$it", 1f) }
            return@LaunchedEffect
        }
        mo.set("re", 0f)
        titles.forEachIndexed { k, t ->
            mo.set("en:$t", 0f)
            mo.sp("en:$t", 1f, delay = 40f + k * 55f, stiff = 1.1f)
        }
        mo.tw("re", 1f, 220f)
    }

    LaunchedEffect(titles) {
        titles.filter(entered::add).forEachIndexed { k, t ->
            if (android.os.Build.FINGERPRINT == "robolectric" && !RailTesting.enter) {
                mo.set("en:$t", 1f)
            } else {
                mo.set("en:$t", 0f)
                mo.sp("en:$t", 1f, delay = k * 40f, stiff = 1.1f)
            }
        }
    }

    LaunchedEffect(focusedTitle) {
        val was = prev
        prev = focusedTitle
        when {
            // Open from the rail: the icon's button grows into the panel.
            was == null && focusedTitle != null -> {
                shown = focusedTitle
                switchTo = null
                mo.set("pn", 0f)
                mo.set("hd", 0f)
                mo.set("ba", 0f)
                rowsOut()
                mo.sp("pn", 1f, stiff = PANEL_STIFF, zf = PANEL_ZF)
                // What's on the panel fades in from a quarter of the way, never bouncing.
                mo.tw("hd", 1f, 150f, delay = 80f, ease = easeOut)
                rowsIn(80f)
                // The icon swap: the section icon goes quickly, the back arrow comes in as the panel lands.
                mo.tw("ba", 1f, 150f, delay = 150f, ease = easeOut)
                if (!openScreen) {
                    mo.set("io", 1f)
                    mo.tw("io", 0f, 90f, ease = easeIn)
                    // The other icons tuck away together, and the rail's outline closes with them.
                    for (t in titles) if (t != focusedTitle) mo.tw("tk:$t", 1f, 200f)
                    mo.tw("rb", 1f, 200f)
                } else {
                    mo.set("hy", slotY(slots[focusedTitle], railTop))
                    mo.tw("hl", 1f, 150f)
                }
            }
            // Back to the rail: everything at once and quicker than opening.
            was != null && focusedTitle == null -> {
                switchTo = null
                mo.tw("ba", 0f, 75f, ease = easeIn)
                mo.tw("hd", 0f, 100f, ease = easeIn)
                fadeOutRows(100f)
                mo.tw("pn", 0f, 200f, delay = 50f, ease = inOut)
                if (!openScreen) {
                    mo.set("io", 0f)
                    mo.tw("io", 1f, 100f, delay = 150f, ease = easeOut)
                    for (t in titles) if (t != shown) mo.tw("tk:$t", 0f, 200f, delay = 50f)
                    mo.tw("rb", 0f, 200f, delay = 50f)
                } else {
                    mo.tw("hl", 0f, 150f, delay = 100f)
                }
            }
            // Another section on the open screen: fade through, the highlight slides between.
            was != null && focusedTitle != null -> {
                switchTo = focusedTitle
                mo.tw("hd", 0f, 90f, ease = easeIn)
                fadeOutRows(90f)
                mo.sp("hy", slotY(slots[focusedTitle], railTop), stiff = PANEL_STIFF, zf = SMALL_ZF)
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
    // At rest: closed, the panel goes.
    LaunchedEffect(mo.running, focusedTitle) {
        if (mo.running) return@LaunchedEffect
        switchTo?.let {
            shown = it
            switchTo = null
            restagger++
        }
        if (focusedTitle == null) shown = null else if (shown == null || !openScreen) shown = focusedTitle
    }

    LaunchedEffect(restagger) {
        if (restagger == 0) return@LaunchedEffect
        rowsOut()
        mo.tw("hd", 1f, 150f, ease = easeOut)
        rowsIn(0f)
    }

    // Switching on the open screen: swap once the old rows are gone and the highlight is nearly there.
    val pending = switchTo
    if (openScreen && pending != null && shown != null && shown != pending) {
        val target = slotY(slots[pending], railTop)
        val from = slotY(slots[shown], railTop)
        val span = abs(target - from).coerceAtLeast(1f)
        if (abs(mo["hy"] - target) < span * 0.3f && mo["hd"] < 0.05f) {
            shown = pending
            switchTo = null
            restagger++
        }
    }

    val section = sections.firstOrNull { it.title == shown } ?: sections.firstOrNull { it.title == focusedTitle }

    val railLook = remember(openScreen) {
        RailLook(
            railAt = { railTop = it },
            slotAt = { t, at -> slots[t] = at },
            shift = { t ->
                // Coming on, each icon slides in from the edge a little, with the ring's spring.
                val enterShift = Offset((1f - mo["en:$t"]) * 20.dp.value * d.density, 0f)
                enterShift + if (openScreen) Offset.Zero else {
                    // Tucked: drawn toward the tapped icon's slot.
                    val k = cl(mo["tk:$t"])
                    val to = slots[shown ?: ""]
                    val me = slots[t]
                    if (to == null || me == null) Offset.Zero else (to - me) * (0.5f * k)
                }
            },
            alpha = { t ->
                val enter = cl(mo["en:$t"] * 1.6f)
                enter * when {
                    // The tapped icon is drawn above the panel while it swaps out and back.
                    !openScreen && t == shown -> if (mo["pn"] > 0.001f || mo.running) 0f else 1f
                    !openScreen -> 1f - cl(mo["tk:$t"])
                    else -> 1f
                }
            },
            capsule = { h ->
                if (openScreen) {
                    floatArrayOf(cl(mo["re"]), 0f, h)
                } else {
                    // Cover screen: the outline closes in round the tapped icon as the others tuck, then goes.
                    val k = inOut(cl(mo["rb"]))
                    val half2 = 26.dp.value * d.density
                    val y = slotY(slots[shown ?: ""], railTop)
                    floatArrayOf((1f - k) * cl(mo["re"]), lerpF(0f, y - half2, k), lerpF(h, y + half2, k))
                }
            },
            highlight = {
                if (!openScreen) null else {
                    val a = cl(mo["hl"])
                    if (a <= 0f) null else {
                        val v = abs(mo.velocityOf("hy"))
                        val base = 48.dp.value * d.density
                        val h = (base + v * 0.018f * ArcFeel.SQUASH).coerceIn(base, base * 1.5f)
                        Triple(mo["hy"], h, a)
                    }
                }
            },
        )
    }
    val panelLook = remember(openScreen) {
        PanelLook(
            grow = { mo["pn"] },
            from = {
                val s = slots[shown ?: focusedNow ?: ""]
                val p = panelAt
                if (s == null || p == null) null else {
                    val c = s - p
                    Rect(c.x - half, c.y - half, c.x + half, c.y + half)
                }
            },
            stretch = {
                // The arc's squash, on the container only and only while it grows.
                if (focusedNow == null) 1f else cl(1f + 0.012f * ArcFeel.SQUASH * abs(mo.velocityOf("pn")), 1f, 1.06f)
            },
            back = { mo["ba"] },
            header = { mo["hd"] },
            row = { k -> mo["rw$k"] },
        )
    }

    Box(
        modifier.onGloballyPositioned { stageAt = it.positionInRoot() },
        contentAlignment = Alignment.CenterEnd,
    ) {
        @Composable
        fun Panel() {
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
                        .onGloballyPositioned { panelAt = it.positionInRoot() },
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
        // The open screen's panel grows out from under the rail; the cover screen's grows over it.
        if (openScreen) {
            Panel()
            Rail()
        } else {
            Rail()
            Panel()
        }
        // Cover screen: the tapped icon, above the growing panel, fades and shrinks out (and back in).
        val icon = sections.firstOrNull { it.title == shown }
        if (!openScreen && icon != null && mo.running && mo["io"] > 0.001f) {
            val tint = colors.chromeContent
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        val p = (slots[icon.title] ?: Offset.Zero) - stageAt
                        IntOffset((p.x - half).roundToInt(), (p.y - half).roundToInt())
                    }
                    .size(48.dp)
                    .graphicsLayer {
                        val a = cl(mo["io"])
                        alpha = a
                        scaleX = 0.8f + 0.2f * a
                        scaleY = 0.8f + 0.2f * a
                    },
                contentAlignment = Alignment.Center,
            ) { RailIcon(icon, tint) }
        }
    }
}

/** For review renders: play the rail's entrance under tests too. */
internal object RailTesting {
    var enter = false
}

/** An icon's middle, measured from the rail's top. */
private fun slotY(slot: Offset?, railTop: Offset): Float = (slot?.y ?: railTop.y) - railTop.y
