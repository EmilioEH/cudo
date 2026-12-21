package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.model.StitchPart
import kotlin.math.roundToInt

/** Screenshots are drawn this tall for their width until their picture has loaded. */
private const val GUESS_RATIO = 2.1f

/** The widest the column of screenshots gets, so they stay a comfortable size inside the Fold. */
private val COLUMN_WIDTH = 460.dp

/** Room beside each screenshot for its number and buttons. */
private val SIDE_WIDTH = 112.dp

/**
 * Stitching screenshots into one tall picture. Each screenshot shows in full, with the parts
 * trimmed away dimmed; dragging the bar at its top or bottom trims it. Preview shows them
 * joined. [parts] belongs to the caller, and every change comes back through [onChange].
 */
@Composable
fun StitchScreen(
    parts: List<StitchPart>,
    photos: PhotoSource?,
    onChange: (List<StitchPart>) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onAdd: (() -> Unit)?,
    working: Boolean,
    adding: Int = 0,
    snackbar: SnackbarHostState? = null,
    editing: Boolean = false,
    across: Boolean = false,
    onAcross: (Boolean) -> Unit = {},
) {
    var preview by remember { mutableStateOf(false) }
    // The screenshot open full screen for cropping by hand, if any.
    var cropping by remember { mutableStateOf<Int?>(null) }
    BackHandler(enabled = cropping != null) { cropping = null }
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
                        if (editing) "Edit stitch" else "Stitch",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = onDone, enabled = parts.size >= 2 && !working && adding == 0) { Text("Done") }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !across,
                        onClick = { if (across) onAcross(false) },
                        label = { Text("Stacked") },
                        leadingIcon = { Icon(ToolIcons.StitchDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        enabled = !working,
                    )
                    FilterChip(
                        selected = across,
                        onClick = { if (!across) onAcross(true) },
                        label = { Text("Side by side") },
                        leadingIcon = { Icon(ToolIcons.StitchAcross, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        enabled = !working,
                    )
                    Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant))
                    FilterChip(selected = !preview, onClick = { preview = false }, label = { Text("Trim") })
                    FilterChip(selected = preview, onClick = { preview = true }, label = { Text("Preview") })
                }
                Text(
                    when {
                        parts.size < 2 -> "Add two or more screenshots."
                        preview -> "This is how they'll join."
                        across -> "Drag the bars to trim the sides that repeat. Tap a screenshot to crop it."
                        else -> "Drag the bars to trim the parts that repeat. Tap a screenshot to crop it."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                )
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                // Small enough that a screenshot and the start of the next fit on screen together,
                // so the join between them can be trimmed without scrolling back and forth.
                val column = minOf(COLUMN_WIDTH, maxWidth - 32.dp - SIDE_WIDTH, maxHeight * 0.4f)
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (preview) 0.dp else 20.dp),
                ) {
                    if (preview && across) {
                        item {
                            val tall = minOf(maxHeight - 48.dp, 560.dp)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                for (part in parts) JoinedAcross(part, photos, tall)
                            }
                        }
                    }
                    if (!(preview && across)) itemsIndexed(parts, key = { i, p -> "$i:${p.src}" }) { i, part ->
                        Box(Modifier.width(if (preview) column else column + SIDE_WIDTH)) {
                            if (preview) {
                                JoinedPart(part, photos)
                            } else {
                                TrimPart(
                                    part = part,
                                    index = i,
                                    count = parts.size,
                                    photos = photos,
                                    across = across,
                                    onPart = { changed -> onChange(parts.toMutableList().also { it[i] = changed }) },
                                    onMove = { by ->
                                        val to = i + by
                                        if (to in parts.indices) {
                                            onChange(parts.toMutableList().also { val p = it.removeAt(i); it.add(to, p) })
                                        }
                                    },
                                    onRemove = { onChange(parts.toMutableList().also { it.removeAt(i) }) },
                                    onOpen = { cropping = i },
                                )
                            }
                        }
                    }
                    if (onAdd != null && !preview) {
                        item {
                            OutlinedButton(onClick = onAdd, enabled = !working && adding == 0, modifier = Modifier.padding(top = 4.dp)) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (adding > 0) "Adding…" else "Add screenshots")
                            }
                        }
                    }
                }
                }
            }
            val open = cropping
            if (open != null && open in parts.indices) {
                CropPart(
                    part = parts[open],
                    index = open,
                    photos = photos,
                    across = across,
                    onCancel = { cropping = null },
                    onDone = { changed ->
                        onChange(parts.toMutableList().also { it[open] = changed })
                        cropping = null
                    },
                )
            }
            if (working) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(16.dp), shadowElevation = 4.dp) {
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(14.dp))
                            Text("Stitching…")
                        }
                    }
                }
            }
            if (snackbar != null) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp, start = 16.dp, end = 16.dp)) { CudoMessage(it) }
        }
    }
}

/** A screenshot's picture for a column [widthPx] wide, and its height over width. */
@Composable
private fun picture(part: StitchPart, photos: PhotoSource?, widthPx: Float): Pair<ImageBitmap?, Float> {
    val loaded = photos?.bitmap(part.src, (widthPx * GUESS_RATIO).roundToInt())
    val ratio = loaded?.let { facingRatio(it, part.turns) } ?: GUESS_RATIO
    // Once the shape is known, ask for a copy sharp enough for how tall it really shows.
    val sharp = if (loaded != null && ratio > GUESS_RATIO) photos!!.bitmap(part.src, (widthPx * ratio).roundToInt()) else loaded
    return turnedImage(sharp ?: loaded, part.turns) to ratio
}

/** Height over width once [turns] quarter turns are made. */
private fun facingRatio(image: ImageBitmap, turns: Int): Float {
    val (w, h) = if (turns % 2 == 1) image.height to image.width else image.width to image.height
    return h.toFloat() / w.coerceAtLeast(1)
}

/** The picture turned as the part says, kept until the picture or the turn changes. */
@Composable
private fun turnedImage(image: ImageBitmap?, turns: Int): ImageBitmap? {
    if (image == null || turns % 4 == 0) return image
    return remember(image, turns) {
        val bmp = image.asAndroidBitmap()
        android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(90f * turns) }, true)
            .asImageBitmap()
    }
}

/** One screenshot in full, its trimmed parts dimmed, with bars to drag at the top and bottom of what's kept. */
@Composable
private fun TrimPart(
    part: StitchPart,
    index: Int,
    count: Int,
    photos: PhotoSource?,
    across: Boolean,
    onPart: (StitchPart) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val (image, ratio) = picture(part, photos, widthPx)
            val heightPx = widthPx * ratio
            val height: Dp = with(density) { heightPx.toDp() }
            val current by rememberUpdatedState(part)
            val change by rememberUpdatedState(onPart)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = "Crop") { onOpen() }
                    .semantics { contentDescription = "Crop screenshot ${index + 1}" },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    if (image != null) {
                        drawImage(
                            image,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            filterQuality = FilterQuality.Medium,
                        )
                    } else {
                        drawRect(Color(0xFFE9ECEF))
                    }
                    dimOutside(part.box(across))
                }
            }
            val grip = 36.dp
            val gripPx = with(density) { grip.toPx() }
            val n = index + 1
            if (across) {
                TrimBar(
                    label = "Trim left of screenshot $n",
                    across = true,
                    modifier = Modifier
                        .offset { IntOffset((widthPx * part.start - gripPx / 2).roundToInt(), 0) }
                        .width(grip)
                        .height(height)
                        .pointerInput(widthPx) {
                            detectHorizontalDragGestures { c, dx ->
                                c.consume()
                                change(current.withStart(current.start + dx / widthPx))
                            }
                        },
                )
                TrimBar(
                    label = "Trim right of screenshot $n",
                    across = true,
                    modifier = Modifier
                        .offset { IntOffset((widthPx * part.end - gripPx / 2).roundToInt(), 0) }
                        .width(grip)
                        .height(height)
                        .pointerInput(widthPx) {
                            detectHorizontalDragGestures { c, dx ->
                                c.consume()
                                change(current.withEnd(current.end + dx / widthPx))
                            }
                        },
                )
            } else {
                TrimBar(
                    label = "Trim top of screenshot $n",
                    across = false,
                    modifier = Modifier
                        .offset { IntOffset(0, (heightPx * part.start - gripPx / 2).roundToInt()) }
                        .height(grip)
                        .fillMaxWidth()
                        .pointerInput(heightPx) {
                            detectVerticalDragGestures { c, dy ->
                                c.consume()
                                change(current.withStart(current.start + dy / heightPx))
                            }
                        },
                )
                TrimBar(
                    label = "Trim bottom of screenshot $n",
                    across = false,
                    modifier = Modifier
                        .offset { IntOffset(0, (heightPx * part.end - gripPx / 2).roundToInt()) }
                        .height(grip)
                        .fillMaxWidth()
                        .pointerInput(heightPx) {
                            detectVerticalDragGestures { c, dy ->
                                c.consume()
                                change(current.withEnd(current.end + dy / heightPx))
                            }
                        },
                )
            }
        }
        Column(Modifier.width(SIDE_WIDTH).padding(start = 8.dp)) {
            Text(
                "Screenshot ${index + 1} of $count",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
            )
            if (across) {
                SmallAction(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", "Move screenshot ${index + 1} left", enabled = index > 0) { onMove(-1) }
                SmallAction(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", "Move screenshot ${index + 1} right", enabled = index < count - 1) { onMove(1) }
            } else {
                SmallAction(Icons.Filled.KeyboardArrowUp, "Up", "Move screenshot ${index + 1} up", enabled = index > 0) { onMove(-1) }
                SmallAction(Icons.Filled.KeyboardArrowDown, "Down", "Move screenshot ${index + 1} down", enabled = index < count - 1) { onMove(1) }
            }
            SmallAction(ToolIcons.Turn, "Turn", "Turn screenshot ${index + 1}", enabled = true) { onPart(part.turnedOnce()) }
            SmallAction(Icons.Filled.Close, "Remove", "Remove screenshot ${index + 1}", enabled = true, onClick = onRemove)
        }
    }
}

/** The handle on a screenshot where it's trimmed: a line with a grip in the middle. */
@Composable
private fun TrimBar(label: String, across: Boolean, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier.semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        if (across) {
            Box(Modifier.fillMaxHeight().width(3.dp).background(accent))
            Box(
                Modifier.size(width = 18.dp, height = 56.dp).clip(RoundedCornerShape(9.dp)).background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.size(width = 2.dp, height = 22.dp).background(Color.White))
                    Box(Modifier.size(width = 2.dp, height = 22.dp).background(Color.White))
                }
            }
        } else {
            Box(Modifier.fillMaxWidth().height(3.dp).background(accent))
            Box(
                Modifier.size(width = 56.dp, height = 18.dp).clip(RoundedCornerShape(9.dp)).background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.size(width = 22.dp, height = 2.dp).background(Color.White))
                    Box(Modifier.size(width = 22.dp, height = 2.dp).background(Color.White))
                }
            }
        }
    }
}

@Composable
private fun SmallAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(2.dp))
        Text(label)
    }
}

/** Only the kept part of a screenshot, so the column reads as the finished picture. */
@Composable
private fun JoinedPart(part: StitchPart, photos: PhotoSource?) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val (image, ratio) = picture(part, photos, widthPx)
        val shown = with(density) { (widthPx * ratio * part.kept / part.crossKept).toDp() }
        Canvas(Modifier.fillMaxWidth().height(shown)) {
            if (image != null) {
                val top = (image.height * part.start).roundToInt()
                val bottom = (image.height * part.end).roundToInt().coerceAtLeast(top + 1)
                val left = (image.width * part.crossStart).roundToInt()
                val right = (image.width * part.crossEnd).roundToInt().coerceAtLeast(left + 1)
                drawImage(
                    image,
                    srcOffset = IntOffset(left, top),
                    srcSize = IntSize(right - left, bottom - top),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.Medium,
                )
            } else {
                drawRect(Color(0xFFE9ECEF))
            }
        }
    }
}

/** Only the kept part of a screenshot, [tall] high, for stitches that run side by side. */
@Composable
private fun JoinedAcross(part: StitchPart, photos: PhotoSource?, tall: Dp) {
    val density = LocalDensity.current
    val tallPx = with(density) { tall.toPx() }
    val raw = photos?.bitmap(part.src, tallPx.roundToInt())
    val ratio = raw?.let { facingRatio(it, part.turns) } ?: GUESS_RATIO
    val loaded = turnedImage(raw, part.turns)
    val wide = with(density) { (tallPx / ratio * part.kept / part.crossKept).toDp() }
    Canvas(Modifier.width(wide).height(tall)) {
        val image = loaded
        if (image != null) {
            val left = (image.width * part.start).roundToInt()
            val right = (image.width * part.end).roundToInt().coerceAtLeast(left + 1)
            val top = (image.height * part.crossStart).roundToInt()
            val bottom = (image.height * part.crossEnd).roundToInt().coerceAtLeast(top + 1)
            drawImage(
                image,
                srcOffset = IntOffset(left, top),
                srcSize = IntSize(right - left, bottom - top),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Medium,
            )
        } else {
            drawRect(Color(0xFFE9ECEF))
        }
    }
}

/** Dims everything outside the kept [box] (left, top, right, bottom fractions). */
private fun DrawScope.dimOutside(box: List<Float>, dim: Color = Color.Black.copy(alpha = 0.55f)) {
    val (l, t, r, b) = box
    val w = size.width
    val h = size.height
    drawRect(dim, size = Size(w, h * t))
    drawRect(dim, topLeft = Offset(0f, h * b), size = Size(w, h * (1f - b)))
    drawRect(dim, topLeft = Offset(0f, h * t), size = Size(w * l, h * (b - t)))
    drawRect(dim, topLeft = Offset(w * r, h * t), size = Size(w * (1f - r), h * (b - t)))
}

/** Which part of the crop box a drag holds: a corner, a side, or the whole box. */
private enum class Grip { TopLeft, TopRight, BottomLeft, BottomRight, Left, Top, Right, Bottom, Whole }

/**
 * One screenshot full screen, to crop it by hand: drag a corner or side of the box, or the box
 * itself to move it. Done keeps the crop; Cancel leaves the screenshot as it was.
 */
@Composable
private fun CropPart(
    part: StitchPart,
    index: Int,
    photos: PhotoSource?,
    across: Boolean,
    onCancel: () -> Unit,
    onDone: (StitchPart) -> Unit,
) {
    var box by remember(part) { mutableStateOf(part.box(across)) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) { Text("Cancel") }
                Text(
                    "Crop screenshot ${index + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { onDone(part.withBox(across, box[0], box[1], box[2], box[3])) }) { Text("Done") }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Drag a corner or side to crop. Drag inside to move the box.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { box = listOf(0f, 0f, 1f, 1f) }) { Text("Reset") }
            }
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                val density = LocalDensity.current
                val roomW = with(density) { maxWidth.toPx() }
                val roomH = with(density) { maxHeight.toPx() }
                val (image, ratio) = picture(part, photos, roomW)
                // As big as fits, keeping the screenshot's shape.
                val fitW = minOf(roomW, roomH / ratio)
                val fitH = fitW * ratio
                val reach = with(density) { 28.dp.toPx() }
                val accent = MaterialTheme.colorScheme.primary
                val paper = MaterialTheme.colorScheme.surface
                // Where the finger is while it drags a corner or side, for the magnifier.
                var finger by remember { mutableStateOf<Offset?>(null) }
                var grip by remember { mutableStateOf(Grip.Whole) }
                Box(
                    Modifier
                        .size(with(density) { fitW.toDp() }, with(density) { fitH.toDp() })
                        .semantics { contentDescription = "Crop box" }
                        .pointerInput(fitW, fitH) {
                            detectDragGestures(
                                onDragStart = { at ->
                                    grip = gripAt(box, at, fitW, fitH, reach)
                                    finger = if (grip == Grip.Whole) null else at
                                },
                                onDragEnd = { finger = null },
                                onDragCancel = { finger = null },
                            ) { change, drag ->
                                change.consume()
                                if (finger != null) finger = change.position
                                box = dragBox(box, grip, drag.x / fitW, drag.y / fitH)
                            }
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val scene: DrawScope.() -> Unit = {
                            if (image != null) {
                                drawImage(
                                    image,
                                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                    filterQuality = FilterQuality.Medium,
                                )
                            } else {
                                drawRect(Color(0xFFE9ECEF))
                            }
                            dimOutside(box)
                            val (l, t, r, b) = box
                            val tl = Offset(size.width * l, size.height * t)
                            val br = Offset(size.width * r, size.height * b)
                            drawRect(accent, topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y), style = Stroke(3.dp.toPx()))
                            val dot = 9.dp.toPx()
                            for (p in listOf(tl, Offset(br.x, tl.y), Offset(tl.x, br.y), br)) {
                                drawCircle(Color.White, radius = dot, center = p)
                                drawCircle(accent, radius = dot, center = p, style = Stroke(3.dp.toPx()))
                            }
                            val mid = 6.dp.toPx()
                            for (p in listOf(
                                Offset((tl.x + br.x) / 2, tl.y), Offset((tl.x + br.x) / 2, br.y),
                                Offset(tl.x, (tl.y + br.y) / 2), Offset(br.x, (tl.y + br.y) / 2),
                            )) {
                                drawCircle(accent, radius = mid, center = p)
                            }
                        }
                        scene()
                        finger?.let { f ->
                            // The circle keeps clear of the finger and shows the corner or side being moved.
                            val target = gripPoint(box, grip, f, size.width, size.height)
                            drawLoupe(target, Loupe.place(f.x, f.y, size.width, size.height, this.density), paper, scene)
                        }
                    }
                }
            }
        }
    }
}

/** The point of the box that [grip] moves, in pixels: a corner, or the spot on a side level with the finger. */
private fun gripPoint(box: List<Float>, grip: Grip, finger: Offset, w: Float, h: Float): Offset {
    val (l, t, r, b) = box
    val x = when (grip) {
        Grip.TopLeft, Grip.BottomLeft, Grip.Left -> l * w
        Grip.TopRight, Grip.BottomRight, Grip.Right -> r * w
        else -> finger.x.coerceIn(l * w, r * w)
    }
    val y = when (grip) {
        Grip.TopLeft, Grip.TopRight, Grip.Top -> t * h
        Grip.BottomLeft, Grip.BottomRight, Grip.Bottom -> b * h
        else -> finger.y.coerceIn(t * h, b * h)
    }
    return Offset(x, y)
}

/** The grip nearest [at] within [reach] pixels, else the whole box. */
private fun gripAt(box: List<Float>, at: Offset, w: Float, h: Float, reach: Float): Grip {
    val (l, t, r, b) = box
    val x0 = l * w
    val x1 = r * w
    val y0 = t * h
    val y1 = b * h
    fun near(x: Float, y: Float) = (at - Offset(x, y)).getDistance() <= reach * 1.3f
    return when {
        near(x0, y0) -> Grip.TopLeft
        near(x1, y0) -> Grip.TopRight
        near(x0, y1) -> Grip.BottomLeft
        near(x1, y1) -> Grip.BottomRight
        kotlin.math.abs(at.x - x0) <= reach && at.y in y0..y1 -> Grip.Left
        kotlin.math.abs(at.x - x1) <= reach && at.y in y0..y1 -> Grip.Right
        kotlin.math.abs(at.y - y0) <= reach && at.x in x0..x1 -> Grip.Top
        kotlin.math.abs(at.y - y1) <= reach && at.x in x0..x1 -> Grip.Bottom
        else -> Grip.Whole
    }
}

/** The box after its [grip] moves by [dx], [dy] (fractions of the picture), keeping some of it. */
private fun dragBox(box: List<Float>, grip: Grip, dx: Float, dy: Float): List<Float> {
    val keep = StitchPart.MIN_KEEP
    var (l, t, r, b) = box
    when (grip) {
        Grip.Whole -> {
            val mx = dx.coerceIn(-l, 1f - r)
            val my = dy.coerceIn(-t, 1f - b)
            return listOf(l + mx, t + my, r + mx, b + my)
        }
        else -> {
            if (grip in setOf(Grip.TopLeft, Grip.BottomLeft, Grip.Left)) l = (l + dx).coerceIn(0f, r - keep)
            if (grip in setOf(Grip.TopRight, Grip.BottomRight, Grip.Right)) r = (r + dx).coerceIn(l + keep, 1f)
            if (grip in setOf(Grip.TopLeft, Grip.TopRight, Grip.Top)) t = (t + dy).coerceIn(0f, b - keep)
            if (grip in setOf(Grip.BottomLeft, Grip.BottomRight, Grip.Bottom)) b = (b + dy).coerceIn(t + keep, 1f)
        }
    }
    return listOf(l, t, r, b)
}
