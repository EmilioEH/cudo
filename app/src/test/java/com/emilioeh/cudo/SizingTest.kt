package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Angles
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class SizingTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item>) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
            panMode = false
        }

    private fun BoardEditor.item(id: String) = items.first { it.id == id }

    @Test fun aBoxCanBeSizedFarSmallerThanBefore() {
        val b = Item("b", ItemKind.Box, 0f, 0f, 100f, 60f)
        val small = b.resizeCorner(1, 1, -50f + 5f, -30f + 3f)
        assertEquals(5f, small.w, 0.01f)
        assertEquals(3f, small.h, 0.01f)
    }

    @Test fun closeToSquarePullsToATrueSquare() {
        val b = Item("b", ItemKind.Box, 0f, 0f, 100f, 60f)
        val near = b.resizeCorner(1, 1, -50f + 100f, -30f + 104f)
        assertEquals(104f, near.w, 0.01f)
        assertEquals(104f, near.h, 0.01f)
        assertTrue(near.isSquare)
        val far = b.resizeCorner(1, 1, -50f + 100f, -30f + 130f)
        assertFalse(far.isSquare)
    }

    @Test fun lockedProportionsKeepTheShape() {
        val b = Item("b", ItemKind.Box, 0f, 0f, 200f, 100f, keepShape = true)
        val r = b.resizeCorner(1, 1, -100f + 300f, -50f + 120f)
        assertEquals(2f, r.w / r.h, 0.001f)
    }

    @Test fun anglesSnapToStandardOnesNearby() {
        assertEquals(45f, Angles.snap(49f), 0.001f)
        assertEquals(30f, Angles.snap(32f), 0.001f)
        assertEquals(37f, Angles.snap(37f), 0.001f)
        assertEquals(0f, Angles.snap(357f), 0.001f)
        assertEquals(90f, Angles.snap(-270f), 0.001f)
        assertEquals("45°", Angles.lineLabel(135f))
    }

    @Test fun aNewLineSnapsFlatWhenDrawnNearlyFlat() {
        val e = editor(emptyList())
        e.placing = ItemKind.Line
        e.dragStart(200f, 1000f)
        e.dragTo(600f, 1020f, 400f, 20f)
        assertEquals("0°", e.readout?.text)
        e.dragEnd()
        val line = e.items.single()
        assertEquals(line.lineStart().second, line.lineEnd().second, 0.01f)
    }

    @Test fun turningShowsTheAngleAndSnaps() {
        val e = editor(listOf(Item("b", ItemKind.Box, 0f, 0f, 200f, 100f)))
        e.select("b")
        val (rx, ry) = e.handles()!!.rotate!!
        e.dragStart(rx, ry)
        // Swing the turn handle to the right of the middle, a little above: about 87 degrees.
        e.dragTo(e.screenX(300f), e.screenY(-15f), 0f, 0f)
        assertEquals(90f, e.item("b").rotation, 0.01f)
        assertEquals("90°", e.readout?.text)
        e.dragEnd()
        assertNull(e.readout)
    }

    @Test fun tinyItemsKeepHandlesApartAndCanStillBeMoved() {
        val e = editor(listOf(Item("t", ItemKind.Box, 0f, 0f, 4f, 4f)))
        e.select("t")
        val h = e.handles()!!
        val cx = e.screenX(0f)
        val cy = e.screenY(0f)
        for ((x, y) in h.corners) {
            assertTrue(abs(x - cx) >= BoardEditor.HANDLE_SPREAD_DP * 2f - 0.01f)
            assertTrue(abs(y - cy) >= BoardEditor.HANDLE_SPREAD_DP * 2f - 0.01f)
        }
        // A finger on the middle moves it instead of taking a corner.
        e.dragStart(cx, cy)
        e.dragTo(cx + 40f, cy, 40f, 0f)
        e.dragEnd()
        assertEquals(20f, e.item("t").x, 0.01f)
        assertEquals(4f, e.item("t").w, 0.01f)
    }

    @Test fun takingAHandleOffCenterDoesNotMakeItJump() {
        val e = editor(listOf(Item("b", ItemKind.Box, 0f, 0f, 200f, 100f)))
        e.select("b")
        val (hx, hy) = e.handles()!!.corners[2]
        e.dragStart(hx + 20f, hy + 16f)
        e.dragTo(hx + 20f, hy + 16f, 0f, 0f)
        assertEquals(200f, e.item("b").w, 0.01f)
        assertEquals(100f, e.item("b").h, 0.01f)
        // The magnifier centers on the corner itself, not the finger.
        assertEquals(hx, e.loupeTarget!!.first, 0.01f)
        e.dragTo(hx + 60f, hy + 16f, 40f, 0f)
        assertEquals(220f, e.item("b").w, 0.01f)
        e.dragEnd()
    }

    @Test fun aSmallDrawnBoxStaysSmallButATapStillGivesTheStandardBox() {
        val e = editor(emptyList())
        e.placing = ItemKind.Box
        e.dragStart(200f, 1000f)
        e.dragTo(240f, 1030f, 40f, 30f)
        e.dragEnd()
        val drawn = e.items.single()
        assertEquals(20f, drawn.w, 0.01f)
        assertEquals(15f, drawn.h, 0.01f)

        e.placing = ItemKind.Box
        e.dragStart(400f, 1000f)
        e.dragTo(405f, 1004f, 5f, 4f)
        e.dragEnd()
        assertTrue(e.items.last().w > 100f)
    }

    @Test fun styleButtonsSquareAndTurn() {
        val e = editor(listOf(Item("b", ItemKind.Box, 0f, 0f, 200f, 100f)))
        e.select("b")
        e.makeSquare()
        assertEquals(200f, e.item("b").h, 0.01f)
        e.turnBy(45f)
        e.turnBy(90f)
        assertEquals(135f, e.item("b").rotation, 0.01f)
        e.straighten()
        assertEquals(0f, e.item("b").rotation, 0.01f)
        e.setKeepShape(true)
        assertTrue(e.item("b").keepShape)
    }
}
