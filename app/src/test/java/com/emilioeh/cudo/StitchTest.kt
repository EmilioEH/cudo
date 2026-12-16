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
        assertEquals(0.95f, p.withTop(2f).top, 0.0001f)
        assertEquals(0f, p.withTop(-1f).top, 0.0001f)
        assertEquals(0.05f, p.withBottom(-3f).bottom, 0.0001f)
        val trimmed = p.withTop(0.3f).withBottom(0.32f)
        assertEquals(0.35f, trimmed.bottom, 0.0001f)
        assertEquals(0.05f, trimmed.kept, 0.0001f)
    }

    @Test fun partsAreMadeAsWideAsTheWidestAndStackedByWhatsKept() {
        val parts = listOf(StitchPart("a", 0f, 1f), StitchPart("b", 0.25f, 0.75f))
        val sizes = listOf(1080 to 2400, 540 to 1200)
        assertEquals(1080, StitchMath.width(parts, sizes, Long.MAX_VALUE))
        assertEquals(listOf(2400, 1200), StitchMath.heights(parts, sizes, 1080))
    }

    @Test fun aStitchTooBigIsMadeNarrower() {
        val parts = List(10) { StitchPart("s$it") }
        val sizes = List(10) { 1080 to 2400 }
        val width = StitchMath.width(parts, sizes, 10_000_000L)
        assertTrue(width < 1080)
        assertTrue(StitchMath.heights(parts, sizes, width).sum().toLong() * width <= 10_000_000L)
    }

    @Test fun pickedPhotosStitchTopToBottomKeepingTheirCrops() {
        val e = editor(listOf(photo("low", 0f, 400f), photo("high", 50f, 0f, Crop(t = 0.1f, b = 0.9f))))
        e.pickAll(listOf("low", "high"))
        assertTrue(e.canStitchPicked)
        e.stitchPicked()
        val ask = e.stitchAsk!!
        assertEquals(listOf("high.png", "low.png"), ask.parts.map { it.src })
        assertEquals(0.1f, ask.parts[0].top, 0.0001f)
        assertEquals(0.9f, ask.parts[0].bottom, 0.0001f)
        assertEquals(listOf("high", "low"), ask.replacing)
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
        val fewer = listOf(parts[0].withBottom(0.5f), parts[1])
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
        assertEquals(0.2f, round.stitch[0].top, 0.0001f)
    }

    @Test fun stitchAskDefaults() {
        val ask = StitchAsk(emptyList())
        assertFalse(ask.fromPhone)
        assertTrue(ask.replacing.isEmpty())
        assertNull(ask.editing)
    }
}
