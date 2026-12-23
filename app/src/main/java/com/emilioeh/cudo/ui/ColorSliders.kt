package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.Look
import kotlin.math.roundToInt

/** A color's opacity (0 to 1) and its saturation and value, with the hue kept apart. */
internal object ColorParts {
    fun alpha(argb: Long): Float = ((argb shr 24) and 0xFF) / 255f

    fun hsv(argb: Long): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV((argb or 0xFF000000L).toInt(), it) }

    /**
     * The color from its parts. Opacity never goes all the way to clear, so a color can't be
     * mistaken for "no color".
     */
    fun of(h: Float, s: Float, v: Float, a: Float): Long {
        val rgb = android.graphics.Color.HSVToColor(floatArrayOf(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))).toLong() and 0xFFFFFFL
        val al = (a.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(1, 255).toLong()
        return (al shl 24) or rgb
    }

    /** The same color at full opacity. */
    fun solid(argb: Long): Long = argb or 0xFF000000L

    /** "60%" for a color that's partly clear, or null for a solid one. */
    fun percent(argb: Long): String? {
        val a = (alpha(argb) * 100f).roundToInt()
        return if (a >= 100) null else "$a%"
    }
}

/**
 * Opacity, saturation and value under the swatches of a color panel: a slider for each, with
 * its number beside it to tap and type. Drags show on the item as they go and make one undo step.
 */
@Composable
internal fun ColorSliders(editor: BoardEditor, name: String, current: Long, apply: (Item, Long) -> Item, modifier: Modifier = Modifier) {
    val parts = ColorParts.hsv(current)
    // The hue stays as it was when saturation or value reach 0, where the color itself has none.
    var hue by remember(name) { mutableFloatStateOf(parts[0]) }
    if (parts[1] > 0.01f && parts[2] > 0.01f) hue = parts[0]
    val s = parts[1]
    val v = parts[2]
    val a = ColorParts.alpha(current)
    val latest by rememberUpdatedState(current)
    fun set(live: Boolean, make: (FloatArray, Float) -> Long) {
        val now = latest
        val c = make(ColorParts.hsv(now), ColorParts.alpha(now))
        if (live) editor.restyleLive { apply(it, c) } else editor.restyle { apply(it, c) }
    }
    val opaque = Color(ColorParts.solid(current))
    Column(modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SliderRow(
            "Opacity", a, "%",
            track = { size -> Brush.horizontalGradient(listOf(opaque.copy(alpha = 0f), opaque), endX = size.width) },
            checkered = true,
            thumb = Color(current),
            onLive = { t -> set(true) { _, _ -> ColorParts.of(hue, s, v, t) } },
            onDone = { editor.restyleDone() },
            onTyped = { t -> set(false) { _, _ -> ColorParts.of(hue, s, v, t) } },
        )
        SliderRow(
            "Saturation", s, "",
            track = { size -> Brush.horizontalGradient(listOf(Color(ColorParts.of(hue, 0f, v, 1f)), Color(ColorParts.of(hue, 1f, v, 1f))), endX = size.width) },
            thumb = opaque,
            onLive = { t -> set(true) { _, al -> ColorParts.of(hue, t, v, al) } },
            onDone = { editor.restyleDone() },
            onTyped = { t -> set(false) { _, al -> ColorParts.of(hue, t, v, al) } },
        )
        SliderRow(
            "Value", v, "",
            track = { size -> Brush.horizontalGradient(listOf(Color.Black, Color(ColorParts.of(hue, s, 1f, 1f))), endX = size.width) },
            thumb = opaque,
            onLive = { t -> set(true) { _, al -> ColorParts.of(hue, s, t, al) } },
            onDone = { editor.restyleDone() },
            onTyped = { t -> set(false) { _, al -> ColorParts.of(hue, s, t, al) } },
        )
    }
}

/** One slider: its name and number on top, the track under them. [value] runs 0 to 1, shown as 0 to 100. */
@Composable
private fun SliderRow(
    label: String,
    value: Float,
    suffix: String,
    track: (Size) -> Brush,
    thumb: Color,
    onLive: (Float) -> Unit,
    onDone: () -> Unit,
    onTyped: (Float) -> Unit,
    checkered: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val shown = (value * 100f).roundToInt()
    val latestLive by rememberUpdatedState(onLive)
    val latestDone by rememberUpdatedState(onDone)
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            NumberBox(label, shown, suffix) { n -> onTyped(n / 100f) }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .semantics {
                    contentDescription = "$label slider"
                    progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                    setProgress { t ->
                        latestLive(t.coerceIn(0f, 1f))
                        latestDone()
                        true
                    }
                }
                .pointerInput(Unit) {
                    val pad = 11.dp.toPx()
                    fun at(x: Float) = ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        latestLive(at(down.position.x))
                        drag(down.id) {
                            latestLive(at(it.position.x))
                            it.consume()
                        }
                        latestDone()
                    }
                },
        ) {
            val pad = 11.dp.toPx()
            val h = 12.dp.toPx()
            val top = (size.height - h) / 2
            val w = size.width - 2 * pad
            val trackSize = Size(w + 2 * pad, h)
            val corner = CornerRadius(h / 2)
            val shape = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, top, size.width, top + h, corner)) }
            if (checkered) clipPath(shape) {
                // A checked ground shows through as the color gets clearer.
                val cell = 6.dp.toPx()
                drawRect(Color(0xFFF0F0F4), Offset(0f, top), trackSize)
                var x = 0f
                var k = 0
                while (x < size.width) {
                    drawRect(Color(0xFFC8C8CE), Offset(x, top + if (k % 2 == 0) 0f else cell), Size(cell, cell))
                    x += cell
                    k++
                }
            }
            drawRoundRect(track(trackSize), Offset(0f, top), trackSize, corner)
            val cx = pad + value.coerceIn(0f, 1f) * w
            val cy = size.height / 2
            drawCircle(Color.Black.copy(alpha = 0.35f), 12.dp.toPx(), Offset(cx, cy + 1.dp.toPx()))
            drawCircle(Color.White, 11.dp.toPx(), Offset(cx, cy))
            drawCircle(thumb.copy(alpha = 1f), 7.5.dp.toPx(), Offset(cx, cy))
        }
    }
}

/** The number beside a slider; a tap lets you type one, from 0 to 100. */
@Composable
private fun NumberBox(label: String, value: Int, suffix: String, onTyped: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    fun commit() {
        text.filter { it.isDigit() }.take(3).toIntOrNull()?.let { onTyped(it.coerceIn(0, 100)) }
        editing = false
    }
    BasicTextField(
        value = if (editing) text else "$value$suffix",
        onValueChange = { text = it.filter { c -> c.isDigit() }.take(3) },
        singleLine = true,
        textStyle = TextStyle(color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            commit()
            focus.clearFocus()
        }),
        modifier = Modifier
            .width(58.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(scheme.surfaceContainerHigh)
            .then(if (editing) Modifier.border(2.dp, scheme.primary, RoundedCornerShape(8.dp)) else Modifier)
            .onFocusChanged { f ->
                if (f.isFocused && !editing) {
                    editing = true
                    text = value.toString()
                } else if (!f.isFocused && editing) {
                    commit()
                }
            }
            .semantics { contentDescription = "$label number" },
        decorationBox = { inner -> Box(Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { inner() } },
    )
}
