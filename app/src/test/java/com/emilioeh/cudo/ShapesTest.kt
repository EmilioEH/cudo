package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Shape
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class ShapesTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item> = emptyList()) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
        }

    private fun shape(shape: Shape, filled: Boolean) =
        Item("s", ItemKind.Box, 0f, 0f, 200f, 200f, shape = shape).let { if (filled) it.asFilled() else it.asOutline() }

    @Test fun aTapWithTheShapeToolMakesTheChosenShape() {
        val e = editor()
        e.boxShape = Shape.Circle
        e.placing = ItemKind.Box
        e.tap(e.screenX(0f), e.screenY(0f))
        val made = e.items.single()
        assertEquals(Shape.Circle, made.shape)
        // A circle starts round, not stretched like a box.
        assertEquals(made.w, made.h, 0.01f)
        e.boxShape = Shape.Rounded
        e.placing = ItemKind.Box
        e.tap(e.screenX(600f), e.screenY(0f))
        assertEquals(Shape.Rounded, e.items.last().shape)
        assertEquals(Defaults.BOX_W, e.items.last().w, 0.01f)
    }

    @Test fun aFilledCircleIsTouchedInsideButNotInItsCorners() {
        val c = shape(Shape.Circle, filled = true)
        assertTrue(c.contains(0f, 0f))
        assertTrue(c.contains(90f, 0f))
        assertFalse(c.contains(90f, 90f))
    }

    @Test fun anOutlineCircleIsTouchedOnlyNearItsRing() {
        val c = shape(Shape.Circle, filled = false)
        assertTrue(c.contains(99f, 0f))
        assertFalse(c.contains(0f, 0f))
        assertFalse(c.contains(95f, 95f))
    }

    @Test fun aDiamondIsTouchedInsideItsPointsOnly() {
        val d = shape(Shape.Diamond, filled = true)
        assertTrue(d.contains(0f, 0f))
        assertTrue(d.contains(45f, 45f))
        assertFalse(d.contains(60f, 60f))
        val outline = shape(Shape.Diamond, filled = false)
        assertFalse(outline.contains(0f, 0f))
        assertTrue(outline.contains(49f, 49f))
    }

    @Test fun arrowsMeetACircleOnItsCurve() {
        val c = shape(Shape.Circle, filled = false)
        val (ex, ey) = c.edgeToward(300f, 300f, gap = 0f)
        assertEquals(100f, hypot(ex, ey), 0.5f)
        val (sx, sy) = c.edgeToward(300f, 0f, gap = 0f)
        assertEquals(100f, sx, 0.5f)
        assertEquals(0f, sy, 0.5f)
    }

    @Test fun arrowsMeetADiamondOnItsSide() {
        val d = shape(Shape.Diamond, filled = false)
        val (ex, ey) = d.edgeToward(300f, 300f, gap = 0f)
        assertEquals(50f, ex, 0.5f)
        assertEquals(50f, ey, 0.5f)
    }

    @Test fun changingTheShapeCanBeUndoneAndSetsTheNextShape() {
        val e = editor(listOf(Item("b", ItemKind.Box, 0f, 0f, 200f, 120f)))
        e.select("b")
        e.setShape(Shape.Diamond)
        assertEquals(Shape.Diamond, e.items.single().shape)
        assertEquals(Shape.Diamond, e.boxShape)
        e.undo()
        assertEquals(Shape.Box, e.items.single().shape)
    }

    @Test fun boardsSavedBeforeShapesStillOpenAsBoxes() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val old = """{"id":"b","kind":"Box","x":0,"y":0,"w":10,"h":10}"""
        assertEquals(Shape.Box, json.decodeFromString(Item.serializer(), old).shape)
        val round = json.decodeFromString(Item.serializer(), json.encodeToString(Item.serializer(), shape(Shape.Circle, true)))
        assertEquals(Shape.Circle, round.shape)
    }
}
