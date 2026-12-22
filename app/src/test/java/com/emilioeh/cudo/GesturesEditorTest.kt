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

    @Test fun selectModeBoxesFromOnTopOfAnItemThenGoesBackToCudo() {
        val frame = Item("f", ItemKind.Frame, 0f, 0f, 400f, 400f)
        val a = Item("a", ItemKind.Sticky, -50f, 0f, 60f, 60f)
        val b = Item("b", ItemKind.Sticky, 50f, 0f, 60f, 60f)
        val e = editor(listOf(frame, a, b))
        e.switchMode(com.emilioeh.cudo.edit.BoardMode.Select)
        // Starts on the frame, which Cudo would drag.
        e.dragStart(e.screenX(-120f), e.screenY(-60f))
        e.dragTo(e.screenX(120f), e.screenY(60f), 0f, 0f)
        e.dragEnd()
        assertEquals(setOf("a", "b"), e.selectedIds)
        assertEquals(0f, e.items.first { it.id == "f" }.x, 0.01f)
        assertEquals(com.emilioeh.cudo.edit.BoardMode.Cudo, e.mode)
    }

    @Test fun selectModeTapsAddAndRemove() {
        val a = Item("a", ItemKind.Sticky, -100f, 0f, 60f, 60f)
        val b = Item("b", ItemKind.Sticky, 100f, 0f, 60f, 60f)
        val e = editor(listOf(a, b))
        e.switchMode(com.emilioeh.cudo.edit.BoardMode.Select)
        e.tap(e.screenX(-100f), e.screenY(0f))
        e.tap(e.screenX(100f), e.screenY(0f))
        assertEquals(setOf("a", "b"), e.selectedIds)
        e.tap(e.screenX(-100f), e.screenY(0f))
        assertEquals(setOf("b"), e.selectedIds)
    }

    @Test fun cudoModeMovesItemsAndEmptyBoardMovesTheBoard() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 60f, 60f)
        val e = BoardEditor(listOf(a), mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }, clock = { now }).apply { viewport(1000f, 2000f, 2f) }
        assertEquals(com.emilioeh.cudo.edit.BoardMode.Cudo, e.mode)
        e.dragStart(e.screenX(0f), e.screenY(0f))
        e.dragTo(e.screenX(0f) + 40f, e.screenY(0f), 40f, 0f)
        e.dragEnd()
        assertEquals(20f, e.items.single().x, 0.5f)
        val before = e.camera.value.centerX
        e.dragStart(e.screenX(300f), e.screenY(300f))
        e.dragTo(e.screenX(300f) + 40f, e.screenY(300f), 40f, 0f)
        e.dragEnd()
        assertEquals(20f, kotlin.math.abs(before - e.camera.value.centerX), 0.5f)
    }

    private fun dragBy(e: BoardEditor, wx: Float, wy: Float, byX: Float, byY: Float) {
        val sx = e.screenX(wx)
        val sy = e.screenY(wy)
        e.dragStart(sx, sy)
        // A few steps, the way a finger moves.
        for (k in 1..4) e.dragTo(sx + byX * 2f * k / 4, sy + byY * 2f * k / 4, byX * 2f / 4, byY * 2f / 4)
    }

    @Test fun movingSnapsToAnotherItemsEdgeAndTicks() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 60f, 60f)
        val b = Item("b", ItemKind.Sticky, 200f, 100f, 60f, 60f)
        val e = editor(listOf(a, b)).apply { snapping = true }
        dragBy(e, 0f, 0f, 0f, 97f)
        assertNotNull(e.snapView)
        assertEquals(true, e.snapView!!.guides.isNotEmpty())
        assertEquals(true, e.snapTicks >= 1)
        e.dragEnd()
        // Its top lines up with the other note's top, three points further than the finger went.
        assertEquals(100f, e.items.first { it.id == "a" }.y, 0.01f)
        assertNull(e.snapView)
    }

    @Test fun withTheMagnetOffItemsGoWhereTheFingerGoes() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 60f, 60f)
        val b = Item("b", ItemKind.Sticky, 200f, 100f, 60f, 60f)
        val e = editor(listOf(a, b)).apply { snapping = false }
        dragBy(e, 0f, 0f, 0f, 97f)
        // The gaps still show while it moves.
        assertEquals(true, e.snapView!!.gaps.isNotEmpty())
        e.dragEnd()
        assertEquals(97f, e.items.first { it.id == "a" }.y, 0.01f)
        assertEquals(0f, e.items.first { it.id == "a" }.x, 0.01f)
    }

    @Test fun awayFromItemsTheCornerSnapsToTheDots() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 60f, 60f)
        val e = editor(listOf(a)).apply { snapping = true; gridStep = 16f }
        dragBy(e, 0f, 0f, 41f, 23f)
        e.dragEnd()
        val b = e.items.single().bounds()
        assertEquals(0f, b[0] % 16f, 0.01f)
        assertEquals(0f, b[1] % 16f, 0.01f)
    }

    @Test fun resizingSnapsTheDraggedEdge() {
        val box = Item("b", ItemKind.Box, 0f, 0f, 100f, 100f, filled = true)
        val wall = Item("w", ItemKind.Box, 200f, 300f, 100f, 40f, filled = true)
        val e = editor(listOf(box, wall)).apply { snapping = true; select("b") }
        // Pull the bottom-right corner to just short of the other box's left edge (x 150).
        val sx = e.screenX(50f)
        val sy = e.screenY(50f)
        e.dragStart(sx, sy)
        e.dragTo(e.screenX(146f), e.screenY(83f), 0f, 0f)
        e.dragEnd()
        val b = e.items.first { it.id == "b" }.bounds()
        assertEquals(150f, b[2], 0.5f)
        assertEquals(80f, b[3], 0.5f)
    }

    @Test fun middleGuidesStayInTheGapsBetweenItems() {
        val box = floatArrayOf(0f, 0f, 60f, 60f)
        val other = floatArrayOf(100f, 0f, 160f, 60f)
        val middle = com.emilioeh.cudo.model.Snap.guides(box, listOf(other)).filter { it.y1 == 30f && it.y2 == 30f }
        assertEquals(1, middle.size)
        assertEquals(60f, middle[0].x1, 0.01f)
        assertEquals(100f, middle[0].x2, 0.01f)
    }

    @Test fun longPressOnAnotherItemMeasuresUntilLift() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 60f, 60f)
        val b = Item("b", ItemKind.Sticky, 200f, 0f, 60f, 60f)
        val e = editor(listOf(a, b)).apply { select("a") }
        e.longPress(e.screenX(200f), e.screenY(0f))
        assertEquals("a", e.selectedId)
        assertEquals(140f, e.snapView!!.gaps.single().length, 0.01f)
        e.longPressEnded()
        assertNull(e.snapView)
    }
}
