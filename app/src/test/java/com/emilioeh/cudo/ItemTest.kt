package com.emilioeh.cudo

import com.emilioeh.cudo.model.History
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemTest {
    private val sticky = Item("a", ItemKind.Sticky, x = 100f, y = 100f, w = 200f, h = 100f)

    @Test fun touchesFollowTheTurn() {
        assertTrue(sticky.contains(190f, 100f))
        assertFalse(sticky.contains(100f, 190f))
        val turned = sticky.copy(rotation = 90f)
        assertFalse(turned.contains(190f, 100f))
        assertTrue(turned.contains(100f, 190f))
    }

    @Test fun outlineBoxesLetTouchesThroughTheMiddle() {
        val box = Item("b", ItemKind.Box, 0f, 0f, 200f, 200f)
        assertFalse(box.contains(0f, 0f))
        assertTrue(box.contains(99f, 0f))
        assertTrue(box.copy(filled = true).contains(0f, 0f))
    }

    @Test fun resizingKeepsTheOppositeCorner() {
        val r = sticky.resizeCorner(1, 1, 300f, 250f)
        assertEquals(0f, r.x - r.w / 2, 0.01f)
        assertEquals(50f, r.y - r.h / 2, 0.01f)
        assertEquals(300f, r.w, 0.01f)
        assertEquals(200f, r.h, 0.01f)
    }

    @Test fun resizingTurnedItemsKeepsTheOppositeCorner() {
        val turned = sticky.copy(rotation = 30f)
        val before = turned.corners()[0]
        val r = turned.resizeCorner(1, 1, 400f, 300f)
        val after = r.corners()[0]
        assertEquals(before.first, after.first, 0.01f)
        assertEquals(before.second, after.second, 0.01f)
    }

    @Test fun resizingTextGrowsTheLetters() {
        val text = Item("t", ItemKind.Text, 0f, 0f, 200f, 30f, fontSize = 24f)
        val r = text.resizeCorner(1, 1, 300f, 30f)
        assertEquals(2f, r.w / text.w, 0.01f)
        assertEquals(48f, r.fontSize, 0.01f)
    }

    @Test fun turningSnapsToStraight() {
        assertEquals(90f, sticky.rotateToward(300f, 102f).rotation, 0.01f)
        assertEquals(0f, sticky.rotateToward(101f, 0f).rotation, 0.01f)
        assertEquals(45f, sticky.rotateToward(200f, 0f).rotation, 0.5f)
    }

    @Test fun historyGoesBackAndForth() {
        val h = History()
        val a = listOf(sticky)
        val b = listOf(sticky, sticky.copy(id = "b"))
        h.record(emptyList())
        h.record(a)
        assertEquals(a, h.undo(b))
        assertEquals(emptyList<Item>(), h.undo(a))
        assertNull(h.undo(emptyList()))
        assertEquals(a, h.redo(emptyList()))
        h.record(a)
        assertFalse(h.canRedo)
    }
}
