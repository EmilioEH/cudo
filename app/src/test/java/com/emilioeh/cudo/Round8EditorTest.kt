package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.Shape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Round8EditorTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item>) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
            panMode = false
        }

    private val tri = Item("tr", ItemKind.Box, 0f, 0f, 100f, 100f, shape = Shape.Triangle, filled = true)

    private fun BoardEditor.drag(ax: Float, ay: Float, bx: Float, by: Float) {
        dragStart(screenX(ax), screenY(ay))
        for (k in 1..10) dragTo(screenX(ax + (bx - ax) * k / 10), screenY(ay + (by - ay) * k / 10), 0f, 0f)
        dragEnd()
    }

    @Test fun aDraggedCornerCatchesInLineWithItsNeighborAndTheOthersStayPut() {
        val e = editor(listOf(tri))
        e.tap(e.screenX(0f), e.screenY(20f))
        e.pointsOn = true
        assertEquals(3, e.vertexDots().size)
        // The top corner, dragged to just right of the bottom-left corner's line.
        e.drag(0f, -50f, -46f, -60f)
        val t = e.items.single()
        val (x0, y0) = t.vertexWorld(0)
        assertEquals(-50f, x0, 0.01f)
        assertEquals(-60f, y0, 0.01f)
        val (x2, y2) = t.vertexWorld(2)
        assertEquals(-50f, x2, 0.01f)
        assertEquals(50f, y2, 0.01f)
        val (x1, _) = t.vertexWorld(1)
        assertEquals(50f, x1, 0.01f)
        e.undo()
        assertTrue(e.items.single().vertices.isEmpty())
    }

    @Test fun aTapOnACornerDotPicksItToRoundOnItsOwn() {
        val e = editor(listOf(tri))
        e.tap(e.screenX(0f), e.screenY(20f))
        e.pointsOn = true
        e.tap(e.screenX(50f), e.screenY(50f))
        assertEquals(1, e.pickedVertex)
        e.setVertexRound(1, 12f)
        val t = e.items.single()
        assertEquals(12f, t.roundAt(1), 0.01f)
        assertTrue(t.customPoly)
        e.resetPoints()
        assertTrue(!e.items.single().customPoly)
    }

    @Test fun draggingAConnectDotOntoAnotherItemJoinsThemWithACurvedArrow() {
        val a = Item("a", ItemKind.Box, 0f, 0f, 100f, 100f, filled = true)
        val b = Item("b", ItemKind.Box, 300f, 0f, 100f, 100f, filled = true)
        val e = editor(listOf(a, b))
        e.tap(e.screenX(0f), e.screenY(0f))
        val dots = e.connectDots()
        assertEquals(4, dots.size)
        val (rx, ry) = dots[1]
        e.drag(e.worldX(rx), e.worldY(ry), 300f, 0f)
        val line = e.items.single { it.isLine }
        assertEquals("a", line.fromId)
        assertEquals("b", line.toId)
        assertEquals(Route.Curved, line.route)
        assertTrue(line.endHead)
    }
}
