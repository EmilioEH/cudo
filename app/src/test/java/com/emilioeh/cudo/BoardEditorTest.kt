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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.emilioeh.cudo.edit.NewPhoto
import com.emilioeh.cudo.model.Crop
import org.junit.Test

class BoardEditorTest {
    // A 1000 x 2000 pixel screen at 2 pixels per dp, looking at board point 0,0 at 100%.
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item> = emptyList(), camera: Camera = Camera()) =
        BoardEditor(items, mutableStateOf(camera), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
            // Most tests here are about Select; the board itself opens in Move.
            panMode = false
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

    @Test fun draggingEmptyPaperDrawsASelectionBoxAndLeavesTheBoardStill() {
        val locked = Item("a", ItemKind.Box, 0f, 0f, 100f, 100f, filled = true, locked = true)
        val e = editor(listOf(locked))
        e.dragStart(e.sx(0f), e.sy(0f))
        e.dragTo(e.sx(0f) + 200f, e.sy(0f) + 200f, 200f, 200f)
        assertTrue(e.selectBox != null)
        e.dragEnd()
        assertNull(e.selectBox)
        assertEquals(0f, e.items.single().x, 0.01f)
        assertEquals(0f, e.camera.value.centerX, 0.01f)
        assertNull(e.selectedId)
        e.longPress(e.sx(0f), e.sy(0f))
        assertEquals("a", e.selectedId)
    }

    @Test fun moveModeDragsTheBoardOnEmptySpaceAndStillMovesItems() {
        val note = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val e = editor(listOf(note))
        // Move is what a board opens in.
        assertTrue(BoardEditor(emptyList(), mutableStateOf(Camera()), lineHeight).panMode)
        e.panMode = true
        e.dragStart(e.sx(500f), e.sy(500f))
        e.dragTo(e.sx(500f) + 200f, e.sy(500f), 200f, 0f)
        assertNull(e.selectBox)
        e.dragEnd()
        assertTrue(kotlin.math.abs(e.camera.value.centerX) > 1f)
        assertTrue(e.selectedIds.isEmpty())
        assertEquals(0f, e.items.single().x, 0.01f)
        // Dragging an item still moves it.
        e.dragStart(e.sx(50f), e.sy(50f))
        e.dragTo(e.sx(50f) + 40f, e.sy(50f), 40f, 0f)
        e.dragEnd()
        assertEquals("a", e.selectedId)
        assertTrue(e.items.single().x > 1f)
        // Back to Select: empty space draws the box again.
        e.panMode = false
        e.dragStart(e.sx(800f), e.sy(800f))
        e.dragTo(e.sx(800f) + 50f, e.sy(800f) + 50f, 50f, 50f)
        assertTrue(e.selectBox != null)
        e.dragEnd()
    }

    @Test fun aSelectionBoxPicksWholeItemsInsideIt() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val b = Item("b", ItemKind.Sticky, 200f, 0f, 100f, 100f)
        val c = Item("c", ItemKind.Sticky, 400f, 0f, 100f, 100f) // only half inside
        val big = Item("p", ItemKind.Box, 0f, 0f, 2000f, 2000f) // an outline box behind it all
        val lockedOne = Item("l", ItemKind.Sticky, 200f, 200f, 50f, 50f, locked = true)
        val e = editor(listOf(big, a, b, c, lockedOne))
        e.dragStart(e.sx(-80f), e.sy(-80f))
        e.dragTo(e.sx(400f), e.sy(300f), 0f, 0f)
        e.dragEnd()
        assertEquals(setOf("a", "b"), e.selectedIds)
        assertNull(e.selectedId)
        assertEquals(listOf("a", "b"), e.picked.map { it.id })
        assertEquals(1f, e.camera.value.zoom, 0.001f)
    }

    @Test fun aSecondFingerDropsTheSelectionBox() {
        val e = editor(listOf(Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)))
        e.dragStart(e.sx(-200f), e.sy(-200f))
        e.dragTo(e.sx(200f), e.sy(200f), 0f, 0f)
        e.transform(500f, 1000f, 30f, 0f, 1f)
        assertNull(e.selectBox)
        assertTrue(e.selectedIds.isEmpty())
        e.dragEnd()
        assertTrue(e.selectedIds.isEmpty())
    }

    @Test fun selectMoreAddsAndRemovesWithTaps() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val b = Item("b", ItemKind.Sticky, 300f, 0f, 100f, 100f)
        val e = editor(listOf(a, b))
        e.tap(e.sx(0f), e.sy(0f))
        e.addMode = true
        e.tap(e.sx(300f), e.sy(0f))
        assertEquals(setOf("a", "b"), e.selectedIds)
        e.tap(e.sx(150f), e.sy(600f)) // a miss keeps the pick
        assertEquals(setOf("a", "b"), e.selectedIds)
        assertNull(e.editingId)
        e.tap(e.sx(0f), e.sy(0f))
        assertEquals(setOf("b"), e.selectedIds)
        e.tap(e.sx(300f), e.sy(0f))
        assertTrue(e.selectedIds.isEmpty())
        assertFalse(e.addMode)
    }

    @Test fun selectMoreAddsWithASelectionBoxToo() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val b = Item("b", ItemKind.Sticky, 300f, 0f, 100f, 100f)
        val e = editor(listOf(a, b))
        e.select("a")
        e.addMode = true
        e.dragStart(e.sx(200f), e.sy(-100f))
        e.dragTo(e.sx(400f), e.sy(100f), 0f, 0f)
        e.dragEnd()
        assertEquals(setOf("a", "b"), e.selectedIds)
    }

    @Test fun draggingOnePickedItemMovesThemAllButLockedOnes() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val b = Item("b", ItemKind.Sticky, 300f, 0f, 100f, 100f)
        val l = Item("l", ItemKind.Sticky, 600f, 0f, 100f, 100f, locked = true)
        val e = editor(listOf(a, b, l))
        e.select("a")
        e.addMode = true
        e.tap(e.sx(300f), e.sy(0f))
        e.longPress(e.sx(600f), e.sy(0f))
        assertEquals(setOf("a", "b", "l"), e.selectedIds)
        e.dragStart(e.sx(300f), e.sy(0f))
        e.dragTo(e.sx(350f), e.sy(40f), 0f, 0f)
        e.dragEnd()
        assertEquals(listOf(50f, 350f, 600f), e.items.map { it.x })
        assertEquals(listOf(40f, 40f, 0f), e.items.map { it.y })
        e.undo()
        assertEquals(listOf(0f, 300f, 600f), e.items.map { it.x })
    }

    @Test fun arrangeMovesOneStepOrAllTheWay() {
        val e = editor(listOf("a", "b", "c", "d").mapIndexed { i, id -> Item(id, ItemKind.Sticky, i * 50f, 0f, 100f, 100f) })
        e.select("b")
        assertTrue(e.canBringForward)
        assertTrue(e.canSendBackward)
        e.bringForward()
        assertEquals(listOf("a", "c", "b", "d"), e.items.map { it.id })
        e.sendBackward()
        e.sendBackward()
        assertEquals(listOf("b", "a", "c", "d"), e.items.map { it.id })
        assertFalse(e.canSendBackward)
        e.bringToFront()
        assertEquals(listOf("a", "c", "d", "b"), e.items.map { it.id })
        assertFalse(e.canBringForward)
        e.undo()
        assertEquals(listOf("b", "a", "c", "d"), e.items.map { it.id })
    }

    @Test fun arrangeKeepsAPickedGroupTogetherInItsOrder() {
        val e = editor(listOf("a", "b", "c", "d").mapIndexed { i, id -> Item(id, ItemKind.Sticky, i * 150f, 0f, 100f, 100f) })
        e.select("a")
        e.addMode = true
        e.tap(e.sx(150f), e.sy(0f))
        e.bringForward()
        assertEquals(listOf("c", "a", "b", "d"), e.items.map { it.id })
        e.bringToFront()
        assertEquals(listOf("c", "d", "a", "b"), e.items.map { it.id })
        e.sendToBack()
        assertEquals(listOf("a", "b", "c", "d"), e.items.map { it.id })
    }

    @Test fun duplicateCopiesEveryPickedItemAsOneStep() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val b = Item("b", ItemKind.Sticky, 300f, 0f, 100f, 100f, locked = true)
        val c = Item("c", ItemKind.Sticky, 600f, 0f, 100f, 100f)
        val e = editor(listOf(a, b, c))
        e.select("a")
        e.addMode = true
        e.longPress(e.sx(300f), e.sy(0f))
        e.duplicate()
        assertEquals(5, e.items.size)
        assertEquals(listOf("a", e.items[1].id, "b", e.items[3].id, "c"), e.items.map { it.id })
        assertEquals(setOf(e.items[1].id, e.items[3].id), e.selectedIds)
        assertFalse(e.items[3].locked)
        assertEquals(324f, e.items[3].x, 0.01f)
        e.undo()
        assertEquals(3, e.items.size)
    }

    @Test fun lockAndDeleteWorkOnTheWholePick() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val b = Item("b", ItemKind.Sticky, 300f, 0f, 100f, 100f)
        val c = Item("c", ItemKind.Sticky, 600f, 0f, 100f, 100f)
        val e = editor(listOf(a, b, c))
        e.select("a")
        e.addMode = true
        e.tap(e.sx(300f), e.sy(0f))
        e.toggleLock()
        assertEquals(listOf(true, true, false), e.items.map { it.locked })
        e.toggleLock()
        assertEquals(listOf(false, false, false), e.items.map { it.locked })
        e.delete()
        assertEquals(listOf("c"), e.items.map { it.id })
        assertTrue(e.selectedIds.isEmpty())
        assertFalse(e.addMode)
        e.undo()
        assertEquals(3, e.items.size)
    }

    @Test fun alignLinesUpEdgesAndMiddles() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f) // x is the middle, so -50..50 each way
        val b = Item("b", ItemKind.Sticky, 300f, 200f, 200f, 50f) // 200..400, 175..225
        val e = editor(listOf(a, b))
        e.select("a")
        e.addMode = true
        e.tap(e.sx(300f), e.sy(200f))
        e.align(com.emilioeh.cudo.edit.Align.Left)
        assertEquals(listOf(-50f, -50f), e.items.map { it.bounds()[0] })
        e.align(com.emilioeh.cudo.edit.Align.Right)
        assertEquals(listOf(150f, 150f), e.items.map { it.bounds()[2] })
        e.align(com.emilioeh.cudo.edit.Align.Center)
        assertEquals(listOf(e.items[0].x, e.items[0].x), e.items.map { it.x })
        e.align(com.emilioeh.cudo.edit.Align.Top)
        assertEquals(listOf(-50f, -50f), e.items.map { it.bounds()[1] })
        e.align(com.emilioeh.cudo.edit.Align.Bottom)
        assertEquals(listOf(50f, 50f), e.items.map { it.bounds()[3] })
        e.align(com.emilioeh.cudo.edit.Align.Middle)
        assertEquals(e.items[0].y, e.items[1].y, 0.01f)
        e.undo()
        assertEquals(50f, e.items[0].bounds()[3], 0.01f)
    }

    @Test fun spaceEvenlyMakesTheGapsTheSame() {
        val a = Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f) // -50..50
        val b = Item("b", ItemKind.Sticky, 120f, 300f, 60f, 100f) // ends up between
        val c = Item("c", ItemKind.Sticky, 550f, 0f, 100f, 100f) // 500..600
        val e = editor(listOf(c, a, b))
        e.select("a")
        e.addMode = true
        e.tap(e.sx(120f), e.sy(300f))
        e.spaceEvenly(across = true)
        assertEquals(setOf("a", "b"), e.selectedIds) // only two picked: nothing happens
        assertEquals(120f, e.items.first { it.id == "b" }.x, 0.01f)
        e.tap(e.sx(550f), e.sy(0f))
        e.spaceEvenly(across = true)
        // Space from -50 to 600 is 650, items take 260, so each of the two gaps is 195.
        val bb = e.items.first { it.id == "b" }.bounds()
        assertEquals(50f + 195f, bb[0], 0.01f)
        assertEquals(300f, e.items.first { it.id == "b" }.y, 0.01f)
        assertEquals(550f, e.items.first { it.id == "c" }.x, 0.01f)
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
        assertEquals(Palette.argb[Palette.RED], box.strokeColor)
        assertFalse(box.hasFill)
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

    @Test fun textHandlesResizeTheBoxAndTheTextWraps() {
        // About half a letter's size per letter, wrapped at the box's width.
        val wrapping = TextHeight {
            val perLine = maxOf(1, (it.w / (it.fontSize * 0.5f)).toInt())
            kotlin.math.ceil(it.text.length / perLine.toFloat()) * it.fontSize * 1.25f
        }
        val t = Item("t", ItemKind.Text, 0f, 0f, 400f, 30f, fontSize = 24f, text = "a".repeat(30))
        val e = BoardEditor(listOf(t), mutableStateOf(Camera()), wrapping, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
            panMode = false
        }
        e.select("t")
        val top = e.items.single().bounds()[1]
        e.dragStart(e.sx(200f), e.sy(15f))
        e.dragTo(e.sx(0f), e.sy(15f), 0f, 0f)
        e.dragEnd()
        val r = e.items.single()
        assertEquals(24f, r.fontSize, 0.01f)
        assertEquals(200f, r.w, 0.01f)
        // Half as wide makes two lines, and the top edge stays put.
        assertEquals(60f, r.h, 0.01f)
        assertEquals(top, r.bounds()[1], 0.01f)
    }

    @Test fun aGroupIsPickedAndMovedTogether() {
        val e = editor(listOf(Item("a", ItemKind.Box, 0f, 0f, 100f, 100f, filled = true), Item("b", ItemKind.Box, 200f, 0f, 100f, 100f, filled = true)))
        e.pickAll(listOf("a", "b"))
        assertTrue(e.canGroup)
        e.group()
        assertEquals("Grouped once", 1, e.items.map { it.group }.distinct().size)
        assertNotNull(e.pickedGroup)
        e.select(null)
        // One tap picks the whole group.
        e.tap(e.sx(0f), e.sy(0f))
        assertEquals(setOf("a", "b"), e.selectedIds)
        e.dragStart(e.sx(0f), e.sy(0f))
        e.dragTo(e.sx(50f), e.sy(20f), 0f, 0f)
        e.dragEnd()
        assertEquals(listOf(50f, 250f), e.items.map { it.x })
        // Ungrouped, a tap picks just one again.
        e.ungroup()
        assertFalse(e.canUngroup)
        e.select(null)
        e.tap(e.sx(50f), e.sy(20f))
        assertEquals(setOf("a"), e.selectedIds)
        e.undo()
        e.select(null)
        e.tap(e.sx(50f), e.sy(20f))
        assertEquals(setOf("a", "b"), e.selectedIds)
    }

    @Test fun aGroupsCornerSizesTheWholeGroup() {
        val e = editor(listOf(
            Item("a", ItemKind.Box, 0f, 0f, 100f, 100f, filled = true, group = "g"),
            Item("t", ItemKind.Text, 200f, 0f, 100f, 100f, fontSize = 20f, text = "Hi", group = "g"),
        ))
        e.select("a")
        val h = e.handles()!!
        assertNull(h.rotate)
        // Bottom-right corner of the box around both: 250, 50 on the board.
        val corner = h.corners[2]
        e.dragStart(corner.first, corner.second)
        e.dragTo(e.sx(550f), e.sy(150f), 0f, 0f)
        e.dragEnd()
        val a = e.items.first { it.id == "a" }
        val t = e.items.first { it.id == "t" }
        // Twice the size, from the top-left corner at -50, -50.
        assertEquals(200f, a.w, 0.01f)
        assertEquals(50f, a.x, 0.01f)
        assertEquals(450f, t.x, 0.01f)
        assertEquals(40f, t.fontSize, 0.01f)
        e.undo()
        assertEquals(100f, e.items.first { it.id == "a" }.w, 0.01f)
    }

    @Test fun aSecondTapOnTextInAGroupEditsIt() {
        val e = editor(listOf(
            Item("a", ItemKind.Box, 0f, 0f, 100f, 100f, filled = true, group = "g"),
            Item("t", ItemKind.Text, 200f, 0f, 100f, 30f, fontSize = 24f, text = "Hi", group = "g"),
        ))
        e.tap(e.sx(200f), e.sy(0f))
        assertEquals(setOf("a", "t"), e.selectedIds)
        e.tap(e.sx(200f), e.sy(0f))
        assertEquals("t", e.editingId)
    }

    @Test fun duplicatingAGroupMakesANewGroup() {
        val e = editor(listOf(
            Item("a", ItemKind.Box, 0f, 0f, 100f, 100f, group = "g"),
            Item("b", ItemKind.Box, 200f, 0f, 100f, 100f, group = "g"),
        ))
        e.select("a")
        e.duplicate()
        val copies = e.items.filter { it.id !in setOf("a", "b") }
        assertEquals(2, copies.size)
        assertEquals(1, copies.map { it.group }.distinct().size)
        assertTrue(copies.all { it.group.isNotEmpty() && it.group != "g" })
        assertEquals(copies.map { it.id }.toSet(), e.selectedIds)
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
        e.setMainColor(Palette.argb[Palette.BLUE])
        assertEquals(Palette.argb[Palette.BLUE], e.selected!!.fillColor)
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

    @Test fun styleChangesAreOneUndoStepEach() {
        val e = editor(listOf(Item("t", ItemKind.Text, 0f, 0f, 200f, 30f, fontSize = 24f, text = "Hi")))
        e.select("t")
        e.restyle { it.copy(bold = true, font = 1) }
        assertTrue(e.selected!!.bold)
        // A slider drag is one step, and the text box grows with the letters.
        e.restyleLive { it.copy(fontSize = 30f) }
        e.restyleLive { it.copy(fontSize = 40f) }
        e.restyleDone()
        assertEquals(40f, e.selected!!.fontSize, 0.01f)
        assertEquals(50f, e.selected!!.h, 0.01f)
        e.undo()
        assertEquals(24f, e.selected!!.fontSize, 0.01f)
        assertTrue(e.selected!!.bold)
        e.undo()
        assertFalse(e.selected!!.bold)
    }

    @Test fun pickedColorsAreOfferedAgain() {
        val e = editor(listOf(Item("a", ItemKind.Sticky, 0f, 0f, 100f, 100f), Item("b", ItemKind.Box, 300f, 0f, 100f, 100f)))
        e.select("a")
        e.setMainColor(0xFF12AB34)
        e.select("b")
        e.restyle { it.copy(strokeArgb = 0xFF00FF00) }
        assertEquals(listOf(0xFF00FF00, 0xFF12AB34), e.colorsInUse())
    }

    @Test fun addedPhotosSitSideBySideAsOneStep() {
        val e = editor(listOf(Item("old", ItemKind.Sticky, 500f, 500f, 100f, 100f)))
        val added = e.addPhotos(listOf(NewPhoto("a.jpg", 1080, 2400), NewPhoto("b.jpg", 2000, 1000)))
        assertEquals(2, added.size)
        val (a, b) = added
        assertEquals(Defaults.PHOTO_SIZE, a.h, 0.01f)
        assertEquals(1080f / 2400f, a.w / a.h, 0.001f)
        assertEquals(Defaults.PHOTO_SIZE, b.w, 0.01f)
        assertTrue(a.x < b.x)
        assertEquals(b.id, e.selectedId)
        // The pair is centered where you're looking.
        val l = a.x - a.w / 2
        val r = b.x + b.w / 2
        assertEquals(0f, (l + r) / 2, 0.01f)
        e.undo()
        assertEquals(listOf("old"), e.items.map { it.id })
    }

    @Test fun manyPhotosMakeAGrid() {
        val e = editor()
        val added = e.addPhotos((1..9).map { NewPhoto("$it.jpg", 100, 100) })
        assertEquals(3, added.map { it.y }.distinct().size)
        assertEquals(3, added.map { it.x }.distinct().size)
    }

    @Test fun tappingAPhotoAgainDoesNotStartTyping() {
        val e = editor()
        val p = e.addPhotos(listOf(NewPhoto("a.jpg", 100, 100))).single()
        e.tap(e.sx(p.x), e.sy(p.y))
        e.tap(e.sx(p.x), e.sy(p.y))
        assertNull(e.editingId)
        assertEquals(p.id, e.selectedId)
    }

    @Test fun cropKeepsOnlyOnDoneAsOneStep() {
        val e = editor()
        val p = e.addPhotos(listOf(NewPhoto("a.jpg", 200, 100))).single()
        e.startCrop()
        assertEquals(p.id, e.croppingId)
        assertNull(e.handles())
        // Drag the right edge to the middle.
        val right = e.cropHandles().first { it.second == (1 to 0) }.first
        e.dragStart(right.first, right.second)
        e.dragTo(e.sx(p.x), e.sy(p.y), 0f, 0f)
        e.dragEnd()
        assertEquals(0.5f, e.cropDraft.r, 0.01f)
        assertEquals(p, e.items.single()) // nothing changes yet
        e.finishCrop()
        val cropped = e.items.single()
        assertEquals(Crop(0f, 0f, 0.5f, 1f), cropped.crop)
        assertEquals(p.w / 2, cropped.w, 0.01f)
        assertEquals(p.x - p.w / 4, cropped.x, 0.01f)
        e.undo()
        assertEquals(p, e.items.single())
    }

    @Test fun cancelAndBackLeaveThePhotoAlone() {
        val e = editor()
        val p = e.addPhotos(listOf(NewPhoto("a.jpg", 200, 100))).single()
        e.startCrop()
        e.resetCrop()
        val corner = e.cropHandles().first { it.second == (-1 to -1) }.first
        e.dragStart(corner.first, corner.second)
        e.dragTo(e.sx(p.x), e.sy(p.y), 0f, 0f)
        e.dragEnd()
        assertTrue(e.back())
        assertNull(e.croppingId)
        assertEquals(p, e.items.single())
        assertEquals(p.id, e.selectedId)
    }

    @Test fun draggingInsideTheCropMovesItButNotPastTheEdge() {
        val e = editor()
        val p = e.addPhotos(listOf(NewPhoto("a.jpg", 200, 100))).single()
        e.startCrop()
        val right = e.cropHandles().first { it.second == (1 to 0) }.first
        e.dragStart(right.first, right.second)
        e.dragTo(e.sx(p.x), e.sy(p.y), 0f, 0f)
        e.dragEnd()
        // Slide the kept left half far to the right: it stops at the picture's edge.
        val startX = e.sx(p.x - p.w / 4)
        e.dragStart(startX, e.sy(p.y))
        e.dragTo(startX + 5000f, e.sy(p.y), 5000f, 0f)
        e.dragEnd()
        assertEquals(0.5f, e.cropDraft.l, 0.01f)
        assertEquals(1f, e.cropDraft.r, 0.01f)
        e.cancelCrop()
    }

    @Test fun croppingAPhotoOffScreenBringsItIntoView() {
        val far = Item("p", ItemKind.Photo, 3000f, 3000f, 400f, 300f, src = "a.jpg")
        val e = editor(listOf(far))
        e.select("p")
        e.startCrop()
        assertEquals(3000f, e.camera.value.centerX, 0.01f)
        assertTrue(e.sy(far.y - 150f) > 0f && e.sy(far.y + 150f) < 2000f)
        assertEquals(1f, e.camera.value.zoom, 0.001f)
    }

    // ---- the note tap and the pencil

    @Test fun aNewNoteTakesTheColorTheLastNoteWasGiven() {
        val e = editor()
        e.placeInView(ItemKind.Sticky)
        e.finishEditing()
        e.restyle { it.withMainColor(Palette.argb[Palette.BLUE]) }
        e.select(null)
        val next = e.placeInView(ItemKind.Sticky)
        assertEquals(Palette.argb[Palette.BLUE], next.fillColor)
        assertEquals(next.w, next.h, 0.01f)
    }

    @Test fun aNoteSwitchesBetweenSquareAndWide() {
        val e = editor()
        val s = e.placeInView(ItemKind.Sticky)
        e.finishEditing()
        e.select(s.id)
        e.makeNotesWide(true)
        val wide = e.items.single()
        assertTrue(wide.isWideNote)
        assertEquals(s.w * s.h, wide.w * wide.h, 1f)
        e.makeNotesWide(false)
        assertFalse(e.items.single().isWideNote)
    }

    @Test fun eachPencilStrokeIsItsOwnItemAndThePencilStaysOut() {
        val e = editor()
        e.startDrawing()
        e.dragStart(e.sx(0f), e.sy(0f))
        for (i in 1..20) e.dragTo(e.sx(i * 5f), e.sy(i * 2f), 10f, 4f)
        e.dragEnd()
        e.dragStart(e.sx(0f), e.sy(200f))
        e.dragTo(e.sx(80f), e.sy(200f), 160f, 0f)
        e.dragEnd()
        assertEquals(2, e.items.size)
        assertTrue(e.items.all { it.kind == ItemKind.Draw })
        assertTrue(e.drawing)
        assertTrue(e.selectedIds.isEmpty())
        // The stroke runs through where the finger went.
        val first = e.items[0]
        assertTrue(first.contains(50f, 20f))
        assertFalse(first.contains(50f, 120f))
        // One undo takes one stroke.
        e.undo()
        assertEquals(1, e.items.size)
    }

    @Test fun thePencilsColorAndThicknessGoOnNewStrokes() {
        val e = editor()
        e.startDrawing()
        e.restyle { it.withMainColor(Palette.argb[Palette.RED]) }
        e.restyle { it.copy(strokeWidth = 8f) }
        e.dragStart(e.sx(0f), e.sy(0f))
        e.dragTo(e.sx(60f), e.sy(0f), 120f, 0f)
        e.dragEnd()
        val stroke = e.items.single()
        assertEquals(Palette.argb[Palette.RED], stroke.strokeColor)
        assertEquals(8f, stroke.borderWidth, 0.01f)
    }

    @Test fun theEraserRubsOutStrokesOnly() {
        val note = Item(id = "s", kind = ItemKind.Sticky, x = 0f, y = 300f, w = 100f, h = 100f)
        val e = editor(listOf(note))
        e.startDrawing()
        e.dragStart(e.sx(-50f), e.sy(0f))
        e.dragTo(e.sx(50f), e.sy(0f), 200f, 0f)
        e.dragEnd()
        assertEquals(2, e.items.size)
        e.erasing = true
        e.dragStart(e.sx(0f), e.sy(-60f))
        e.dragTo(e.sx(0f), e.sy(360f), 0f, 840f)
        e.dragEnd()
        assertEquals(listOf("s"), e.items.map { it.id })
    }

    @Test fun backPutsThePencilAway() {
        val e = editor()
        e.startDrawing()
        e.erasing = true
        assertTrue(e.back())
        assertFalse(e.drawing)
        assertFalse(e.erasing)
    }

    @Test fun aPickedStrokeMovesAndRecolors() {
        val e = editor()
        e.startDrawing()
        e.dragStart(e.sx(-100f), e.sy(0f))
        e.dragTo(e.sx(100f), e.sy(0f), 400f, 0f)
        e.dragEnd()
        e.stopDrawing()
        e.tap(e.sx(0f), e.sy(0f))
        val id = e.items.single().id
        assertEquals(id, e.selectedId)
        e.restyle { it.withMainColor(Palette.argb[Palette.PURPLE]) }
        assertEquals(Palette.argb[Palette.PURPLE], e.items.single().strokeColor)
        e.dragStart(e.sx(0f), e.sy(0f))
        e.dragTo(e.sx(0f), e.sy(100f), 0f, 200f)
        e.dragEnd()
        assertTrue(e.items.single().contains(50f, 100f))
    }

    @Test fun newItemsStartInTheColorsFromSettings() {
        val e = editor()
        e.newColors = com.emilioeh.cudo.data.NewColors(
            note = Palette.argb[Palette.BLUE],
            shape = Palette.argb[Palette.PURPLE],
            text = Palette.argb[Palette.RED],
            line = Palette.argb[Palette.BLUE],
            pen = Palette.argb[Palette.RED],
        )
        val note = e.placeInView(ItemKind.Sticky)
        e.finishEditing()
        assertEquals(Palette.argb[Palette.BLUE], note.fillColor)
        assertEquals(Palette.argb[Palette.PURPLE], e.place(ItemKind.Box, 500f, 500f).mainColor)
        assertEquals(Palette.argb[Palette.BLUE], e.place(ItemKind.Line, 900f, 900f).strokeColor)
        val text = e.place(ItemKind.Text, -500f, -500f)
        assertEquals(Palette.argb[Palette.RED], text.inkColor)
        e.finishEditing()
        e.startDrawing()
        assertEquals(Palette.argb[Palette.RED], e.pen.strokeColor)
    }

    @Test fun alignMovesAGroupAsOnePiece() {
        val big = Item("big", ItemKind.Box, 0f, 0f, 400f, 400f, filled = true)
        val a = Item("a", ItemKind.Box, 50f, -50f, 20f, 20f, group = "g")
        val b = Item("b", ItemKind.Box, 100f, 50f, 20f, 20f, group = "g")
        val e = editor(listOf(big, a, b))
        e.pickAll(listOf("big", "a", "b"))
        e.align(com.emilioeh.cudo.edit.Align.Left)
        val na = e.items.first { it.id == "a" }
        val nb = e.items.first { it.id == "b" }
        // The group's left edge meets the big box's; inside the group the items keep their places.
        assertEquals(-200f, na.x - na.w / 2, 0.01f)
        assertEquals(50f, nb.x - na.x, 0.01f)
    }

    @Test fun panOnlyMovesTheBoardAndPicksNothing() {
        val note = Item("s", ItemKind.Sticky, 0f, 0f, 100f, 100f)
        val e = editor(listOf(note))
        e.switchPan(true)
        e.tap(e.sx(0f), e.sy(0f))
        assertNull(e.selectedId)
        val before = e.camera.value
        e.dragStart(e.sx(0f), e.sy(0f))
        e.dragTo(e.sx(50f), e.sy(0f), 100f, 0f)
        e.dragEnd()
        assertEquals(0f, e.items.single().x, 0.01f)
        assertNotEquals(before, e.camera.value)
    }
}
