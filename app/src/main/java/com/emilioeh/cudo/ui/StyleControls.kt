package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.Palette
import kotlin.math.min
import kotlin.math.roundToInt

private val Rainbow = listOf(
    Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF00C7BE),
    Color(0xFF007AFF), Color(0xFFAF52DE), Color(0xFFFF3B30),
)

private val HueStops = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 1f, 1f))) }

private fun colorName(argb: Long): String {
    if (argb == Look.NONE) return "No color"
    val i = Palette.argb.indexOf(argb)
    return if (i >= 0) Palette.names[i] else "Color ${Look.hex(argb)}"
}

/** One round color button. [Look.NONE] shows as white with a red slash. */
@Composable
fun ColorDot(argb: Long, selected: Boolean, onClick: () -> Unit, label: String = colorName(argb)) {
    val outline = MaterialTheme.colorScheme.outline
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(if (selected) 30.dp else 26.dp)
                .clip(CircleShape)
                .background(if (argb == Look.NONE) Color.White else Color(argb))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else outline.copy(alpha = 0.35f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (argb == Look.NONE) {
                Canvas(Modifier.size(20.dp)) {
                    drawLine(Color(0xFFF03E3E), Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = 2.dp.toPx())
                }
            }
        }
    }
}

/** The rainbow button that opens the color picker. */
@Composable
private fun MoreColorsDot(onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "More colors" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Brush.sweepGradient(Rainbow)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White))
        }
    }
}

/** "A" for automatic text color on stickies: black or white, whichever reads on the note. */
@Composable
private fun AutoDot(selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "Automatic"
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(if (selected) 30.dp else 26.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text("A", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * The six one-tap colors, then colors already used on this board, then a button for any color.
 * [auto] is null when there is no automatic choice, else whether it's the current one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorChoices(
    value: Long,
    recent: List<Long>,
    allowNone: Boolean,
    onPick: (Long) -> Unit,
    auto: Boolean? = null,
    onAuto: () -> Unit = {},
) {
    var picking by remember { mutableStateOf(false) }
    val isAuto = auto == true
    FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (auto != null) AutoDot(isAuto, onAuto)
        if (allowNone) ColorDot(Look.NONE, selected = !isAuto && value == Look.NONE, onClick = { onPick(Look.NONE) })
        for (c in Palette.argb) ColorDot(c, selected = !isAuto && value == c, onClick = { onPick(c) })
        for (c in recent) ColorDot(c, selected = !isAuto && value == c, onClick = { onPick(c) })
        MoreColorsDot { picking = true }
    }
    if (picking) {
        ColorPickerDialog(
            initial = if (value == Look.NONE || value == Look.AUTO) Palette.argb[Palette.RED] else value,
            onDismiss = { picking = false },
            onPick = {
                picking = false
                onPick(it)
            },
        )
    }
}

/** Any color: a saturation and brightness square, a hue bar and a hex box. */
@Composable
fun ColorPickerDialog(initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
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

    fun setFromHex(argb: Long) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb.toInt(), hsv)
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick a color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val pure = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .semantics { contentDescription = "Shade" }
                        .pointerInput(Unit) {
                            fun set(o: Offset) {
                                editingHex = false
                                sat = (o.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (o.y / size.height).coerceIn(0f, 1f)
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
                        .height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .semantics { contentDescription = "Hue" }
                        .pointerInput(Unit) {
                            fun set(o: Offset) {
                                editingHex = false
                                hue = (o.x / size.width).coerceIn(0f, 1f) * 359.9f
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
                            .size(44.dp)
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
        },
        confirmButton = { TextButton(onClick = { onPick(current) }) { Text("Use color") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun StyleLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
    )
}

@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit, textStyle: TextStyle = MaterialTheme.typography.labelLarge) {
    Box(
        Modifier
            .padding(end = 6.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = on }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = textStyle, color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun IconPill(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit, short: String = label) {
    val tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .padding(end = 6.dp, bottom = 6.dp)
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                selected = on
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        Text(short, style = MaterialTheme.typography.labelLarge, color = tint, modifier = Modifier.padding(start = 6.dp).clearAndSetSemantics { })
    }
}

/** A slider with its value shown beside its name. Moving it is one undo step. */
@Composable
private fun NumberSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text("${value.roundToInt()}", style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            value = value.coerceIn(range),
            onValueChange = { onChange(it.roundToInt().toFloat()) },
            onValueChangeFinished = onDone,
            valueRange = range,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

/** Inside, border and text settings for the selected item. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyleControls(editor: BoardEditor, item: Item, painter: ItemPainter, modifier: Modifier = Modifier) {
    val recent = editor.colorsInUse()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (item.snapsSquare) {
            StyleLabel("Shape")
            FlowRow {
                Pill(if (item.shape == com.emilioeh.cudo.model.Shape.Circle) "True circle" else "Make square", item.isSquare, { editor.makeSquare() })
                Pill("Lock proportions", item.keepShape, { editor.setKeepShape(!item.keepShape) })
            }
        }
        if (item.kind.turns) {
            StyleLabel("Angle")
            FlowRow {
                Pill("Straight", item.rotation == 0f, { editor.straighten() })
                Pill("Turn 45°", false, { editor.turnBy(45f) })
                Pill("Turn 90°", false, { editor.turnBy(90f) })
            }
        }
        if (item.kind == ItemKind.Line) {
            StyleLabel("Line color")
            ColorChoices(item.strokeColor, recent, allowNone = false, onPick = { c -> editor.restyle { it.copy(strokeArgb = c) } })
            NumberSlider(
                "Line thickness",
                item.borderWidth,
                1f..Defaults.MAX_BORDER,
                onChange = { v -> editor.restyleLive { it.copy(strokeWidth = v) } },
                onDone = editor::restyleDone,
            )
            DashChoices("Line style", item.dash) { d -> editor.setDash(d) }
        } else if (item.kind == ItemKind.Icon) {
            StyleLabel("Icon color")
            ColorChoices(item.inkColor, recent, allowNone = false, onPick = { c -> editor.restyle { it.copy(textArgb = c) } })
        } else if (item.kind != ItemKind.Text) {
            if (item.kind != ItemKind.Photo) {
                StyleLabel("Inside")
                ColorChoices(item.fillColor, recent, allowNone = true, onPick = { c -> editor.restyle { it.copy(fillArgb = c) } })
            }
            StyleLabel("Border")
            ColorChoices(
                item.strokeColor,
                recent,
                allowNone = true,
                onPick = { c ->
                    editor.restyle {
                        val w = when {
                            it.borderWidth > 0f -> it.borderWidth
                            it.kind == ItemKind.Box || it.kind == ItemKind.Photo -> Defaults.BOX_STROKE
                            else -> Defaults.STICKY_BORDER
                        }
                        it.copy(strokeArgb = c, strokeWidth = w)
                    }
                },
            )
            if (item.strokeColor != Look.NONE) {
                NumberSlider(
                    "Border thickness",
                    item.borderWidth,
                    1f..Defaults.MAX_BORDER,
                    onChange = { v -> editor.restyleLive { it.copy(strokeWidth = v) } },
                    onDone = editor::restyleDone,
                )
                DashChoices("Border style", item.dash) { d -> editor.setDash(d) }
            }
        }
        if (item.hasCorners && (item.kind != ItemKind.Text || item.hasFill || item.borderWidth > 0f)) {
            NumberSlider(
                "Round corners",
                item.cornerRadius(),
                0f..min(Defaults.MAX_CORNER, (min(item.w, item.h) / 2).roundToInt().toFloat()).coerceAtLeast(1f),
                onChange = { v -> editor.setCornerLive(v) },
                onDone = editor::restyleDone,
            )
        }
        if (item.kind == ItemKind.Frame) {
            StyleLabel("Name color")
            ColorChoices(
                item.titleArgb,
                recent,
                allowNone = false,
                onPick = { c -> editor.restyle { it.copy(titleArgb = c) } },
                auto = item.titleArgb == Look.AUTO,
                onAuto = { editor.restyle { it.copy(titleArgb = Look.AUTO) } },
            )
            NumberSlider(
                "Name size",
                item.titleSize,
                Defaults.MIN_TITLE..Defaults.MAX_TITLE,
                onChange = { v -> editor.restyleLive { it.copy(titleSize = v) } },
                onDone = editor::restyleDone,
            )
        }
        if (item.kind.hasText) {
            val sticky = item.kind == ItemKind.Sticky
            StyleLabel("Text color")
            ColorChoices(
                item.inkColor,
                recent,
                allowNone = false,
                onPick = { c -> editor.restyle { it.copy(textArgb = c) } },
                auto = if (sticky) item.textArgb == Look.AUTO else null,
                onAuto = { editor.restyle { it.copy(textArgb = Look.AUTO) } },
            )
            StyleLabel("Font")
            var picking by remember { mutableStateOf(false) }
            FlowRow {
                Look.fonts.forEachIndexed { i, name ->
                    Pill(
                        name,
                        on = item.fontName.isEmpty() && item.font == i,
                        onClick = { editor.restyle { it.copy(font = i, fontName = "") } },
                        textStyle = TextStyle(fontFamily = fontFamilyOf(i), fontSize = 16.sp),
                    )
                }
                Pill(
                    item.fontName.ifEmpty { "More fonts" },
                    on = item.fontName.isNotEmpty(),
                    onClick = { picking = true },
                    textStyle = TextStyle(
                        fontFamily = if (item.fontName.isNotEmpty()) Fonts.family(item.fontName) else FontFamily.Default,
                        fontSize = 16.sp,
                    ),
                )
            }
            if (picking) {
                FontPickerDialog(
                    current = item.fontName,
                    onDismiss = { picking = false },
                    onPick = { name ->
                        picking = false
                        editor.restyle { it.copy(fontName = name) }
                    },
                    onFailed = { name ->
                        editor.note = "Couldn't download $name. Check your connection and try again."
                    },
                )
            }
            FlowRow {
                Pill("B", item.bold, { editor.restyle { it.copy(bold = !it.bold) } }, TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp))
                Pill("I", item.italic, { editor.restyle { it.copy(italic = !it.italic) } }, TextStyle(fontStyle = FontStyle.Italic, fontSize = 16.sp))
                Pill("U", item.underline, { editor.restyle { it.copy(underline = !it.underline) } }, TextStyle(textDecoration = TextDecoration.Underline, fontSize = 16.sp))
                Spacer(Modifier.width(8.dp))
                val icons = listOf(ToolIcons.AlignLeft, ToolIcons.AlignCenter, ToolIcons.AlignRight)
                for (i in 0..2) {
                    IconPill(icons[i], "Align ${Look.alignNames[i].lowercase()}", item.textAlign == i, {
                        editor.restyle { it.copy(align = i) }
                    }, short = Look.alignNames[i])
                }
            }
            if (sticky) {
                FlowRow {
                    Pill("Fit to note", item.autoFit, {
                        val fitted = painter.stickyFont(item)
                        editor.restyle { it.copy(autoFit = !it.autoFit, fontSize = fitted) }
                    })
                }
            }
            if (!sticky || !item.autoFit) {
                NumberSlider(
                    "Text size",
                    item.fontSize,
                    Defaults.MIN_TEXT..(if (sticky) 96f else 160f),
                    onChange = { v -> editor.restyleLive { it.copy(fontSize = v) } },
                    onDone = editor::restyleDone,
                )
            }
        }
    }
}

/** Solid, dashed or dotted, for a line or a border. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashChoices(label: String, value: Dash, onPick: (Dash) -> Unit) {
    StyleLabel(label)
    FlowRow {
        for (d in Dash.entries) {
            Pill(d.name, on = value == d, onClick = { onPick(d) })
        }
    }
}
