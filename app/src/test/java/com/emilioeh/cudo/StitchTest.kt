package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.NewPhoto
import com.emilioeh.cudo.edit.StitchAsk
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Crop
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.StitchMath
import com.emilioeh.cudo.model.StitchPart
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StitchTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item>) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
        }

    private fun photo(id: String, x: Float, y: Float, crop: Crop = Crop.FULL) =
        Item(id, ItemKind.Photo, x, y, 100f, 200f, src = "$id.png", crop = crop)

    @Test fun trimsAlwaysKeepSomeOfThePicture() {
        val p = StitchPart("a.png")
        assertEquals(0.95f, p.withStart(2f).start, 0.0001f)
        assertEquals(0f, p.withStart(-1f).start, 0.0001f)
        assertEquals(0.05f, p.withEnd(-3f).end, 0.0001f)
        val trimmed = p.withStart(0.3f).withEnd(0.32f)
        assertEquals(0.35f, trimmed.end, 0.0001f)
        assertEquals(0.05f, trimmed.kept, 0.0001f)
        assertEquals(StitchPart("a.png"), trimmed.untrimmed())
    }

    @Test fun partsAreMadeAsWideAsTheWidestAndStackedByWhatsKept() {
        val parts = listOf(StitchPart("a", 0f, 1f), StitchPart("b", 0.25f, 0.75f))
        val sizes = listOf(1080 to 2400, 540 to 1200)
        assertEquals(1080, StitchMath.side(parts, sizes, Long.MAX_VALUE))
        assertEquals(listOf(2400, 1200), StitchMath.lengths(parts, sizes, 1080))
    }

    @Test fun acrossPartsAreMadeAsTallAsTheTallestAndPlacedSideBySide() {
        val parts = listOf(StitchPart("a", 0f, 1f), StitchPart("b", 0.25f, 0.75f))
        val sizes = listOf(1080 to 2400, 540 to 1200)
        assertEquals(2400, StitchMath.side(parts, sizes, Long.MAX_VALUE, across = true))
        assertEquals(listOf(1080, 540), StitchMath.lengths(parts, sizes, 2400, across = true))
    }

    @Test fun aStitchTooBigIsMadeNarrower() {
        val parts = List(10) { StitchPart("s$it") }
        val sizes = List(10) { 1080 to 2400 }
        val width = StitchMath.side(parts, sizes, 10_000_000L)
        assertTrue(width < 1080)
        assertTrue(StitchMath.lengths(parts, sizes, width).sum().toLong() * width <= 10_000_000L)
        val tall = StitchMath.side(parts, sizes, 10_000_000L, across = true)
        assertTrue(tall < 2400)
        assertTrue(StitchMath.lengths(parts, sizes, tall, across = true).sum().toLong() * tall <= 10_000_000L)
    }

    @Test fun aCropAcrossTheStitchNarrowsThatScreenshotBeforeItsScaled() {
        // Down: the second screenshot keeps half its width, so it's scaled up to fill the width.
        val parts = listOf(StitchPart("a"), StitchPart("b", crossStart = 0.25f, crossEnd = 0.75f))
        val sizes = listOf(1000 to 2000, 1000 to 2000)
        assertEquals(1000, StitchMath.side(parts, sizes, Long.MAX_VALUE))
        assertEquals(listOf(2000, 4000), StitchMath.lengths(parts, sizes, 1000))
    }

    @Test fun aBoxIsTheTrimsSeenAsLeftTopRightBottom() {
        val down = StitchPart("a").withBox(false, 0.1f, 0.2f, 0.9f, 0.8f)
        assertEquals(0.2f, down.start, 0.0001f)
        assertEquals(0.8f, down.end, 0.0001f)
        assertEquals(0.1f, down.crossStart, 0.0001f)
        assertEquals(listOf(0.1f, 0.2f, 0.9f, 0.8f), down.box(false))
        val side = StitchPart("a").withBox(true, 0.1f, 0.2f, 0.9f, 0.8f)
        assertEquals(0.1f, side.start, 0.0001f)
        assertEquals(0.2f, side.crossStart, 0.0001f)
        assertEquals(listOf(0.1f, 0.2f, 0.9f, 0.8f), side.box(true))
        assertEquals(StitchPart("a"), side.untrimmed())
        assertEquals(1f, side.turnedOnce().crossEnd, 0.0001f)
    }

    @Test fun pickedPhotosStitchTopToBottomKeepingTheirCrops() {
        val e = editor(listOf(photo("low", 0f, 400f), photo("high", 50f, 0f, Crop(t = 0.1f, b = 0.9f))))
        e.pickAll(listOf("low", "high"))
        assertTrue(e.canStitchPicked)
        e.stitchPicked()
        val ask = e.stitchAsk!!
        assertEquals(listOf("high.png", "low.png"), ask.parts.map { it.src })
        assertEquals(0.1f, ask.parts[0].start, 0.0001f)
        assertEquals(0.9f, ask.parts[0].end, 0.0001f)
        assertEquals(listOf("high", "low"), ask.replacing)
        assertFalse(ask.across)
    }

    @Test fun photosPickedSideBySideStillStartStackedSoThePersonChooses() {
        val e = editor(listOf(photo("right", 300f, 10f), photo("left", 0f, 0f)))
        e.pickAll(listOf("right", "left"))
        e.stitchPicked()
        val ask = e.stitchAsk!!
        assertFalse(ask.across)
        assertEquals(listOf("left.png", "right.png"), ask.parts.map { it.src })
    }

    @Test fun aPhotoTurnedOnTheBoardIsStitchedFacingTheSameWay() {
        val e = editor(listOf(photo("a", 0f, 0f).copy(rotation = 88f), photo("b", 0f, 400f).copy(rotation = -90f), photo("c", 0f, 800f)))
        e.pickAll(listOf("a", "b", "c"))
        e.stitchPicked()
        assertEquals(listOf(1, 3, 0), e.stitchAsk!!.parts.map { it.turns })
    }

    @Test fun turningAScreenshotSwapsItsSidesAndClearsItsTrims() {
        val p = StitchPart("a.png", 0.2f, 0.8f)
        val once = p.turnedOnce()
        assertEquals(1, once.turns)
        assertEquals(0f, once.start, 0.0001f)
        assertEquals(1f, once.end, 0.0001f)
        assertEquals(2400 to 1080, once.facing(1080, 2400))
        assertEquals(1080 to 2400, once.turnedOnce().facing(1080, 2400))
        assertEquals(0, once.turnedOnce().turnedOnce().turnedOnce().turns)
    }

    @Test fun aStitchAcrossFromTheBoardKeepsTheFirstPhotosHeightAndLeftEdge() {
        val e = editor(listOf(photo("a", 0f, 0f), photo("b", 150f, 0f)))
        e.pickAll(listOf("a", "b"))
        e.stitchPicked()
        val ask = e.stitchAsk!!
        val made = e.finishStitch(NewPhoto("wide.png", 2000, 1000), ask, ask.parts, across = true)!!
        assertTrue(made.stitchAcross)
        assertEquals(200f, made.h, 0.01f)
        assertEquals(400f, made.w, 0.01f)
        assertEquals(-50f, made.x - made.w / 2, 0.01f)
        assertEquals(0f, made.y, 0.01f)
    }

    @Test fun aNewStitchAcrossUsesTheDefaultHeight() {
        val e = editor(emptyList())
        e.stitchFromPhone()
        val made = e.finishStitch(NewPhoto("j.png", 4000, 1000), e.stitchAsk!!, listOf(StitchPart("a.png"), StitchPart("b.png")), across = true)!!
        assertEquals(Defaults.STITCH_HEIGHT, made.h, 0.01f)
        assertEquals(Defaults.STITCH_HEIGHT * 4f, made.w, 0.01f)
        assertTrue(made.stitchAcross)
    }

    @Test fun editingAStitchAcrossKeepsItsLeftEdgeAndHeight() {
        val parts = listOf(StitchPart("a.png"), StitchPart("b.png"))
        val stitched = Item("st", ItemKind.Photo, 100f, 0f, 400f, 200f, src = "old.png", stitch = parts, stitchAcross = true)
        val e = editor(listOf(stitched))
        e.select("st")
        e.editStitch()
        val ask = e.stitchAsk!!
        assertTrue(ask.across)
        val changed = e.finishStitch(NewPhoto("new.png", 900, 300), ask, listOf(parts[0].withEnd(0.5f), parts[1]))!!
        assertEquals(200f, changed.h, 0.01f)
        assertEquals(600f, changed.w, 0.01f)
        assertEquals(-100f, changed.x - changed.w / 2, 0.01f)
        assertTrue(changed.stitchAcross)
    }

    @Test fun photosInARowReadAcrossAndPhotosInAColumnReadDown() {
        assertTrue(StitchMath.looksAcross(listOf(photo("a", 0f, 0f), photo("b", 120f, 20f))))
        assertFalse(StitchMath.looksAcross(listOf(photo("a", 0f, 0f), photo("b", 20f, 250f))))
        assertFalse(StitchMath.looksAcross(listOf(photo("a", 0f, 0f))))
    }

    @Test fun onlyTwoOrMoreUnlockedPhotosCanBeStitched() {
        val e = editor(listOf(photo("a", 0f, 0f), photo("b", 0f, 300f).copy(locked = true), Item("s", ItemKind.Sticky, 0f, 600f, 100f, 100f)))
        e.pickAll(listOf("a", "b"))
        assertFalse(e.canStitchPicked)
        e.pickAll(listOf("a", "s"))
        assertFalse(e.canStitchPicked)
        e.stitchPicked()
        assertNull(e.stitchAsk)
    }

    @Test fun stitchingFromTheBoardReplacesThePhotosInOneUndo() {
        val before = listOf(Item("n", ItemKind.Sticky, 300f, 0f, 100f, 100f), photo("a", 0f, 0f), photo("b", 0f, 250f))
        val e = editor(before)
        e.pickAll(listOf("a", "b"))
        e.stitchPicked()
        val ask = e.stitchAsk!!
        val made = e.finishStitch(NewPhoto("joined.png", 500, 2000), ask, ask.parts)!!
        assertEquals(listOf("n", made.id), e.items.map { it.id })
        // Where the first photo was: same width and top edge.
        assertEquals(100f, made.w, 0.01f)
        assertEquals(400f, made.h, 0.01f)
        assertEquals(-100f, made.y - made.h / 2, 0.01f)
        assertTrue(made.isStitch)
        assertEquals(listOf(made.id), e.picked.map { it.id })
        e.undo()
        assertEquals(before, e.items)
    }

    @Test fun aNewStitchGoesInTheMiddleOfTheView() {
        val e = editor(emptyList())
        e.stitchFromPhone()
        assertTrue(e.stitchAsk!!.fromPhone)
        val parts = listOf(StitchPart("a.png"), StitchPart("b.png"))
        val made = e.finishStitch(NewPhoto("j.png", 1080, 4000), e.stitchAsk!!, parts)!!
        assertEquals(Defaults.STITCH_WIDTH, made.w, 0.01f)
        assertEquals(0f, made.x, 0.01f)
        assertEquals(parts, made.stitch)
        assertEquals(1, e.items.size)
    }

    @Test fun editingAStitchKeepsItsPlaceAndWidth() {
        val parts = listOf(StitchPart("a.png"), StitchPart("b.png"))
        val stitched = Item("st", ItemKind.Photo, 10f, 200f, 150f, 600f, src = "old.png", stitch = parts)
        val e = editor(listOf(stitched))
        e.select("st")
        e.editStitch()
        val ask = e.stitchAsk!!
        assertEquals("st", ask.editing)
        assertEquals(parts, ask.parts)
        val fewer = listOf(parts[0].withEnd(0.5f), parts[1])
        val changed = e.finishStitch(NewPhoto("new.png", 300, 900), ask, fewer)!!
        assertEquals("new.png", changed.src)
        assertEquals(150f, changed.w, 0.01f)
        assertEquals(450f, changed.h, 0.01f)
        assertEquals(-100f, changed.y - changed.h / 2, 0.01f)
        assertEquals(fewer, e.items.single().stitch)
        e.undo()
        assertEquals(listOf(stitched), e.items)
    }

    @Test fun aStitchedPhotoBringsItsOwnScreenshotsWhenStitchedAgain() {
        val parts = listOf(StitchPart("a.png", 0.1f, 1f), StitchPart("b.png"))
        val e = editor(listOf(Item("st", ItemKind.Photo, 0f, 0f, 100f, 300f, src = "st.png", stitch = parts), photo("c", 0f, 400f)))
        e.pickAll(listOf("st", "c"))
        e.stitchPicked()
        assertEquals(listOf("a.png", "b.png", "c.png"), e.stitchAsk!!.parts.map { it.src })
    }

    @Test fun boardsSavedBeforeStitchingStillOpen() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val old = """{"id":"p","kind":"Photo","x":0,"y":0,"w":10,"h":10,"src":"a.png"}"""
        val item = json.decodeFromString(Item.serializer(), old)
        assertTrue(item.stitch.isEmpty())
        assertFalse(item.isStitch)
        val round = json.decodeFromString(Item.serializer(), json.encodeToString(Item.serializer(), item.copy(stitch = listOf(StitchPart("a.png", 0.2f)))))
        assertNotNull(round.stitch.singleOrNull())
        assertEquals(0.2f, round.stitch[0].start, 0.0001f)
        assertEquals(0, round.stitch[0].turns)
        assertFalse(item.stitchAcross)
    }

    @Test fun stitchAskDefaults() {
        val ask = StitchAsk(emptyList())
        assertFalse(ask.fromPhone)
        assertTrue(ask.replacing.isEmpty())
        assertNull(ask.editing)
        assertFalse(ask.across)
    }
}
