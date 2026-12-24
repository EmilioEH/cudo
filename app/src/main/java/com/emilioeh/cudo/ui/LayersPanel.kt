package com.emilioeh.cudo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.hiddenIds
import com.emilioeh.cudo.model.insideFrame
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Frames and layers, after Figma: one tree, each item folded under the frame it sits in, the top
 * of a list being what's in front. It moves with the style rail's Material motion: the panel grows
 * out of its handle with a small overshoot and its rows fade in 30 ms apart; it closes in 250 ms
 * with no bounce. Rows that appear or go fade, and the rows around them slide on the same spring.
 */

/** The rail's spring: the arc icons' speed with Material's small overshoot (damping 0.8). */
internal const val PANEL_STIFFNESS = 271f
internal const val PANEL_DAMPING = 0.8f
private val easeInCubic = Easing { it * it * it }
private val easeOutCubic = Easing { 1f - (1f - it) * (1f - it) * (1f - it) }
private val inOutCubic = Easing { p -> if (p < 0.5f) 4f * p * p * p else 1f - (-2f * p + 2f).let { it * it * it } / 2f }

/** What a row in the layers list shows for [item]. */
internal fun layerName(item: Item): String {
    val words = when (item.kind) {
        ItemKind.Frame -> item.frameTitle()
        ItemKind.Photo -> item.title.trim()
        ItemKind.Sticky, ItemKind.Text -> item.text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        ItemKind.Icon -> item.glyph.replace('_', ' ')
        else -> ""
    }
    val kind = if (item.kind == ItemKind.Sticky) "Note" else kindName(item)
    return when {
        words.isEmpty() -> kind
        item.kind == ItemKind.Frame || item.kind == ItemKind.Photo -> words
        else -> "$kind: ${words.take(40)}"
    }
}

fun layerIcon(item: Item): ImageVector = when (item.kind) {
    ItemKind.Sticky -> ToolIcons.Sticky
    ItemKind.Text -> ToolIcons.Text
    ItemKind.Box -> shapeIcon(item.shape)
    ItemKind.Photo -> when {
        item.isStitch -> ToolIcons.Stitch
        item.isCollage -> ToolIcons.Collage
        else -> ToolIcons.Photo
    }
    ItemKind.Frame -> ToolIcons.Frame
    ItemKind.Line -> if (item.endHead || item.startHead) ToolIcons.Arrow else ToolIcons.Line
    ItemKind.Icon -> ToolIcons.Icon
    ItemKind.Draw -> ToolIcons.Scribble
}

/** One item in the tree, with what sits inside it (frames only), front first. */
class LayerNode(val item: Item, val children: List<LayerNode>) {
    val isFrame get() = item.kind == ItemKind.Frame

    /** Every item under this one, at any depth. */
    fun descendants(): List<Item> = children.flatMap { listOf(it.item) + it.descendants() }
}

/**
 * The board as a tree: each item under the smallest frame it sits in (in front of the frame, with
 * its middle on it), frames inside frames too. Each list runs front to back, like Figma's.
 */
fun layerTree(items: List<Item>): List<LayerNode> {
    val frames = items.filter { it.kind == ItemKind.Frame }
    val parent = HashMap<String, Item>()
    if (frames.isNotEmpty()) {
        val inside = frames.associate { f -> f.id to insideFrame(f, items).map { it.id }.toHashSet() }
        for (item in items) {
            val holders = frames.filter { it.id != item.id && item.id in inside.getValue(it.id) }
            holders.minByOrNull { it.w * it.h }?.let { parent[item.id] = it }
        }
    }
    val kids = HashMap<String?, MutableList<Item>>()
    for (item in items) kids.getOrPut(parent[item.id]?.id) { ArrayList() } += item
    fun build(of: String?): List<LayerNode> =
        (kids[of] ?: emptyList<Item>()).asReversed().map { LayerNode(it, if (it.kind == ItemKind.Frame) build(it.id) else emptyList()) }
    return build(null)
}

/** The innermost frame under the middle of the screen, the one you're looking at. */
fun frameInView(editor: BoardEditor): Item? {
    val v = editor.viewBounds()
    val cx = (v[0] + v[2]) / 2f
    val cy = (v[1] + v[3]) / 2f
    return editor.items.filter { it.kind == ItemKind.Frame && it.covers(cx, cy) }.minByOrNull { it.w * it.h }
}

private fun findNode(nodes: List<LayerNode>, id: String): LayerNode? {
    for (n in nodes) {
        if (n.item.id == id) return n
        findNode(n.children, id)?.let { return it }
    }
    return null
}

/** A row on screen: an item at a depth, or the "Not in a frame" header. */
private class LayerRow(val key: String, val node: LayerNode?, val depth: Int, val parentKey: String?, val groupCount: Int = 0)

/** A rounded rect at [r], not filling its layer: a panel growing out of where it came from. */
private class GrowShape(val r: Rect, val start: Float, val end: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(
            RoundRect(
                r.left, r.top, r.right, r.bottom,
                topLeftCornerRadius = CornerRadius(start), topRightCornerRadius = CornerRadius(end),
                bottomRightCornerRadius = CornerRadius(end), bottomLeftCornerRadius = CornerRadius(start),
            ),
        )
}

/** Fades for the panel's content, from the drawer's clock: the header, then each row 30 ms apart. */
class DrawerFades(val header: () -> Float, val row: (Int) -> Float)

/**
 * The left drawer: its panel grows out of the handle (Material's container transform) on the
 * rail's spring, and the handle rides on its edge. Closing, the content fades, then it shrinks back.
 */
@Composable
fun LeftDrawer(
    open: Boolean,
    width: Dp,
    modifier: Modifier = Modifier,
    handleW: Dp = 32.dp,
    handleH: Dp = 84.dp,
    content: @Composable (DrawerFades) -> Unit,
) {
    val reduce = rememberReduceMotion()
    val grow = remember { Animatable(if (open) 1f else 0f) }
    val clock = remember { Animatable(if (open) 1000f else 0f) }
    val gone = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (reduce) {
            grow.snapTo(if (open) 1f else 0f)
            clock.snapTo(1000f)
            gone.snapTo(if (open) 0f else 1f)
            return@LaunchedEffect
        }
        if (open) {
            gone.snapTo(0f)
            if (grow.value < 0.01f) clock.snapTo(0f)
            coroutineScope {
                launch { clock.animateTo(1000f, tween(1000, easing = LinearEasing)) }
                launch { grow.animateTo(1f, spring(PANEL_DAMPING, PANEL_STIFFNESS)) }
            }
        } else {
            coroutineScope {
                launch { gone.animateTo(1f, tween(100, easing = easeInCubic)) }
                launch { grow.animateTo(0f, tween(200, delayMillis = 50, easing = inOutCubic)) }
            }
        }
    }
    val g = grow.value
    if (!open && g <= 0.001f) return
    val d = LocalDensity.current
    val r28 = with(d) { 28.dp.toPx() }
    val hw = with(d) { handleW.toPx() }
    val hh = with(d) { handleH.toPx() }
    val wPx = with(d) { width.roundToPx() }
    val scheme = MaterialTheme.colorScheme
    val fades = remember {
        fun fade(at: Float): Float {
            val t = ((clock.value - at) / 150f).coerceIn(0f, 1f)
            return (1f - (1f - t) * (1f - t) * (1f - t)) * (1f - easeInCubic.transform(gone.value))
        }
        DrawerFades(header = { fade(80f) }, row = { k -> fade(80f + minOf(k, 6) * 30f) })
    }
    Box(
        modifier.layout { m, c ->
            val p = m.measure(Constraints.fixed(wPx, c.maxHeight))
            layout((wPx * grow.value.coerceIn(0f, 1f)).roundToInt(), c.maxHeight) { p.place(0, 0) }
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = grow.value
                    val start = Rect(0f, (size.height - hh) / 2f, hw, (size.height + hh) / 2f)
                    val f = Rect(
                        start.left * (1f - p),
                        start.top * (1f - p),
                        start.right + (size.width - start.right) * p,
                        start.bottom + (size.height - start.bottom) * p,
                    )
                    shape = GrowShape(f, 0f, minOf(r28, f.height / 2f))
                    clip = true
                    shadowElevation = 6.dp.toPx()
                }
                .background(scheme.surfaceContainerLow),
        ) { content(fades) }
    }
}

/** A small picture of [item] and what's inside it, drawn by the board's own painter. */
@Composable
private fun ItemThumb(item: Item, inside: List<Item>, painter: ItemPainter, modifier: Modifier) {
    val canvas = LocalCanvasColors.current
    val frame = item.kind == ItemKind.Frame
    val shape = RoundedCornerShape(if (frame) 5.dp else 6.dp)
    Canvas(
        modifier
            .clip(shape)
            .background(canvas.background)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
            .clipToBounds(),
    ) {
        val b = if (frame) floatArrayOf(item.x - item.w / 2, item.y - item.h / 2, item.x + item.w / 2, item.y + item.h / 2) else item.bounds()
        if (b[2] - b[0] <= 0f && b[3] - b[1] <= 0f) return@Canvas
        val cam = Camera().fitting(b, size.width, size.height, density, margin = if (frame) 0f else 0.12f)
        with(painter) { drawBoard(listOf(item.copy(hidden = false)) + inside.map { it.copy(hidden = false) }, cam, density) }
    }
}

/** A frame's picture keeps the frame's shape, between a tall phone and a wide area. */
private fun thumbWidth(item: Item, height: Dp): Dp =
    if (item.kind != ItemKind.Frame || item.h <= 0f) height else (height * (item.w / item.h)).coerceIn(height * 0.5f, height * 1.4f)

/**
 * Frames and layers: Find, then the tree. A tap glides the board to a row and picks it; the
 * picked row has hide and lock; holding a row lets you drag it in front of or behind its
 * neighbors, and holding a frame without moving renames it.
 */
@Composable
fun LayersPanel(
    editor: BoardEditor,
    painter: ItemPainter,
    onClose: () -> Unit,
    onGo: (String) -> Unit,
    modifier: Modifier = Modifier,
    fades: DrawerFades = DrawerFades({ 1f }, { 1f }),
) {
    val scheme = MaterialTheme.colorScheme
    val items = editor.items
    val tree = remember(items) { layerTree(items) }
    val hidden = remember(items) { hiddenIds(items) }
    var query by remember { mutableStateOf("") }
    val open = remember { mutableStateMapOf<String, Boolean>() }
    var looseOpen by remember { mutableStateOf<Boolean?>(null) }
    var renaming by remember { mutableStateOf<String?>(null) }
    // Rows that just came into view fade in one after another, 30 ms apart.
    var reveal by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val current = remember { frameInView(editor) }
    // The frame you're looking at starts open, with the frames around it.
    LaunchedEffect(Unit) {
        val cur = current ?: return@LaunchedEffect
        fun mark(nodes: List<LayerNode>): Boolean {
            var any = false
            for (n in nodes) {
                val inner = mark(n.children)
                if (n.item.id == cur.id || inner) {
                    open[n.item.id] = true
                    any = true
                }
            }
            return any
        }
        mark(tree)
    }
    val frames = tree.filter { it.isFrame }
    val loose = tree.filterNot { it.isFrame }
    val q = query.trim().lowercase()
    fun matches(n: LayerNode): Boolean = q.isEmpty() || layerName(n.item).lowercase().contains(q)
    fun keeps(n: LayerNode): Boolean = matches(n) || n.children.any { keeps(it) }
    fun unfolded(n: LayerNode): Boolean = if (q.isNotEmpty()) n.children.any { keeps(it) } else open[n.item.id] == true
    val looseUnfolded = q.isNotEmpty() || (looseOpen ?: (loose.size <= 8))
    val rows = ArrayList<LayerRow>()
    fun add(nodes: List<LayerNode>, depth: Int, parent: String?) {
        for (n in nodes) {
            if (q.isNotEmpty() && !keeps(n)) continue
            rows += LayerRow(n.item.id, n, depth, parent)
            if (n.isFrame && unfolded(n)) add(n.children, depth + 1, n.item.id)
        }
    }
    add(frames, 0, null)
    if (loose.isNotEmpty()) {
        if (frames.isEmpty()) {
            add(loose, 0, null)
        } else if (q.isEmpty() || loose.any { keeps(it) }) {
            rows += LayerRow("\u0000loose", null, 0, null, loose.size)
            if (looseUnfolded) add(loose, 1, "\u0000loose")
        }
    }
    fun toggle(id: String) {
        val now = open[id] != true
        open[id] = now
        if (now) {
            val node = findNode(tree, id)
            reveal = node?.children?.mapIndexed { k, c -> c.item.id to (40 + 30 * minOf(k, 6)) }?.toMap() ?: emptyMap()
        }
    }
    // Dragging: the held row and how far it has moved.
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    val d = LocalDensity.current
    val frameH = with(d) { 52.dp.toPx() }
    val itemH = with(d) { 40.dp.toPx() }
    val headH = with(d) { 44.dp.toPx() }
    fun hOf(r: LayerRow) = when {
        r.node == null -> headH
        r.node.isFrame -> frameH
        else -> itemH
    }
    val from = rows.indexOfFirst { it.key == dragKey }
    // Where the held row would land: the last sibling it has moved halfway past.
    fun landing(): Int {
        if (from < 0) return -1
        val me = rows[from]
        var target = from
        if (dragDy < 0) {
            var y = 0f
            var i = from - 1
            while (i >= 0 && rows[i].depth >= me.depth) {
                y -= hOf(rows[i])
                if (rows[i].parentKey == me.parentKey && dragDy <= y + hOf(rows[i]) / 2f) target = i
                i--
            }
        } else {
            var y = 0f
            var i = from + 1
            while (i < rows.size && rows[i].depth >= me.depth) {
                y += hOf(rows[i])
                if (rows[i].parentKey == me.parentKey && dragDy >= y - hOf(rows[i]) / 2f) target = i
                i++
            }
        }
        return target
    }
    val land = landing()
    Column(modifier) {
        Column(Modifier.graphicsLayer { alpha = fades.header() }) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Frames and layers", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(ToolIcons.Close, contentDescription = "Close frames and layers", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            FindField(query, { query = it }, Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp))
        }
        if (rows.isEmpty()) {
            Text(
                if (q.isNotEmpty()) "Nothing on this board matches." else "Nothing on this board yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp).graphicsLayer { alpha = fades.row(0) },
            )
            return@Column
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), contentPadding = PaddingValues(bottom = 12.dp)) {
            itemsIndexed(rows, key = { _, r -> r.key }) { index, r ->
                val delay = reveal[r.key] ?: 0
                val rowMod = Modifier
                    .animateItem(
                        fadeInSpec = tween(150, delayMillis = delay, easing = easeOutCubic),
                        placementSpec = spring(PANEL_DAMPING, PANEL_STIFFNESS, IntOffset.VisibilityThreshold),
                        fadeOutSpec = tween(100, easing = easeInCubic),
                    )
                    .graphicsLayer { alpha = fades.row(index) }
                val node = r.node
                if (node == null) {
                    LooseHeader(r.groupCount, looseUnfolded, rowMod) { looseOpen = !looseUnfolded }
                    return@itemsIndexed
                }
                // Rows the held one passes slide aside by its height.
                val shift = when {
                    from < 0 || land < 0 || index == from -> 0f
                    land < from && index in land until from -> hOf(rows[from])
                    land > from && index in (from + 1)..land -> -hOf(rows[from])
                    else -> 0f
                }
                val slide by animateFloatAsState(shift, spring(PANEL_DAMPING, PANEL_STIFFNESS), label = "slide")
                val held = index == from
                val lift by animateFloatAsState(if (held) 1f else 0f, spring(PANEL_DAMPING, PANEL_STIFFNESS), label = "lift")
                LayerRowView(
                    node = node,
                    depth = r.depth,
                    painter = painter,
                    picked = node.item.id in editor.selectedIds,
                    hidden = node.item.id in hidden,
                    current = node.item.id == current?.id,
                    open = unfolded(node),
                    renaming = renaming == node.item.id,
                    onRename = { t ->
                        if (t != null) editor.rename(node.item.id, t)
                        renaming = null
                    },
                    onStartRename = { renaming = node.item.id },
                    onToggle = { toggle(node.item.id) },
                    onTap = { onGo(node.item.id) },
                    onHide = { editor.setHidden(node.item.id, !node.item.hidden) },
                    onLock = { editor.setLocked(node.item.id, !node.item.locked) },
                    modifier = rowMod
                        .zIndex(if (held) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (held) dragDy else slide
                            val s = 1f + 0.03f * lift
                            scaleX = s
                            scaleY = s
                            shadowElevation = 8.dp.toPx() * lift
                            shape = RoundedCornerShape(12.dp)
                        }
                        .pointerInput(node.item.id, rows.size, index) {
                            var moved = 0f
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    moved = 0f
                                    dragKey = node.item.id
                                    dragDy = 0f
                                    // A frame folds while it's carried, so it moves as one row.
                                    if (node.isFrame) open[node.item.id] = false
                                },
                                onDrag = { ch, delta ->
                                    ch.consume()
                                    moved += abs(delta.y)
                                    dragDy += delta.y
                                },
                                onDragEnd = {
                                    val to = landing()
                                    val at = rows.indexOfFirst { it.key == node.item.id }
                                    if (moved < 8.dp.toPx()) {
                                        if (node.isFrame || node.item.kind == ItemKind.Photo) renaming = node.item.id
                                    } else if (to >= 0 && at >= 0 && to != at) {
                                        val target = rows[to].node
                                        if (target != null) {
                                            editor.moveLayers(
                                                listOf(node.item.id) + node.descendants().map { it.id },
                                                listOf(target.item.id) + target.descendants().map { it.id },
                                                front = to < at,
                                            )
                                        }
                                    }
                                    dragKey = null
                                    dragDy = 0f
                                },
                                onDragCancel = {
                                    dragKey = null
                                    dragDy = 0f
                                },
                            )
                        },
                )
            }
        }
    }
}

/** Find, at the top of the tree, like Figma's. */
@Composable
private fun FindField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surfaceContainerHighest)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ToolIcons.Zoom, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Box(Modifier.padding(start = 8.dp).weight(1f)) {
            if (query.isEmpty()) Text("Find on board", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Find on board" },
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { onChange("") }.semantics { contentDescription = "Clear find" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(ToolIcons.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun LooseHeader(count: Int, open: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val turn by animateFloatAsState(if (open) 90f else 0f, spring(PANEL_DAMPING, PANEL_STIFFNESS), label = "turn")
    Column(modifier) {
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(scheme.outlineVariant.copy(alpha = 0.5f)))
        Row(
            Modifier
                .fillMaxWidth()
                .height(43.dp)
                .clickable(role = Role.Button, onClickLabel = if (open) "Fold" else "Unfold", onClick = onToggle)
                .semantics { contentDescription = "Not in a frame, $count" }
                .padding(start = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ToolIcons.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = turn })
            Text("Not in a frame", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).weight(1f))
            Text("$count", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LayerRowView(
    node: LayerNode,
    depth: Int,
    painter: ItemPainter,
    picked: Boolean,
    hidden: Boolean,
    current: Boolean,
    open: Boolean,
    renaming: Boolean,
    onRename: (String?) -> Unit,
    onStartRename: () -> Unit,
    onToggle: () -> Unit,
    onTap: () -> Unit,
    onHide: () -> Unit,
    onLock: () -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val item = node.item
    val frame = node.isFrame
    val dim by animateFloatAsState(if (hidden) 0.5f else 1f, tween(150), label = "dim")
    val turn by animateFloatAsState(if (open) 90f else 0f, spring(PANEL_DAMPING, PANEL_STIFFNESS), label = "turn")
    Column(modifier.padding(horizontal = 6.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (frame) 52.dp else 40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (picked) scheme.secondaryContainer else Color.Transparent)
                .clickable(role = Role.Button, onClickLabel = "Go to", onClick = onTap)
                .padding(start = 2.dp + 16.dp * depth, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The arrow that folds a frame open, turning on the rail's spring.
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                if (frame && node.children.isNotEmpty()) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button, onClickLabel = if (open) "Fold" else "Unfold", onClick = onToggle)
                            .semantics { contentDescription = (if (open) "Fold " else "Open ") + layerName(item) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(ToolIcons.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = turn })
                    }
                }
            }
            val th = if (frame) 40.dp else 26.dp
            val tw = thumbWidth(item, th)
            Box(Modifier.graphicsLayer { alpha = dim }) {
                ItemThumb(item, if (frame) node.descendants() else emptyList(), painter, Modifier.width(tw).height(th))
                if (current) Box(Modifier.width(tw).height(th).border(2.dp, scheme.primary, RoundedCornerShape(5.dp)))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f).graphicsLayer { alpha = dim }) {
                if (renaming) {
                    RenameField(if (frame) item.frameTitle() else item.title.ifBlank { kindName(item) }, if (frame) "Frame name" else "Photo name", frame, onRename)
                } else {
                    Text(
                        layerName(item),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = if (frame) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (frame) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (frame) {
                    val screens = node.children.count { it.isFrame }
                    val all = node.descendants().size
                    val sub = when {
                        !item.clip && screens > 0 -> "Area \u00b7 $screens screen" + (if (screens == 1) "" else "s")
                        all == 1 -> "1 item"
                        else -> "$all items"
                    }
                    Text(sub, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
            if (item.helperNamed && !renaming) {
                // The helper chose this name; tapping the sparkle renames it, and it goes once you do.
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button, onClickLabel = "Rename", onClick = onStartRename)
                        .semantics { contentDescription = "Named by the helper" },
                    contentAlignment = Alignment.Center,
                ) { Glyph(HelperGlyphs.SPARKLE, 15.dp, scheme.primary.copy(alpha = 0.85f)) }
            }
            if (picked) {
                // Hide and lock on the picked row; each icon swaps with the rail's fade and grow.
                SwapButton(item.hidden, ToolIcons.EyeOff, ToolIcons.Eye, if (item.hidden) "Show" else "Hide", onHide)
                SwapButton(item.locked, ToolIcons.Lock, ToolIcons.Unlock, if (item.locked) "Unlock" else "Lock", onLock)
            } else {
                if (frame && item.clip) Icon(ToolIcons.DevicePhone, contentDescription = "Screen", tint = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp).size(16.dp))
                if (item.hidden) Icon(ToolIcons.EyeOff, contentDescription = "Hidden", tint = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp).size(16.dp))
                if (item.locked) Icon(ToolIcons.Lock, contentDescription = "Locked", tint = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp).size(16.dp))
            }
        }
        if (renaming) {
            // Name ideas under the name being changed, wrapped to the panel's width.
            NameIdeas(item.id, onPick = { onRename(it) }, compact = true, modifier = Modifier.padding(start = 2.dp + 16.dp * depth + 28.dp, end = 4.dp, bottom = 4.dp))
        }
    }
}

@Composable
private fun SwapButton(on: Boolean, onIcon: ImageVector, offIcon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = on,
            transitionSpec = {
                (fadeIn(tween(150, delayMillis = 75, easing = easeOutCubic)) + scaleIn(tween(150, delayMillis = 75, easing = easeOutCubic), initialScale = 0.8f)) togetherWith
                    (fadeOut(tween(75, easing = easeInCubic)) + scaleOut(tween(75, easing = easeInCubic), targetScale = 0.8f))
            },
            label = description,
        ) { now -> Icon(if (now) onIcon else offIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun RenameField(start: String, label: String, frame: Boolean, onDone: (String?) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // The whole name starts picked, so typing replaces it.
    var text by remember { mutableStateOf(TextFieldValue(start, androidx.compose.ui.text.TextRange(0, start.length))) }
    val focus = remember { FocusRequester() }
    var had by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        textStyle = (if (frame) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodyMedium).copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone(text.text.takeIf { it != start }) }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged {
                if (it.isFocused) had = true else if (had) onDone(text.text.takeIf { t -> t != start })
            }
            .semantics { contentDescription = label },
    )
}

/**
 * The frame strip by the mini map: a picture for each frame at the top level, swiped through and
 * tapped to glide there. Tapping an area with screens in it steps into them; Board steps back.
 * It grows out of the mini map like the panel from its handle.
 */
@Composable
fun FrameStrip(
    editor: BoardEditor,
    painter: ItemPainter,
    open: Boolean,
    width: Dp,
    mapWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val reduce = rememberReduceMotion()
    val grow = remember { Animatable(0f) }
    val clock = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (reduce) {
            grow.snapTo(if (open) 1f else 0f)
            clock.snapTo(1000f)
            return@LaunchedEffect
        }
        if (open) {
            clock.snapTo(0f)
            coroutineScope {
                launch { clock.animateTo(1000f, tween(1000, easing = LinearEasing)) }
                launch { grow.animateTo(1f, spring(PANEL_DAMPING, PANEL_STIFFNESS)) }
            }
        } else {
            grow.animateTo(0f, tween(200, easing = inOutCubic))
        }
    }
    if (!open && grow.value <= 0.001f) return
    val scheme = MaterialTheme.colorScheme
    val d = LocalDensity.current
    val items = editor.items
    val tree = remember(items) { layerTree(items) }
    var inside by remember { mutableStateOf<String?>(null) }
    // Which frame you're on, to outline it.
    editor.camera.value
    val here = frameInView(editor)
    val hPx = with(d) { 118.dp.roundToPx() }
    val wPx = with(d) { width.roundToPx() }
    val mapW = with(d) { mapWidth.toPx() }
    val r22 = with(d) { 22.dp.toPx() }
    val dist = with(d) { 30.dp.roundToPx() }
    fun fade(k: Int): Float {
        val t = ((clock.value - 80f - 30f * minOf(k, 6)) / 150f).coerceIn(0f, 1f)
        return 1f - (1f - t) * (1f - t) * (1f - t)
    }
    Box(
        modifier.layout { m, _ ->
            val p = m.measure(Constraints.fixed(wPx, hPx))
            val shown = (hPx * grow.value.coerceIn(0f, 1f)).roundToInt()
            layout(wPx, shown) { p.place(0, shown - hPx) }
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Out of the mini map's top edge: as wide as the map at first, then the whole strip.
                    val g = grow.value
                    val f = Rect(
                        0f,
                        (size.height - 1f) * (1f - g),
                        mapW + (size.width - mapW) * g,
                        size.height,
                    )
                    shape = GrowShape(f, minOf(r22, f.height / 2f), minOf(r22, f.height / 2f))
                    clip = true
                    shadowElevation = 6.dp.toPx()
                }
                .background(scheme.surfaceContainerLow)
                .semantics { contentDescription = "Frame strip" },
        ) {
            AnimatedContent(
                targetState = inside,
                transitionSpec = {
                    val into = targetState != null
                    (fadeIn(tween(150, delayMillis = 90, easing = easeOutCubic)) + slideInHorizontally(tween(200, delayMillis = 90, easing = easeOutCubic)) { if (into) dist else -dist }) togetherWith
                        (fadeOut(tween(90, easing = easeInCubic)) + slideOutHorizontally(tween(90, easing = easeInCubic)) { if (into) -dist else dist })
                },
                label = "strip",
            ) { inArea ->
                val node = inArea?.let { findNode(tree, it) }
                // Left to right, then top to bottom, the way they sit on the board.
                val list = (node?.children ?: tree).filter { it.isFrame }
                    .sortedWith(compareBy<LayerNode>({ (it.item.bounds()[1] / 200f).toInt() }, { it.item.bounds()[0] }))
                Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
                    Row(Modifier.padding(horizontal = 14.dp).height(20.dp).graphicsLayer { alpha = fade(0) }, verticalAlignment = Alignment.CenterVertically) {
                        if (node == null) {
                            Text("Board", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        } else {
                            Text(
                                "\u2039 Board",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                                modifier = Modifier.clickable(role = Role.Button) { inside = null }.semantics { contentDescription = "Back to the whole board" },
                            )
                            Text("  /  " + layerName(node.item), style = MaterialTheme.typography.labelMedium, color = scheme.onSurface, maxLines = 1)
                        }
                    }
                    if (list.isEmpty()) {
                        Text(
                            "No frames yet. Draw one with the menu's Frame button.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        itemsIndexed(list, key = { _, n -> n.item.id }) { k, n ->
                            val steps = !n.item.clip && n.children.any { it.isFrame }
                            val on = here?.id == n.item.id || (here != null && n.descendants().any { it.id == here.id })
                            val tw = thumbWidth(n.item, 56.dp)
                            Column(
                                Modifier
                                    .graphicsLayer { alpha = fade(k + 1) }
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Button) {
                                        if (steps) inside = n.item.id
                                        editor.glideTo(n.item.id, pickIt = false)
                                    }
                                    .semantics { contentDescription = (if (steps) "Step into " else "Go to ") + layerName(n.item) },
                            ) {
                                Box {
                                    ItemThumb(n.item, n.descendants(), painter, Modifier.padding(3.dp).width(tw).height(56.dp))
                                    if (on) Box(Modifier.width(tw + 6.dp).height(62.dp).border(2.5.dp, scheme.primary, RoundedCornerShape(8.dp)))
                                }
                                Text(
                                    layerName(n.item),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (on) scheme.onSurface else scheme.onSurfaceVariant,
                                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(tw + 6.dp).padding(start = 3.dp, top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
