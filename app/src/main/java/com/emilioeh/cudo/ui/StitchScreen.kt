package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
                        across -> "Drag the bars to trim the sides that repeat."
                        else -> "Drag the bars to trim the parts that repeat."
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
            if (snackbar != null) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
        }
    }
}

/** A screenshot's picture for a column [widthPx] wide, and its height over width. */
@Composable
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
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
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
                    val dim = Color.Black.copy(alpha = 0.55f)
                    if (across) {
                        drawRect(dim, size = Size(size.width * part.start, size.height))
                        drawRect(dim, topLeft = Offset(size.width * part.end, 0f), size = Size(size.width * (1f - part.end), size.height))
                    } else {
                        drawRect(dim, size = Size(size.width, size.height * part.start))
                        drawRect(dim, topLeft = Offset(0f, size.height * part.end), size = Size(size.width, size.height * (1f - part.end)))
                    }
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
        val shown = with(density) { (widthPx * ratio * part.kept).toDp() }
        Canvas(Modifier.fillMaxWidth().height(shown)) {
            if (image != null) {
                val top = (image.height * part.start).roundToInt()
                val bottom = (image.height * part.end).roundToInt().coerceAtLeast(top + 1)
                drawImage(
                    image,
                    srcOffset = IntOffset(0, top),
                    srcSize = IntSize(image.width, bottom - top),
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
    val wide = with(density) { (tallPx / ratio * part.kept).toDp() }
    Canvas(Modifier.width(wide).height(tall)) {
        val image = loaded
        if (image != null) {
            val left = (image.width * part.start).roundToInt()
            val right = (image.width * part.end).roundToInt().coerceAtLeast(left + 1)
            drawImage(
                image,
                srcOffset = IntOffset(left, 0),
                srcSize = IntSize(right - left, image.height),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Medium,
            )
        } else {
            drawRect(Color(0xFFE9ECEF))
        }
    }
}
