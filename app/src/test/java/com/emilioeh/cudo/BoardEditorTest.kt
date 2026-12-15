package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardEditorTest {
    // A 1000 x 2000 pixel screen at 2 pixels per dp, looking at board point 0,0 at 100%.
    private val lineHeight = TextHeight { text, font, _ -> text.lines().size * font * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item> = emptyList(), camera: Camera = Camera()) =
        BoardEditor(items, mutableStateOf(camera), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
        }

    private fun BoardEditor.sx(wx: Float) = screenX(wx)
    private fun BoardEditor.sy(wy: Float) = screenY(wy)

    @Test fun aStickyIsOneTapAndUndoTakesItAway() {
        val e = editor()
        val s = e.placeInView(ItemKind.Sticky)
        assertEquals(s.id, e.editingId)
        e.setText("Too busy")
        e.finishEditing()
        assertEquals("Too busy", e.items.single().text)
        assertEquals(Palette.YELLOW, e.items.single().color)
        assertTrue(e.canUndo)
        e.undo()
        assertTrue(e.items.isEmpty())
        e.redo()
        assertEquals("Too busy", e.items.single().text)
    }

    @Test fun emptyTextGoesAwayButEmptyStickiesStay() {
        val e = editor()
        e.placeInView(ItemKind.Text)
        e.finishEditing()
        assertTrue(e.items.isEmpty())
        e.placeInView(ItemKind.Sticky)
        e.finishEditing()
        assertEquals(1, e.items.size)
    }

    @Test fun textGrowsTallerAsLinesAreAdded() {
        val e = editor()
        e.placeInView(ItemKind.Text)
        e.setText("one\ntwo\nthree")
        assertEquals(3 * Defaults.TEXT_SIZE * 1.25f, e.items.single().h, 0.01f)
    }

    @Test fun dragAnItemToMoveItInOneUndoStep() {
        val item = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val e = editor(listOf(item))
        e.dragStart(e.sx(0f), e.sy(0f))
        e.dragTo(e.sx(10f), e.sy(0f), 20f, 0f)
        e.dragTo(e.sx(50f), e.sy(20f), 80f, 40f)
        e.dragEnd()
        assertEquals(50f, e.items.single().x, 0.01f)
        assertEquals(20f, e.items.single().y, 0.01f)
        assertEquals("a", e.selectedId)
        e.undo()
        assertEquals(0f, e.items.single().x, 0.01f)
        assertFalse(e.canUndo)
    }

    @Test fun draggingEmptyPaperOrALockedItemMovesTheBoard() {
        val locked = Item("a", ItemKind.Box, 0f, 0f, 100f, 100f, filled = true, locked = true)
        val e = editor(listOf(locked))
        e.dragStart(e.sx(0f), e.sy(0f))
        e.dragTo(e.sx(0f) + 200f, e.sy(0f), 200f, 0f)
        e.dragEnd()
        assertEquals(0f, e.items.single().x, 0.01f)
        assertEquals(-100f, e.camera.value.centerX, 0.01f)
        assertNull(e.selectedId)
        e.longPress(e.sx(0f), e.sy(0f))
        assertEquals("a", e.selectedId)
    }

    @Test fun drawABoxByDragging() {
        val e = editor()
        e.placing = ItemKind.Box
        e.dragStart(e.sx(-50f), e.sy(-20f))
        e.dragTo(e.sx(150f), e.sy(80f), 0f, 0f)
        e.dragEnd()
        val box = e.items.single()
        assertEquals(200f, box.w, 0.01f)
        assertEquals(100f, box.h, 0.01f)
        assertEquals(50f, box.x, 0.01f)
        assertEquals(Palette.RED, box.color)
        assertFalse(box.filled)
        assertNull(e.placing)
        assertEquals(box.id, e.selectedId)
    }

    @Test fun tappingTheSelectedStickyStartsTyping() {
        val e = editor(listOf(Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)))
        e.tap(e.sx(0f), e.sy(0f))
        assertEquals("a", e.selectedId)
        assertNull(e.editingId)
        e.tap(e.sx(0f), e.sy(0f))
        assertEquals("a", e.editingId)
        e.tap(e.sx(400f), e.sy(400f))
        assertNull(e.editingId)
        assertNull(e.selectedId)
    }

    @Test fun cornerHandleResizes() {
        val e = editor(listOf(Item("a", ItemKind.Box, 0f, 0f, 100f, 100f, filled = true)))
        e.select("a")
        e.dragStart(e.sx(50f), e.sy(50f))
        e.dragTo(e.sx(150f), e.sy(100f), 0f, 0f)
        e.dragEnd()
        val b = e.items.single()
        assertEquals(200f, b.w, 0.01f)
        assertEquals(150f, b.h, 0.01f)
    }

    @Test fun orderDuplicateDeleteAndBack() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val b = Item("b", ItemKind.Sticky, 300f, 0f, 100f, 100f)
        val e = editor(listOf(a, b))
        e.select("a")
        e.bringToFront()
        assertEquals(listOf("b", "a"), e.items.map { it.id })
        e.sendToBack()
        assertEquals(listOf("a", "b"), e.items.map { it.id })
        e.duplicate()
        assertEquals(3, e.items.size)
        assertEquals(e.items[1].id, e.selectedId)
        assertNotEquals("a", e.selectedId)
        e.setColor(Palette.BLUE)
        assertEquals(Palette.BLUE, e.selected!!.color)
        e.delete()
        assertEquals(listOf("a", "b"), e.items.map { it.id })
        e.select("b")
        assertTrue(e.back())
        assertNull(e.selectedId)
        assertFalse(e.back())
    }

    @Test fun twoFingersZoomAroundTheirMiddle() {
        val e = editor()
        e.transform(500f, 1000f, 0f, 0f, 2f)
        assertEquals(2f, e.camera.value.zoom, 0.001f)
        assertEquals(0f, e.camera.value.centerX, 0.001f)
    }
}
