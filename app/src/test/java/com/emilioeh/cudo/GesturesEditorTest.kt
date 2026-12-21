package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** What the board does for double taps, long presses and finger taps. */
class GesturesEditorTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private var now = 1_000L

    private fun editor(items: List<Item> = emptyList()) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }, clock = { now }).apply {
            viewport(1000f, 2000f, 2f)
            panMode = false
        }

    @Test fun twoQuickTapsOnEmptyBoardAddAStickyThere() {
        val e = editor()
        val wx = e.worldX(310f)
        e.tap(300f, 400f)
        now += 200
        e.tap(310f, 405f)
        val note = e.items.single()
        assertEquals(ItemKind.Sticky, note.kind)
        assertEquals(wx, note.x, 0.01f)
        assertEquals(note.id, e.editingId)
    }

    @Test fun slowOrFarApartTapsAddNothing() {
        val e = editor()
        e.tap(300f, 400f)
        now += 900
        e.tap(300f, 400f)
        now += 100
        e.tap(700f, 1400f)
        assertEquals(0, e.items.size)
    }

    @Test fun doubleTapWithThePencilOutLeavesDotsNotANote() {
        val e = editor()
        e.startDrawing()
        e.tap(300f, 400f)
        now += 100
        e.tap(300f, 400f)
        assertEquals(listOf(ItemKind.Draw, ItemKind.Draw), e.items.map { it.kind })
    }

    @Test fun longPressOnEmptyBoardOpensTheAddRingAndAddsThere() {
        val e = editor()
        val wx = e.worldX(200f)
        val wy = e.worldY(600f)
        e.longPress(200f, 600f)
        assertEquals(200f to 600f, e.quickAdd)
        val note = e.placeInView(ItemKind.Sticky)
        assertEquals(wx, note.x, 0.01f)
        assertEquals(wy, note.y, 0.01f)
        assertNull(e.addAt)
    }

    @Test fun longPressOnAnItemStillPicksItUp() {
        val box = Item("b", ItemKind.Sticky, 0f, 0f, 100f, 100f, locked = true)
        val e = editor(listOf(box))
        e.longPress(e.screenX(0f), e.screenY(0f))
        assertEquals("b", e.selectedId)
        assertNull(e.quickAdd)
    }

    @Test fun longPressInPanModeDoesNothing() {
        val e = editor()
        e.switchPan(true)
        e.longPress(200f, 600f)
        assertNull(e.quickAdd)
    }

    @Test fun fingerUndoAndRedoSaySo() {
        val e = editor()
        e.fingerUndo()
        assertEquals("Nothing to undo", e.blip)
        e.placeInView(ItemKind.Box)
        e.fingerUndo()
        assertEquals("Undone", e.blip)
        assertEquals(0, e.items.size)
        e.fingerRedo()
        assertEquals("Redone", e.blip)
        assertNotNull(e.items.singleOrNull())
    }
}
