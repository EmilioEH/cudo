package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.Align
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.exportBounds
import com.emilioeh.cudo.model.Device
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.routeLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FramesAndLinesTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private var now = 1_000L
    private fun editor(items: List<Item> = emptyList()) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }, clock = { now }).apply {
            viewport(1000f, 2000f, 2f)
        }

    private fun BoardEditor.drag(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        dragStart(screenX(fromX), screenY(fromY))
        dragTo(screenX((fromX + toX) / 2), screenY((fromY + toY) / 2), 0f, 0f)
        dragTo(screenX(toX), screenY(toY), 0f, 0f)
        dragEnd()
    }

    private fun note(id: String, x: Float, y: Float) = Item(id, ItemKind.Sticky, x, y, 100f, 100f)

    @Test fun aTapWithTheFrameToolAddsANamedFreeFormFrameAtTheBack() {
        val e = editor(listOf(note("a", 0f, 0f)))
        e.placing = ItemKind.Frame
        e.tap(e.screenX(0f), e.screenY(0f))
        val frame = e.items.first()
        assertEquals(ItemKind.Frame, frame.kind)
        assertEquals("Frame 1", frame.title)
        assertEquals(com.emilioeh.cudo.model.Defaults.FREE_FRAME_W, frame.w, 0.01f)
        assertEquals(com.emilioeh.cudo.model.Defaults.FREE_FRAME_H, frame.h, 0.01f)
        assertEquals(frame.id, e.selectedId)
        assertNull(e.placing)
        // The note in front of it is still what a tap in the middle reaches.
        e.tap(e.screenX(0f), e.screenY(0f))
        assertEquals("a", e.selectedId)
    }

    @Test fun aFrameIsPickedUpByItsNameOrEdgeAndCarriesWhatSitsOnIt() {
        val frame = Item("f", ItemKind.Frame, 0f, 0f, 400f, 600f, title = "Home")
        val e = editor(listOf(frame, note("a", 50f, 50f), note("far", 900f, 0f)))
        // Empty space inside the frame doesn't pick it.
        e.tap(e.screenX(-100f), e.screenY(200f))
        assertNull(e.selectedId)
        // Its name, just above the top left corner, does.
        e.drag(-190f, -310f, -90f, -210f)
        assertEquals("f", e.selectedId)
        assertEquals(100f, e.items.first { it.id == "f" }.x, 0.01f)
        assertEquals(150f, e.items.first { it.id == "a" }.x, 0.01f)
        assertEquals(150f, e.items.first { it.id == "a" }.y, 0.01f)
        assertEquals(900f, e.items.first { it.id == "far" }.x, 0.01f)
        e.undo()
        assertEquals(50f, e.items.first { it.id == "a" }.x, 0.01f)
    }

    @Test fun framesDontTurn() {
        val frame = Item("f", ItemKind.Frame, 0f, 0f, 400f, 600f)
        val e = editor(listOf(frame))
        e.select("f")
        assertNull(e.handles()!!.rotate)
        assertEquals(frame, frame.rotateToward(500f, 500f))
    }

    @Test fun anArrowDrawnFromOneNoteToAnotherStaysAttached() {
        val e = editor(listOf(note("a", 0f, 0f), note("b", 400f, 0f)))
        e.placing = ItemKind.Line
        e.drag(0f, 0f, 400f, 10f)
        val line = e.items.last()
        assertEquals(ItemKind.Line, line.kind)
        assertEquals("a", line.fromId)
        assertEquals("b", line.toId)
        assertTrue(line.endHead)
        assertFalse(line.startHead)
        // Ends sit just outside the notes' edges.
        assertEquals(50f + Defaults.ATTACH_GAP, line.lineStart().first, 0.5f)
        assertEquals(350f - Defaults.ATTACH_GAP, line.lineEnd().first, 0.5f)
        assertNull(e.placing)
        assertNull(e.attachHover)

        // Moving a note brings the arrow along.
        e.drag(400f, 0f, 400f, 300f)
        val moved = e.items.first { it.id == line.id }
        val (bx, by) = moved.lineEnd()
        assertTrue(by > 200f)
        assertTrue(bx > 300f)
        assertEquals("b", moved.toId)

        // Deleting a note lets go of it and leaves the arrow where it was.
        e.select("b")
        e.delete()
        val left = e.items.first { it.id == line.id }
        assertEquals("", left.toId)
        assertEquals("a", left.fromId)
        assertEquals(by, left.lineEnd().second, 0.5f)
    }

    @Test fun theLineToolMakesPlainLinesAndATapMakesAStandardOne() {
        val e = editor()
        e.placing = ItemKind.Line
        e.lineHeads = false
        e.tap(e.screenX(0f), e.screenY(0f))
        val line = e.items.single()
        assertFalse(line.endHead)
        assertEquals(Defaults.LINE_LENGTH, line.w, 0.01f)
        assertEquals(-80f, line.lineStart().first, 0.01f)
        assertEquals(80f, line.lineEnd().first, 0.01f)
    }

    @Test fun draggingALineEndOntoAnItemAttachesIt() {
        val line = Item("l", ItemKind.Line, 0f, 0f, 0f, 0f).withEnds(-300f, 0f, -100f, 0f)
        val e = editor(listOf(note("a", 300f, 0f), line))
        e.select("l")
        // Grab the end and drop it on the note.
        e.dragStart(e.screenX(-100f), e.screenY(0f))
        e.dragTo(e.screenX(290f), e.screenY(10f), 0f, 0f)
        assertEquals("a", e.attachHover)
        e.dragEnd()
        val after = e.items.first { it.id == "l" }
        assertEquals("a", after.toId)
        assertEquals(250f - Defaults.ATTACH_GAP, after.lineEnd().first, 1f)
        assertEquals(-300f, after.lineStart().first, 0.01f)
        assertEquals(2, e.handles()!!.corners.size)
    }

    @Test fun movingAnAttachedArrowByItselfLetsGoOfTheNotes() {
        val e = editor(listOf(note("a", 0f, 0f), note("b", 400f, 0f)))
        e.placing = ItemKind.Line
        e.drag(0f, 0f, 400f, 0f)
        val id = e.items.last().id
        e.drag(200f, 0f, 200f, 300f)
        val moved = e.items.first { it.id == id }
        assertEquals("", moved.fromId)
        assertEquals("", moved.toId)
        assertEquals(300f, moved.y, 0.5f)
    }

    @Test fun duplicatingAFrameCopiesWhatsOnItWithItsArrows() {
        val frame = Item("f", ItemKind.Frame, 0f, 0f, 600f, 600f)
        val e = editor(listOf(frame, note("a", -150f, 0f), note("b", 150f, 0f)))
        e.placing = ItemKind.Line
        e.drag(-150f, 0f, 150f, 0f)
        e.select("f")
        e.duplicate()
        assertEquals(1, e.selectedIds.size)
        assertEquals(8, e.items.size)
        val lines = e.items.filter { it.isLine }
        assertEquals(2, lines.size)
        val copy = lines.first { it.fromId != "a" }
        val copiedIds = e.items.map { it.id }.toSet()
        assertTrue(copy.fromId in copiedIds && copy.fromId != "a")
        assertTrue(copy.toId in copiedIds && copy.toId != "b")
    }

    @Test fun aligningFramesBringsWhatSitsOnThem() {
        val f1 = Item("f1", ItemKind.Frame, 0f, 0f, 200f, 400f)
        val f2 = Item("f2", ItemKind.Frame, 400f, 100f, 200f, 400f)
        val e = editor(listOf(f1, f2, note("on2", 400f, 100f)))
        e.pickAll(listOf("f1", "f2"))
        e.align(Align.Top)
        assertEquals(0f, e.items.first { it.id == "f2" }.y, 0.01f)
        assertEquals(0f, e.items.first { it.id == "on2" }.y, 0.01f)
    }

    @Test fun routeLinesAimsBothEndsAtEachOther() {
        val a = note("a", 0f, 0f)
        val b = note("b", 0f, 400f)
        val line = Item("l", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "a", toId = "b")
        val out = routeLines(listOf(a, b, line)).last()
        assertEquals(50f + Defaults.ATTACH_GAP, out.lineStart().second, 0.5f)
        assertEquals(350f - Defaults.ATTACH_GAP, out.lineEnd().second, 0.5f)
        assertEquals(0f, out.lineStart().first, 0.5f)
    }

    @Test fun theFrameToolMakesTheScreenSizePicked() {
        val e = editor()
        e.frameDevice = Device.IPhone
        e.placing = ItemKind.Frame
        e.tap(e.screenX(0f), e.screenY(0f))
        val frame = e.items.single()
        assertEquals(Device.IPhone.w, frame.w, 0.01f)
        assertEquals(Device.IPhone.h, frame.h, 0.01f)
    }

    @Test fun twoQuickTapsOnAFramesBottomRightCornerFitItToWhatSitsOnIt() {
        val frame = Item("f", ItemKind.Frame, 0f, 0f, 400f, 600f, title = "Home")
        val e = editor(listOf(frame, note("a", -50f, -100f), note("b", 60f, 100f)))
        val cx = e.screenX(200f)
        val cy = e.screenY(300f)
        e.tap(cx, cy)
        assertEquals(400f, e.items.first { it.id == "f" }.w, 0.01f)
        now += 250
        e.tap(cx, cy)
        val fitted = e.items.first { it.id == "f" }
        val pad = Defaults.FIT_PAD
        // The notes run from -100 to 110 across and -150 to 150 down.
        assertEquals(210f + 2 * pad, fitted.w, 0.01f)
        assertEquals(300f + 2 * pad, fitted.h, 0.01f)
        assertEquals(5f, fitted.x, 0.01f)
        assertEquals(0f, fitted.y, 0.01f)
        assertEquals("f", e.selectedId)
        e.undo()
        assertEquals(400f, e.items.first { it.id == "f" }.w, 0.01f)
    }

    @Test fun slowTapsOnTheCornerDontFitTheFrame() {
        val frame = Item("f", ItemKind.Frame, 0f, 0f, 400f, 600f)
        val e = editor(listOf(frame, note("a", 0f, 0f)))
        e.tap(e.screenX(200f), e.screenY(300f))
        now += 900
        e.tap(e.screenX(200f), e.screenY(300f))
        assertEquals(400f, e.items.first { it.id == "f" }.w, 0.01f)
    }

    @Test fun fittingAnEmptyFrameSaysWhyNothingChanged() {
        val e = editor(listOf(Item("f", ItemKind.Frame, 0f, 0f, 400f, 600f)))
        assertFalse(e.fitFrame("f"))
        assertTrue(e.note!!.startsWith("Nothing sits on this frame"))
        assertEquals(400f, e.items.single().w, 0.01f)
    }

    @Test fun curvedAndAngledLinesAttachAtTheFacingSides() {
        val items = listOf(
            note("a", 0f, 0f),
            note("b", 400f, 300f),
            Item("l", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "a", toId = "b", route = Route.Angled),
        )
        val line = routeLines(items).first { it.id == "l" }
        assertFalse(line.runsVertical())
        val (sx, sy) = line.lineStart()
        val (ex, ey) = line.lineEnd()
        // Out of the right side of a, into the left side of b, with the usual small gap.
        val gap = Defaults.ATTACH_GAP
        assertEquals(50f + gap, sx, 0.5f)
        assertEquals(0f, sy, 0.5f)
        assertEquals(350f - gap, ex, 0.5f)
        assertEquals(300f, ey, 0.5f)
        // Two square corners halfway across.
        val pts = line.linePoints()
        assertEquals(4, pts.size)
        assertEquals(200f, pts[1].first, 0.5f)
        assertEquals(0f, pts[1].second, 0.5f)
        assertEquals(200f, pts[2].first, 0.5f)
        assertEquals(300f, pts[2].second, 0.5f)
    }

    @Test fun anAngledLineIsPickedUpAlongItsCornersNotTheStraightCut() {
        val items = routeLines(listOf(
            note("a", 0f, 0f),
            note("b", 400f, 300f),
            Item("l", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "a", toId = "b", route = Route.Angled),
        ))
        val line = items.first { it.id == "l" }
        assertTrue(line.contains(200f, 150f, 6f))
        assertFalse(line.contains(120f, 90f, 6f))
    }

    @Test fun aCurvedLinePassesThroughTheMiddleAndBends() {
        val line = Item("l", ItemKind.Line, 200f, 150f, 500f, 0f, rotation = 36.8699f, route = Route.Curved)
        val pts = line.lineSamples()
        val mid = pts[pts.size / 2]
        assertEquals(200f, mid.first, 1f)
        assertEquals(150f, mid.second, 1f)
        // A quarter of the way along it sits off the straight cut.
        val q = pts[pts.size / 4]
        val straightY = q.first * 0.75f
        assertTrue(kotlin.math.abs(q.second - straightY) > 5f)
    }

    @Test fun typeAndDashChangeTheSelectedLineAndNewLinesFollowTheType() {
        val e = editor(listOf(note("a", 0f, 0f), note("b", 400f, 0f), Item("l", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "a", toId = "b")))
        e.select("l")
        e.setRoute(Route.Curved)
        e.setDash(Dash.Dotted)
        val line = e.items.first { it.id == "l" }
        assertEquals(Route.Curved, line.route)
        assertEquals(Dash.Dotted, line.dash)
        assertEquals(Route.Curved, e.lineRoute)
        e.placing = ItemKind.Line
        e.drag(0f, 0f, 400f, 0f)
        assertEquals(Route.Curved, e.items.last().route)
    }

    @Test fun aBorderCanBeDashed() {
        val e = editor(listOf(Item("x", ItemKind.Box, 0f, 0f, 100f, 100f)))
        e.select("x")
        e.setDash(Dash.Dashed)
        assertEquals(Dash.Dashed, e.items.single().dash)
        e.undo()
        assertEquals(Dash.Solid, e.items.single().dash)
    }

    @Test fun aBiggerFrameNameIsEasierToGrab() {
        val small = Item("f", ItemKind.Frame, 0f, 0f, 400f, 600f, title = "Home")
        val big = small.copy(titleSize = 48f)
        // 40 units above the top edge: past a small name, on a big one.
        assertFalse(small.contains(-180f, -340f, 0f))
        assertTrue(big.contains(-180f, -340f, 0f))
    }

    @Test fun theBoardExportTakesInEveryItemAndFrameNames() {
        val items = listOf(
            Item("f", ItemKind.Frame, 0f, 0f, 400f, 600f, title = "Home"),
            note("a", 500f, 0f),
        )
        val b = exportBounds(items, pad = 10f)!!
        assertEquals(-210f, b[0], 0.01f)
        assertEquals(560f, b[2], 0.01f)
        assertEquals(-300f - items[0].titleSpace() - 10f, b[1], 0.01f)
        assertEquals(310f, b[3], 0.01f)
    }

    @Test fun aFrameTakesAScreenSizeKeepingItsCorner() {
        val e = editor(listOf(Item("f", ItemKind.Frame, 200f, 150f, 400f, 300f)))
        e.select("f")
        e.setFrameSize(Device.IPhone)
        val f = e.items.single()
        assertEquals(Device.IPhone.w, f.w, 0.01f)
        assertEquals(0f, f.x - f.w / 2, 0.01f)
        assertEquals(0f, f.y - f.h / 2, 0.01f)
    }
}
