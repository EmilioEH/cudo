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
        e.boxShape = Shape.Box
        e.placing = ItemKind.Box
        e.tap(e.screenX(600f), e.screenY(0f))
        assertEquals(Shape.Box, e.items.last().shape)
        assertEquals(Defaults.BOX_W, e.items.last().w, 0.01f)
        e.boxShape = Shape.Triangle
        e.placing = ItemKind.Box
        e.tap(e.screenX(-600f), e.screenY(0f))
        assertEquals(Shape.Triangle, e.items.last().shape)
        assertEquals(e.items.last().w, e.items.last().h, 0.01f)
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

    @Test fun aTriangleIsTouchedInsideItsSlopesOnly() {
        val t = shape(Shape.Triangle, filled = true)
        assertTrue(t.contains(0f, 0f))
        assertTrue(t.contains(0f, -95f))
        assertTrue(t.contains(90f, 95f))
        // The top corners of its box are empty.
        assertFalse(t.contains(80f, -80f))
        assertFalse(t.contains(-80f, -80f))
        val outline = shape(Shape.Triangle, filled = false)
        assertFalse(outline.contains(0f, 20f))
        assertTrue(outline.contains(0f, 99f))
    }

    @Test fun arrowsMeetATriangleOnItsSidesAndBase() {
        val t = shape(Shape.Triangle, filled = false)
        val (bx, by) = t.edgeToward(0f, 300f, gap = 0f)
        assertEquals(0f, bx, 0.5f)
        assertEquals(100f, by, 0.5f)
        val (tx, ty) = t.edgeToward(0f, -300f, gap = 0f)
        assertEquals(0f, tx, 0.5f)
        assertEquals(-100f, ty, 0.5f)
        // From the right it meets the slope, halfway up where the side is half as far out.
        val (sx, sy) = t.edgeToward(300f, 0f, gap = 0f)
        assertEquals(50f, sx, 0.5f)
        assertEquals(0f, sy, 0.5f)
    }

    @Test fun roundCornersAreOneUndoStepAndStayInsideTheBox() {
        val e = editor(listOf(Item("b", ItemKind.Box, 0f, 0f, 200f, 80f)))
        e.select("b")
        e.setCornerLive(10f)
        e.setCornerLive(30f)
        e.restyleDone()
        assertEquals(30f, e.items.single().corner, 0.01f)
        e.undo()
        assertEquals(Defaults.BOX_CORNER, e.items.single().cornerRadius(), 0.01f)
        // Too round for its height draws as round as it can, a pill.
        assertEquals(40f, e.items.single().copy(corner = 500f).cornerRadius(), 0.01f)
    }

    @Test fun everyShapeWithCornersCanBeRounded() {
        val items = listOf(
            Item("d", ItemKind.Box, 0f, 0f, 100f, 100f, shape = Shape.Diamond),
            Item("t", ItemKind.Box, 300f, 0f, 100f, 100f, shape = Shape.Triangle),
            Item("n", ItemKind.Sticky, 600f, 0f, 100f, 100f),
            Item("p", ItemKind.Photo, 900f, 0f, 100f, 100f),
            Item("f", ItemKind.Frame, 0f, 600f, 300f, 400f),
        )
        assertEquals(4f, items[2].cornerRadius(), 0.01f)
        assertEquals(0f, items[3].cornerRadius(), 0.01f)
        assertEquals(0f, items[4].cornerRadius(), 0.01f)
        val e = editor(items)
        for (id in listOf("d", "t", "n", "p", "f")) {
            e.select(id)
            e.setCornerLive(20f)
            e.restyleDone()
            assertEquals(id, 20f, e.items.first { it.id == id }.cornerRadius(), 0.01f)
        }
        // A circle has no corners, and neither does a line.
        assertFalse(Item("c", ItemKind.Box, 0f, 0f, 100f, 100f, shape = Shape.Circle).hasCorners)
        assertFalse(Item("l", ItemKind.Line, 0f, 0f, 100f, 0f).hasCorners)
    }

    @Test fun aRoundedBoxFromTheLastTestBuildOpensAsABoxWithRoundCorners() {
        val e = editor(listOf(Item("r", ItemKind.Box, 0f, 0f, 200f, 100f, shape = Shape.Rounded)))
        val item = e.items.single()
        assertEquals(Shape.Box, item.shape)
        assertEquals(20f, item.corner, 0.01f)
        assertFalse(Shape.Rounded in Shape.picks)
    }

    @Test fun boardsSavedBeforeShapesStillOpenAsBoxes() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val old = """{"id":"b","kind":"Box","x":0,"y":0,"w":10,"h":10}"""
        assertEquals(Shape.Box, json.decodeFromString(Item.serializer(), old).shape)
        val round = json.decodeFromString(Item.serializer(), json.encodeToString(Item.serializer(), shape(Shape.Circle, true)))
        assertEquals(Shape.Circle, round.shape)
    }
}
