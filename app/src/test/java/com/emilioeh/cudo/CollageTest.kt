package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.NewPhoto
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Collage
import com.emilioeh.cudo.model.CollageCell
import com.emilioeh.cudo.model.CollageLayout
import com.emilioeh.cudo.model.CollageMath
import com.emilioeh.cudo.model.CollageShape
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollageTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item>) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
        }

    private fun photo(id: String, x: Float, y: Float) = Item(id, ItemKind.Photo, x, y, 100f, 100f, src = "$id.png")

    @Test fun everyLayoutCoversTheWholeSquareWithoutOverlaps() {
        for (layout in CollageLayout.entries) {
            val area = layout.cells.sumOf { ((it[2] - it[0]) * (it[3] - it[1])).toDouble() }
            assertEquals(layout.name, 1.0, area, 0.0001)
            for (c in layout.cells) assertTrue(layout.name, c[0] >= 0f && c[1] >= 0f && c[2] <= 1f && c[3] <= 1f && c[2] > c[0] && c[3] > c[1])
        }
    }

    @Test fun theStartingLayoutFitsThePhotos() {
        assertEquals(2, CollageLayout.forCount(2).count)
        assertEquals(3, CollageLayout.forCount(3).count)
        assertEquals(4, CollageLayout.forCount(4).count)
        assertEquals(6, CollageLayout.forCount(6).count)
        assertEquals(6, CollageLayout.forCount(9).count)
    }

    @Test fun gapsAreEvenAtTheEdgesAndBetweenPhotos() {
        // 1000 wide, 2% gap = 20 at the edges and 20 between.
        val cells = CollageMath.cells(CollageLayout.TwoSide, 1000f, 1000f, 0.02f)
        assertEquals(20f, cells[0][0], 0.01f)
        assertEquals(20f, cells[0][1], 0.01f)
        assertEquals(490f, cells[0][2], 0.01f)
        assertEquals(510f, cells[1][0], 0.01f)
        assertEquals(980f, cells[1][2], 0.01f)
        assertEquals(cells[0][2] - cells[0][0], cells[1][2] - cells[1][0], 0.01f)
    }

    @Test fun shapesKeepTheirProportions() {
        val (w, h) = CollageMath.size(CollageShape.Portrait, 1000f)
        assertEquals(800f, w, 0.01f)
        assertEquals(1000f, h, 0.01f)
        val (lw, lh) = CollageMath.size(CollageShape.Landscape, 1500f)
        assertEquals(1500f, lw, 0.01f)
        assertEquals(1000f, lh, 0.01f)
    }

    @Test fun aPhotoFillsItsCellAndShowsItsMiddle() {
        // A wide photo in a square cell: the middle square shows.
        val part = CollageMath.source(CollageCell("a"), 2000f, 1000f, 500f, 500f)
        assertEquals(0.25f, part[0], 0.0001f)
        assertEquals(0f, part[1], 0.0001f)
        assertEquals(0.75f, part[2], 0.0001f)
        assertEquals(1f, part[3], 0.0001f)
    }

    @Test fun panningSlidesToTheEdgesAndNoFurther() {
        val left = CollageMath.source(CollageCell("a", panX = -1f), 2000f, 1000f, 500f, 500f)
        assertEquals(0f, left[0], 0.0001f)
        val right = CollageMath.source(CollageCell("a", panX = 5f), 2000f, 1000f, 500f, 500f)
        assertEquals(1f, right[2], 0.0001f)
    }

    @Test fun zoomingShowsLessOfThePhoto() {
        val part = CollageMath.source(CollageCell("a", zoom = 2f), 1000f, 1000f, 500f, 500f)
        assertEquals(0.25f, part[0], 0.0001f)
        assertEquals(0.75f, part[2], 0.0001f)
    }

    @Test fun draggingMovesThePhotoWithTheFinger() {
        // A wide photo in a square cell has 500 spare across. Dragging right by 125 shows more of its left.
        val cell = CollageMath.moved(CollageCell("a"), 2000f, 1000f, 500f, 500f, dx = 125f, dy = 0f, zoomBy = 1f)
        assertEquals(-0.5f, cell.panX, 0.0001f)
        assertEquals(0f, cell.panY, 0.0001f)
        // No room to slide up or down.
        val still = CollageMath.moved(CollageCell("a"), 2000f, 1000f, 500f, 500f, dx = 0f, dy = 300f, zoomBy = 1f)
        assertEquals(0f, still.panY, 0.0001f)
        // Can't zoom out past filling the cell, or in past the most.
        assertEquals(1f, CollageMath.moved(CollageCell("a"), 100f, 100f, 50f, 50f, 0f, 0f, 0.3f).zoom, 0.0001f)
        assertEquals(Collage.MAX_ZOOM, CollageMath.moved(CollageCell("a"), 100f, 100f, 50f, 50f, 0f, 0f, 50f).zoom, 0.0001f)
    }

    @Test fun tappingFindsTheCellNotTheGap() {
        assertEquals(0, CollageMath.cellAt(CollageLayout.TwoSide, 1000f, 1000f, 0.02f, 100f, 500f))
        assertEquals(1, CollageMath.cellAt(CollageLayout.TwoSide, 1000f, 1000f, 0.02f, 900f, 500f))
        assertNull(CollageMath.cellAt(CollageLayout.TwoSide, 1000f, 1000f, 0.02f, 500f, 500f))
    }

    @Test fun extraPhotosWaitOutsideTheLayout() {
        val c = Collage.of(listOf("a", "b", "c")).copy(layout = CollageLayout.TwoSide.name)
        assertEquals(listOf("a", "b"), c.shown.map { it.src })
    }

    @Test fun aCollageIsSavedWithTheBoard() {
        val item = Item("c", ItemKind.Photo, 0f, 0f, 100f, 100f, src = "c.jpg",
            collage = Collage.of(listOf("a", "b")).copy(gap = 0.04f, background = 0xFF000000))
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val back = json.decodeFromString(Item.serializer(), json.encodeToString(Item.serializer(), item))
        assertEquals(item, back)
        assertTrue(back.isCollage)
        // Boards saved before collages still open.
        val old = json.decodeFromString(Item.serializer(), json.encodeToString(Item.serializer(), item.copy(collage = null)).replace(",\"collage\":null", ""))
        assertFalse(old.isCollage)
    }

    @Test fun pickedPhotosBecomeOneCollageWhereTheFirstWas() {
        val e = editor(listOf(photo("b", 300f, 0f), photo("a", 0f, 0f), photo("c", 0f, 300f)))
        e.pickAll(listOf("a", "b", "c"))
        assertTrue(e.canCollagePicked)
        e.collagePicked()
        val ask = e.collageAsk
        assertNotNull(ask)
        ask!!
        // Reading order: the top row left to right, then the next row.
        assertEquals(listOf("a.png", "b.png", "c.png"), ask.collage.cells.map { it.src })
        assertEquals(3, ask.collage.layoutKind.count)
        val made = e.finishCollage(NewPhoto("col.jpg", 1600, 1600), ask, ask.collage)!!
        assertEquals(1, e.items.size)
        assertEquals("col.jpg", made.src)
        assertEquals(made.w, made.h, 0.01f)
        // Its top left sits where the first photo's did.
        assertEquals(-50f, made.x - made.w / 2, 0.01f)
        assertEquals(-50f, made.y - made.h / 2, 0.01f)
        e.undo()
        assertEquals(3, e.items.size)
    }

    @Test fun changingACollageKeepsItsPlaceAndWidth() {
        val start = Item("c", ItemKind.Photo, 0f, 0f, 300f, 300f, src = "c.jpg", collage = Collage.of(listOf("a", "b")))
        val e = editor(listOf(start))
        e.select("c")
        e.editCollage()
        val ask = e.collageAsk!!
        assertEquals("c", ask.editing)
        val tall = ask.collage.copy(shape = CollageShape.Portrait)
        val changed = e.finishCollage(NewPhoto("c2.jpg", 1280, 1600), ask, tall)!!
        assertEquals(300f, changed.w, 0.01f)
        assertEquals(375f, changed.h, 0.01f)
        assertEquals(-150f, changed.y - changed.h / 2, 0.01f)
        assertEquals(CollageShape.Portrait, changed.collage?.shape)
    }

    @Test fun lockedOrSinglePhotosDontOfferACollage() {
        val e = editor(listOf(photo("a", 0f, 0f), photo("b", 200f, 0f).copy(locked = true)))
        e.pickAll(listOf("a", "b"))
        assertFalse(e.canCollagePicked)
        e.pickAll(listOf("a"))
        assertFalse(e.canCollagePicked)
    }
}
