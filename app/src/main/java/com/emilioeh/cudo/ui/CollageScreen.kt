package com.emilioeh.cudo.ui

import kotlinx.coroutines.launch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.model.Collage
import com.emilioeh.cudo.model.CollageLayout
import com.emilioeh.cudo.model.CollageMath
import com.emilioeh.cudo.model.CollageShape
import kotlin.math.min
import kotlin.math.roundToInt

/** Colors to put behind a collage's photos. */
private val BACKGROUNDS = listOf(
    0xFFFFFFFF to "White",
    0xFFF3EEE6 to "Cream",
    0xFFE6E8EB to "Light gray",
    0xFF2B2F36 to "Charcoal",
    0xFF000000 to "Black",
    0xFFF6D6DE to "Pink",
    0xFFD7E7F7 to "Light blue",
)

/** The background colors a collage can take, for the helper to choose from. */
internal val collageBackgrounds: List<Long> get() = BACKGROUNDS.map { it.first }

/**
 * Making or changing a collage: pick a layout and a shape, set the space between the photos, how
 * round their corners are and the color behind them. Dragging a photo moves it in its cell and
 * pinching zooms it; tapping one picks it, to swap it with its neighbors, replace or remove it.
 * [collage] belongs to the caller, and every change comes back through [onChange].
 */
@Composable
fun CollageScreen(
    collage: Collage,
    photos: PhotoSource?,
    onChange: (Collage) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onAdd: (() -> Unit)?,
    onReplace: ((Int) -> Unit)?,
    working: Boolean,
    adding: Int = 0,
    snackbar: SnackbarHostState? = null,
    editing: Boolean = false,
    /** The helper's pick for these photos, and what it says it did; true asks for a different pick. */
    suggest: (suspend (Collage, Boolean) -> Pair<Collage, String>?)? = null,
) {
    var picked by remember { mutableStateOf<Int?>(null) }
    val pick = picked?.takeIf { it < collage.shown.size }
    // Reading the version makes the screen draw again as pictures finish loading.
    photos?.version
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onCancel, enabled = !working) { Text("Cancel") }
                    Text(
                        if (editing) "Edit collage" else "Collage",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = onDone, enabled = collage.cells.size >= 2 && !working && adding == 0) { Text("Done") }
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val wide = maxWidth > maxHeight * 1.1f
                    val side = minOf(360.dp, maxWidth * 0.45f)
                    val below = minOf(300.dp, maxHeight * 0.48f)
                    val preview = @Composable { modifier: Modifier ->
                        Box(modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                            CollagePreview(
                                collage = collage,
                                photos = photos,
                                picked = pick,
                                onPick = { picked = if (picked == it) null else it },
                                onEmpty = { if (onAdd != null && !working) onAdd() },
                                onChange = onChange,
                            )
                        }
                    }
                    val controls = @Composable { modifier: Modifier ->
                        CollageControls(
                            collage = collage,
                            picked = pick,
                            onChange = onChange,
                            onPicked = { picked = it },
                            onAdd = onAdd,
                            onReplace = onReplace,
                            working = working,
                            adding = adding,
                            modifier = modifier,
                            suggest = suggest,
                            snackbar = snackbar,
                        )
                    }
                    if (wide) {
                        Row(Modifier.fillMaxSize()) {
                            preview(Modifier.weight(1f).fillMaxHeight())
                            controls(Modifier.width(side).fillMaxHeight())
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            preview(Modifier.fillMaxWidth().weight(1f))
                            controls(Modifier.fillMaxWidth().height(below))
                        }
                    }
                }
            }
            if (working) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            if (snackbar != null) CudoMessageHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp, start = 16.dp, end = 16.dp), fromTop = false)
        }
    }
}

/** The collage as it will look. Drag a photo to move it, pinch to zoom it, tap to pick it. */
@Composable
private fun CollagePreview(
    collage: Collage,
    photos: PhotoSource?,
    picked: Int?,
    onPick: (Int) -> Unit,
    onEmpty: () -> Unit,
    onChange: (Collage) -> Unit,
) {
    val current by rememberUpdatedState(collage)
    val change by rememberUpdatedState(onChange)
    val tapped by rememberUpdatedState(onPick)
    val empty by rememberUpdatedState(onEmpty)
    val source by rememberUpdatedState(photos)
    val slop = LocalViewConfiguration.current.touchSlop
    val selection = MaterialTheme.colorScheme.primary
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = collage.shape.ratio
        val w = minOf(maxWidth, maxHeight * ratio)
        val h = w / ratio
        val density = LocalDensity.current
        val pxW = with(density) { w.toPx() }
        val pxH = with(density) { h.toPx() }
        // Each photo asks for a copy about as big as its cell, zoomed.
        val need = (maxOf(pxW, pxH) * 1.2f).roundToInt()
        Canvas(
            Modifier
                .size(w, h)
                .semantics { contentDescription = "Collage preview" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val c = current
                        val cell = CollageMath.cellAt(c.layoutKind, size.width.toFloat(), size.height.toFloat(), c.gap, down.position.x, down.position.y)
                        var moved = 0f
                        var many = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size > 1) many = true
                            val pan = event.calculatePan()
                            val zoom = event.calculateZoom()
                            moved += pan.getDistance()
                            if (cell != null && cell < current.shown.size && (moved > slop || many)) {
                                val now = current
                                val rect = CollageMath.cells(now.layoutKind, size.width.toFloat(), size.height.toFloat(), now.gap)[cell]
                                val image = source?.bitmap(now.cells[cell].src, need)
                                if (image != null) {
                                    val updated = CollageMath.moved(
                                        now.cells[cell], image.width.toFloat(), image.height.toFloat(),
                                        rect[2] - rect[0], rect[3] - rect[1], pan.x, pan.y, zoom,
                                    )
                                    change(now.copy(cells = now.cells.toMutableList().also { it[cell] = updated }))
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                        if (moved <= slop && !many) {
                            when {
                                cell == null -> Unit
                                cell < current.shown.size -> tapped(cell)
                                else -> empty()
                            }
                        }
                    }
                },
        ) {
            drawRect(Color(collage.background))
            val rects = CollageMath.cells(collage.layoutKind, size.width, size.height, collage.gap)
            val radius = collage.corner * min(size.width, size.height)
            rects.forEachIndexed { i, r ->
                val cw = r[2] - r[0]
                val ch = r[3] - r[1]
                if (cw < 1f || ch < 1f) return@forEachIndexed
                val rr = min(radius, min(cw, ch) / 2)
                val box = RoundRect(r[0], r[1], r[2], r[3], CornerRadius(rr, rr))
                val cell = collage.cells.getOrNull(i)
                if (cell == null) {
                    // An empty cell: a dashed outline and a plus, to add a photo.
                    drawPath(
                        Path().apply { addRoundRect(box) },
                        hintColor.copy(alpha = 0.6f),
                        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                    )
                    val cx = (r[0] + r[2]) / 2
                    val cy = (r[1] + r[3]) / 2
                    val arm = min(12.dp.toPx(), min(cw, ch) / 4)
                    drawLine(hintColor, Offset(cx - arm, cy), Offset(cx + arm, cy), 2.dp.toPx())
                    drawLine(hintColor, Offset(cx, cy - arm), Offset(cx, cy + arm), 2.dp.toPx())
                    return@forEachIndexed
                }
                val image = photos?.bitmap(cell.src, need)
                clipPath(Path().apply { addRoundRect(box) }) {
                    if (image == null) {
                        drawRect(hintColor.copy(alpha = 0.15f), Offset(r[0], r[1]), Size(cw, ch))
                    } else {
                        val part = CollageMath.source(cell, image.width.toFloat(), image.height.toFloat(), cw, ch)
                        val sx = (part[0] * image.width).roundToInt().coerceIn(0, image.width - 1)
                        val sy = (part[1] * image.height).roundToInt().coerceIn(0, image.height - 1)
                        val sw = ((part[2] - part[0]) * image.width).roundToInt().coerceIn(1, image.width - sx)
                        val sh = ((part[3] - part[1]) * image.height).roundToInt().coerceIn(1, image.height - sy)
                        drawImage(
                            image,
                            srcOffset = IntOffset(sx, sy),
                            srcSize = IntSize(sw, sh),
                            dstOffset = IntOffset(r[0].roundToInt(), r[1].roundToInt()),
                            dstSize = IntSize(cw.roundToInt(), ch.roundToInt()),
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                }
                if (picked == i) {
                    drawPath(Path().apply { addRoundRect(box) }, selection, style = Stroke(3.dp.toPx()))
                }
            }
        }
    }
}

/** The collage's settings, and what to do with the picked photo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollageControls(
    collage: Collage,
    picked: Int?,
    onChange: (Collage) -> Unit,
    onPicked: (Int?) -> Unit,
    onAdd: (() -> Unit)?,
    onReplace: ((Int) -> Unit)?,
    working: Boolean,
    adding: Int,
    modifier: Modifier,
    suggest: (suspend (Collage, Boolean) -> Pair<Collage, String>?)? = null,
    snackbar: SnackbarHostState? = null,
) {
    val count = collage.cells.size
    val left = count - collage.layoutKind.count
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(
            when {
                adding > 0 -> "Adding ${if (adding == 1) "a photo" else "$adding photos"}…"
                count < 2 -> "Add two or more photos."
                picked != null -> "Drag to move this photo in its space, pinch to zoom."
                left == 1 -> "This layout fits ${collage.layoutKind.count}, so 1 photo is left out."
                left > 1 -> "This layout fits ${collage.layoutKind.count}, so $left photos are left out."
                left < 0 && onAdd != null -> "Tap a + to add a photo. Drag a photo to move it, pinch to zoom."
                else -> "Drag a photo to move it, pinch to zoom. Tap one to swap or replace it."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        if (picked != null) {
            Section("Picked photo")
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fun swap(to: Int) {
                    val cells = collage.cells.toMutableList()
                    val a = cells[picked]
                    cells[picked] = cells[to]
                    cells[to] = a
                    onChange(collage.copy(cells = cells))
                    onPicked(to)
                }
                OutlinedButton(onClick = { swap(picked - 1) }, enabled = picked > 0 && !working) { Text("Earlier") }
                OutlinedButton(onClick = { swap(picked + 1) }, enabled = picked < count - 1 && !working) { Text("Later") }
                OutlinedButton(
                    onClick = { onChange(collage.copy(cells = collage.cells.toMutableList().also { it[picked] = it[picked].reset() })) },
                    enabled = !working,
                ) { Text("Reset") }
                if (onReplace != null) OutlinedButton(onClick = { onReplace(picked) }, enabled = !working) { Text("Replace") }
                OutlinedButton(
                    onClick = {
                        onChange(collage.copy(cells = collage.cells.filterIndexed { i, _ -> i != picked }))
                        onPicked(null)
                    },
                    enabled = !working,
                ) { Text("Remove") }
            }
        }
        if (suggest != null) {
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            var thinking by remember { mutableStateOf(false) }
            fun run(another: Boolean) {
                if (thinking) return
                thinking = true
                scope.launch {
                    val got = runCatching { suggest(collage, another) }.getOrNull()
                    thinking = false
                    if (got == null) {
                        snackbar?.showSnackbar("Couldn't suggest a layout just now")
                        return@launch
                    }
                    onChange(got.first)
                    if (snackbar != null) {
                        snackbar.currentSnackbarData?.dismiss()
                        val r = snackbar.showSnackbar(got.second, actionLabel = "Try another", duration = androidx.compose.material3.SnackbarDuration.Long)
                        if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) run(true)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Section("Layout") }
                OutlinedButton(
                    onClick = { run(false) },
                    enabled = !working && !thinking && collage.cells.size >= 2,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 16.dp),
                    modifier = Modifier.height(36.dp).semantics { contentDescription = "Suggest a layout" },
                ) {
                    Glyph(HelperGlyphs.SPARKLE, 18.dp, MaterialTheme.colorScheme.primary)
                    Text(if (thinking) "Thinking…" else "Suggest", modifier = Modifier.padding(start = 6.dp))
                }
            }
        } else Section("Layout")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Layouts for this many photos first, then the rest by size.
            val fits = CollageLayout.entries.sortedBy { if (it.count == count) 0 else 1 }
            for (layout in fits) {
                LayoutTile(layout, chosen = collage.layoutKind == layout, enabled = !working) {
                    onChange(collage.copy(layout = layout.name))
                }
            }
        }
        Section("Shape")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (shape in CollageShape.entries) {
                FilterChip(
                    selected = collage.shape == shape,
                    onClick = { onChange(collage.copy(shape = shape)) },
                    label = { Text(shape.label) },
                    enabled = !working,
                )
            }
        }
        Section("Space between")
        Slider(
            value = collage.gap,
            onValueChange = { onChange(collage.copy(gap = it)) },
            valueRange = 0f..Collage.MAX_GAP,
            enabled = !working,
            modifier = Modifier.semantics { contentDescription = "Space between photos" },
        )
        Section("Round corners")
        Slider(
            value = collage.corner,
            onValueChange = { onChange(collage.copy(corner = it)) },
            valueRange = 0f..Collage.MAX_CORNER,
            enabled = !working,
            modifier = Modifier.semantics { contentDescription = "Round corners" },
        )
        Section("Background")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((color, name) in BACKGROUNDS) {
                val chosen = collage.background == color
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(color))
                        .border(
                            if (chosen) 3.dp else 1.dp,
                            if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape,
                        )
                        .clickable(enabled = !working) { onChange(collage.copy(background = color)) }
                        .semantics { contentDescription = "$name background" },
                )
            }
        }
        if (onAdd != null) {
            OutlinedButton(
                onClick = onAdd,
                enabled = !working && adding == 0,
                modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
            ) { Text("Add photos") }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
    )
}

/** A small drawing of a layout, to pick it. */
@Composable
private fun LayoutTile(layout: CollageLayout, chosen: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val line = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val fill = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Column(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = "${layout.label} layout" }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            Modifier
                .size(48.dp)
                .border(if (chosen) 2.dp else 1.dp, line, MaterialTheme.shapes.extraSmall)
                .padding(4.dp),
        ) {
            for (c in CollageMath.cells(layout, size.width, size.height, 0.08f)) {
                drawRoundRect(fill, Offset(c[0], c[1]), Size(c[2] - c[0], c[3] - c[1]), CornerRadius(2.dp.toPx()))
                drawRoundRect(line, Offset(c[0], c[1]), Size(c[2] - c[0], c[3] - c[1]), CornerRadius(2.dp.toPx()), style = Stroke(1.dp.toPx()))
            }
        }
        Text("${layout.count}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
