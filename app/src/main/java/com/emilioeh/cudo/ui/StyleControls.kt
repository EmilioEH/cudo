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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.model.Look

private val HueStops = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 1f, 1f))) }

/**
 * Any color: a saturation and brightness square, a hue bar and a hex box. Every change goes to
 * [onChange] straight away, so the picked item shows it as you drag.
 */
@Composable
fun ColorChooser(initial: Long, onChange: (Long) -> Unit, modifier: Modifier = Modifier) {
    val start = remember(initial) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val current = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
    var hexText by remember { mutableStateOf(Look.hex(initial)) }
    var editingHex by remember { mutableStateOf(false) }
    val shownHex = if (editingHex) hexText else Look.hex(current)

    // The opacity stays as it was; the sliders under the swatches change it.
    val alphaBits = if (initial == Look.NONE || initial == Look.AUTO) 0xFF000000L else (initial and 0xFF000000L).let { if (it == 0L) 0xFF000000L else it }
    fun send() = onChange((android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFL) or alphaBits)

    fun setFromHex(argb: Long) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb.toInt(), hsv)
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
        send()
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val pure = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .semantics { contentDescription = "Shade" }
                .pointerInput(Unit) {
                    fun set(o: Offset) {
                        editingHex = false
                        sat = (o.x / size.width).coerceIn(0f, 1f)
                        value = 1f - (o.y / size.height).coerceIn(0f, 1f)
                        send()
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        set(down.position)
                        drag(down.id) {
                            set(it.position)
                            it.consume()
                        }
                    }
                },
        ) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, pure)))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val c = Offset(sat * size.width, (1f - value) * size.height)
            drawCircle(Color.White, radius = 9.dp.toPx(), center = c, style = Stroke(3.dp.toPx()))
            drawCircle(Color.Black.copy(alpha = 0.4f), radius = 10.5.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .semantics { contentDescription = "Hue" }
                .pointerInput(Unit) {
                    fun set(o: Offset) {
                        editingHex = false
                        hue = (o.x / size.width).coerceIn(0f, 1f) * 359.9f
                        send()
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        set(down.position)
                        drag(down.id) {
                            set(it.position)
                            it.consume()
                        }
                    }
                },
        ) {
            drawRect(Brush.horizontalGradient(HueStops))
            val x = hue / 360f * size.width
            drawCircle(Color.White, radius = 10.dp.toPx(), center = Offset(x, size.height / 2), style = Stroke(3.dp.toPx()))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(current))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(12.dp))
            OutlinedTextField(
                value = shownHex,
                onValueChange = {
                    editingHex = true
                    hexText = it.take(7)
                    Look.parseHex(it)?.let(::setFromHex)
                },
                label = { Text("Hex") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
