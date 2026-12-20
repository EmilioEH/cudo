package com.emilioeh.cudo.ui

import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.Shape
import kotlin.math.abs
import kotlin.math.min

/** What the style choices need from the screen around them. */
class StyleHooks(
    /** Opens the full color picker, changing the picked item live with [apply]. */
    val anyColor: (title: String, initial: Long, apply: (Item, Long) -> Item) -> Unit,
    /** Opens the list of every font. */
    val fonts: () -> Unit,
    /** The size a sticky's text is fitted to. */
    val stickyFont: (Item) -> Float,
)

/** An outline shape's border is all there is of it, so it can't be taken away. */
internal fun outlineOnly(item: Item) = (item.kind == ItemKind.Box && !item.hasFill) || item.kind == ItemKind.Line || item.kind == ItemKind.Draw

internal fun Item.withBorderColor(c: Long): Item {
    if (c == Look.NONE) return copy(strokeArgb = Look.NONE)
    val w = when {
        borderWidth > 0f -> borderWidth
        kind == ItemKind.Box || kind == ItemKind.Photo -> Defaults.BOX_STROKE
        else -> Defaults.STICKY_BORDER
    }
    return copy(strokeArgb = c, strokeWidth = w)
}

/** The six one-tap colors as dots, with none or automatic where they make sense, then any color. */
internal fun colorItems(
    editor: BoardEditor,
    hooks: StyleHooks,
    title: String,
    current: Long,
    none: Boolean,
    auto: Boolean? = null,
    apply: (Item, Long) -> Item,
): List<ArcItem> = buildList {
    val isAuto = auto == true
    if (auto != null) add(ArcItem("Auto", null, "Automatic color", swatch = Look.AUTO, on = isAuto, weight = 0.8f) { editor.restyle { apply(it, Look.AUTO) } })
    if (none) add(ArcItem("None", null, "No color", swatch = Look.NONE, on = !isAuto && current == Look.NONE, weight = 0.8f) { editor.restyle { apply(it, Look.NONE) } })
    Palette.argb.forEachIndexed { i, c ->
        add(ArcItem(Palette.names[i], null, Palette.names[i], swatch = c, on = !isAuto && current == c, weight = 0.8f) { editor.restyle { apply(it, c) } })
    }
    if (!isAuto && current != Look.NONE && current != Look.AUTO && current !in Palette.argb) {
        add(ArcItem("Yours", null, "Color in use", swatch = current, on = true, weight = 0.8f))
    }
    add(ArcItem("More", null, "More colors", rainbow = true, weight = 0.8f) { hooks.anyColor(title, current, apply) })
}

internal fun fillItems(editor: BoardEditor, hooks: StyleHooks, item: Item): List<ArcItem> {
    if (item.kind == ItemKind.Icon) {
        return listOf(
            ArcItem("Outline", ToolIcons.Outline, "Outline icon", on = !item.filled) { editor.setIconFilled(false) },
            ArcItem("Filled", ToolIcons.Filled, "Filled icon", on = item.filled) { editor.setIconFilled(true) },
        )
    }
    val current = if (item.hasFill) item.fillColor else Look.NONE
    return colorItems(editor, hooks, "Fill", current, none = true) { it, c ->
        when {
            c == Look.NONE -> it.asOutline()
            it.hasFill -> it.copy(fillArgb = c)
            else -> it.asFilled().copy(fillArgb = c)
        }
    }.map { if (it.swatch == Look.NONE) ArcItem("Outline", null, "Outline", swatch = Look.NONE, on = it.on, weight = 0.8f, onClick = it.onClick) else it }
}

internal val THICKNESS = listOf(1f, 2f, 4f, 8f, 16f)

internal fun thicknessItems(editor: BoardEditor, item: Item): List<ArcItem> = buildList {
    val line = item.kind == ItemKind.Line
    if (!outlineOnly(item)) {
        add(ArcItem("None", null, "No border", on = item.borderWidth == 0f, weight = 0.85f) { editor.restyle { it.copy(strokeArgb = Look.NONE) } })
    }
    for (w in THICKNESS) {
        val label = w.toInt().toString()
        add(
            ArcItem(label, null, "Thickness $label", on = item.borderWidth > 0f && abs(item.borderWidth - w) < 0.1f, weight = 0.85f) {
                editor.restyle {
                    if (line || it.strokeColor != Look.NONE) {
                        it.copy(strokeWidth = w)
                    } else {
                        it.copy(strokeArgb = Palette.argb[Palette.BLACK], strokeWidth = w)
                    }
                }
            },
        )
    }
}

internal val TEXT_STEPS = listOf(10f, 12f, 14f, 16f, 18f, 20f, 22f, 24f, 28f, 32f, 36f, 40f, 48f, 56f, 64f, 72f, 80f, 96f, 120f, 140f, 160f)
internal val TITLE_STEPS = listOf(10f, 12f, 14f, 16f, 18f, 20f, 24f, 28f, 32f, 40f, 48f, 56f, 64f, 72f)

/** Smaller, the size now, and bigger. */
internal fun stepItems(what: String, value: Float, steps: List<Float>, set: (Float) -> Unit, before: () -> Float = { value }): List<ArcItem> {
    val lower = steps.lastOrNull { it < value - 0.5f }
    val higher = steps.firstOrNull { it > value + 0.5f }
    return listOf(
        ArcItem("Smaller", ToolIcons.Minus, "Smaller", enabled = lower != null) {
            val v = before()
            steps.lastOrNull { it < v - 0.5f }?.let(set)
        },
        ArcItem(Math.round(value).toString(), null, "$what ${Math.round(value)}", weight = 0.8f),
        ArcItem("Bigger", ToolIcons.Plus, "Bigger", enabled = higher != null) {
            val v = before()
            steps.firstOrNull { it > v + 0.5f }?.let(set)
        },
    )
}

internal fun textSizeItems(editor: BoardEditor, hooks: StyleHooks, item: Item): List<ArcItem> {
    val sticky = item.kind == ItemKind.Sticky
    val max = if (sticky) 96f else 160f
    val shown = if (sticky && item.autoFit) hooks.stickyFont(item) else item.fontSize
    val steps = TEXT_STEPS.filter { it <= max }
    val items = stepItems(
        what = "Text size",
        value = shown,
        steps = steps,
        set = { v -> editor.restyle { it.copy(fontSize = v, autoFit = false) } },
    )
    if (!sticky) return items
    return items + ArcItem("Fit", null, "Fit to note", on = item.autoFit) {
        val fitted = hooks.stickyFont(item)
        editor.restyle { it.copy(autoFit = !it.autoFit, fontSize = fitted) }
    }
}

internal fun cornerItems(editor: BoardEditor, item: Item): List<ArcItem> {
    val most = min(Defaults.MAX_CORNER, min(item.w, item.h) / 2f).coerceAtLeast(1f)
    val now = item.cornerRadius()
    val choices = listOf("None" to 0f, "Small" to 6f, "Medium" to 14f, "Large" to 28f, "Round" to most)
        .filter { (label, v) -> label == "Round" || v < most - 0.5f }
    return choices.map { (label, v) ->
        ArcItem(label, null, "$label corners", on = abs(now - v) < 0.5f, weight = 0.9f) { editor.setCorner(v) }
    }
}

internal fun squareItems(editor: BoardEditor, item: Item): List<ArcItem> = listOf(
    ArcItem(
        if (item.kind == ItemKind.Box && item.shape == Shape.Circle) "Circle" else "Square",
        if (item.kind == ItemKind.Box && item.shape == Shape.Circle) ToolIcons.Circle else ToolIcons.Box,
        if (item.kind == ItemKind.Box && item.shape == Shape.Circle) "True circle" else "Make square",
        on = item.isSquare,
    ) { editor.makeSquare() },
    ArcItem("Keep shape", ToolIcons.Lock, "Lock proportions", on = item.keepShape) { editor.setKeepShape(!item.keepShape) },
)

internal fun sameAngle(a: Float, b: Float): Boolean {
    val d = Math.floorMod(Math.round(a - b), 360)
    return d == 0
}

internal fun endsIcon(item: Item) = when {
    item.startHead && item.endHead -> ToolIcons.EndsBoth
    item.endHead -> ToolIcons.EndsEnd
    item.startHead -> ToolIcons.EndsStart
    else -> ToolIcons.EndsNone
}

internal fun routeIcon(route: Route) = when (route) {
    Route.Straight -> ToolIcons.RouteStraight
    Route.Curved -> ToolIcons.RouteCurved
    Route.Angled -> ToolIcons.RouteAngled
}

/** What a picked item is called, for the corner button and the layers list. */
fun kindName(item: Item) = when (item.kind) {
    ItemKind.Sticky -> "Sticky note"
    ItemKind.Box -> item.shape.label
    ItemKind.Text -> "Text"
    ItemKind.Photo -> when {
        item.isStitch -> "Stitch"
        item.isCollage -> "Collage"
        else -> "Photo"
    }
    ItemKind.Frame -> "Frame"
    ItemKind.Line -> if (item.endHead || item.startHead) "Arrow" else "Line"
    ItemKind.Icon -> "Icon"
    ItemKind.Draw -> "Drawing"
}

/** The corner button's name for what's picked. */
fun pickedTitle(editor: BoardEditor): String? {
    val one = editor.selected
    val picked = editor.picked
    return when {
        one != null -> kindName(one) + if (one.locked) ", locked" else ""
        picked.size > 1 -> if (editor.pickedGroup != null) "Group of ${picked.size}" else "${picked.size} picked"
        else -> null
    }
}
