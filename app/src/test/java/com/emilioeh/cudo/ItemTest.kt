package com.emilioeh.cudo

import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Look
import com.emilioeh.cudo.model.History
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.emilioeh.cudo.model.Crop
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

    @Test fun resizingTextChangesOnlyItsWidth() {
        val text = Item("t", ItemKind.Text, 0f, 0f, 200f, 30f, fontSize = 24f)
        val r = text.resizeCorner(1, 1, 300f, 300f)
        assertEquals(400f, r.w, 0.01f)
        assertEquals(30f, r.h, 0.01f)
        assertEquals(24f, r.fontSize, 0.01f)
        // The left edge stays where it was.
        assertEquals(-100f, r.bounds()[0], 0.01f)
    }

    @Test fun textNeverGetsNarrowerThanOneLetter() {
        val text = Item("t", ItemKind.Text, 0f, 0f, 200f, 30f, fontSize = 40f)
        val r = text.resizeCorner(1, 1, -200f, 0f)
        assertEquals(40f, r.w, 0.01f)
        assertEquals(40f, r.fontSize, 0.01f)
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

    @Test fun olderItemsKeepTheirLook() {
        val sticky = Item("s", ItemKind.Sticky, 0f, 0f, 100f, 100f, color = Palette.RED)
        assertEquals(Palette.argb[Palette.RED], sticky.fillColor)
        assertEquals(Look.NONE, sticky.strokeColor)
        assertEquals(0xFFFFFFFF, sticky.inkColor)
        val yellow = sticky.copy(color = Palette.YELLOW)
        assertEquals(Palette.argb[Palette.BLACK], yellow.inkColor)
        val outline = Item("b", ItemKind.Box, 0f, 0f, 100f, 100f, color = Palette.BLUE)
        assertEquals(Look.NONE, outline.fillColor)
        assertEquals(Palette.argb[Palette.BLUE], outline.strokeColor)
        assertEquals(Defaults.BOX_STROKE, outline.borderWidth, 0f)
        val filled = outline.copy(filled = true)
        assertEquals(Palette.argb[Palette.BLUE], filled.fillColor)
        assertEquals(0f, filled.borderWidth, 0f)
    }

    @Test fun boxesSwitchBetweenOutlineAndFilled() {
        val outline = Item("b", ItemKind.Box, 0f, 0f, 100f, 100f, color = Palette.RED)
        val filled = outline.asFilled()
        assertEquals(Palette.argb[Palette.RED], filled.fillColor)
        assertEquals(Look.NONE, filled.strokeColor)
        val back = filled.withMainColor(0xFF123456).asOutline()
        assertEquals(Look.NONE, back.fillColor)
        assertEquals(0xFF123456, back.strokeColor)
        assertEquals(Defaults.BOX_STROKE, back.borderWidth, 0f)
        // Inside an outline box you reach what it highlights; a filled box takes the touch.
        assertFalse(back.contains(0f, 0f))
        assertTrue(filled.contains(0f, 0f))
    }

    @Test fun hexColors() {
        assertEquals(0xFF12AB34, Look.parseHex("#12ab34"))
        assertEquals(0xFF12AB34, Look.parseHex("12AB34"))
        assertNull(Look.parseHex("12AB3"))
        assertEquals("#12AB34", Look.hex(0xFF12AB34))
    }

    private val photo = Item("p", ItemKind.Photo, x = 0f, y = 0f, w = 400f, h = 200f, src = "p.jpg")

    @Test fun photosKeepTheirShapeWhenResized() {
        val r = photo.resizeCorner(1, 1, 400f, 400f)
        assertEquals(2f, r.w / r.h, 0.001f)
        // The top-left corner stays put.
        assertEquals(-200f, r.x - r.w / 2, 0.01f)
        assertEquals(-100f, r.y - r.h / 2, 0.01f)
        assertEquals(1000f, r.w, 0.01f)
    }

    @Test fun croppingKeepsTheKeptPartWhereItWas() {
        val left = photo.withCrop(Crop(0f, 0f, 0.5f, 1f))
        assertEquals(200f, left.w, 0.01f)
        assertEquals(200f, left.h, 0.01f)
        assertEquals(-100f, left.x, 0.01f)
        assertEquals(0f, left.y, 0.01f)
        // Cropping again works on the whole picture, not on what's left.
        val back = left.withCrop(Crop.FULL)
        assertEquals(400f, back.w, 0.01f)
        assertEquals(0f, back.x, 0.01f)
        val bottomRight = left.withCrop(Crop(0.5f, 0.5f, 1f, 1f))
        assertEquals(100f, bottomRight.x, 0.01f)
        assertEquals(50f, bottomRight.y, 0.01f)
        assertEquals(100f, bottomRight.h, 0.01f)
    }

    @Test fun croppingATurnedPhotoFollowsTheTurn() {
        val turned = photo.copy(rotation = 90f)
        val left = turned.withCrop(Crop(0f, 0f, 0.5f, 1f))
        // The picture's left half is now above the middle on the board.
        assertEquals(0f, left.x, 0.01f)
        assertEquals(-100f, left.y, 0.01f)
    }

    @Test fun photosAreTouchableAllOverAndTheirColorIsTheBorder() {
        assertTrue(photo.contains(0f, 0f))
        val red = photo.withMainColor(Palette.argb[Palette.RED])
        assertEquals(Palette.argb[Palette.RED], red.strokeColor)
        assertEquals(Defaults.BOX_STROKE, red.borderWidth, 0.01f)
        assertEquals(Look.NONE, photo.fillColor)
        assertEquals(0f, photo.borderWidth, 0.01f)
    }
}
