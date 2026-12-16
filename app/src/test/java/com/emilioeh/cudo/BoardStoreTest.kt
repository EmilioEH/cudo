package com.emilioeh.cudo

import com.emilioeh.cudo.data.BoardStore
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BoardStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private var time = 1_000L
    private var ids = 0
    private fun store(root: File = File(tmp.root, "boards")) =
        BoardStore(root, clock = { time }, newId = { "id${++ids}" })

    @Test fun newBoardsGetTheLowestFreeNumber() {
        val s = store()
        assertEquals("Board 1", s.create().name)
        val b2 = s.create()
        assertEquals("Board 2", b2.name)
        s.trash("id1")
        assertEquals("Board 1", s.create().name)
        assertEquals(2, s.list().size)
        assertNotEquals(s.load("id3")?.colorIndex, b2.colorIndex)
    }

    @Test fun boardsSurviveReopeningTheApp() {
        val root = File(tmp.root, "boards")
        val b = store(root).create()
        store(root).updateCamera(b.id, Camera(12f, 34f, 2.5f))
        val again = store(root).load(b.id)
        assertEquals(Camera(12f, 34f, 2.5f), again?.camera)
        assertEquals("Board 1", again?.name)
    }

    @Test fun movingAroundDoesNotCountAsAnEdit() {
        val s = store()
        val b = s.create()
        time = 5_000L
        s.updateCamera(b.id, Camera(1f, 2f, 3f))
        assertEquals(1_000L, s.load(b.id)?.updatedAt)
    }

    @Test fun listShowsMostRecentlyEditedFirst() {
        val s = store()
        s.create()
        time = 2_000L
        s.create()
        time = 3_000L
        s.rename("id1", "Kitchen ideas")
        assertEquals(listOf("Kitchen ideas", "Board 2"), s.list().map { it.name })
    }

    @Test fun renameCleansTheName() {
        val s = store()
        val b = s.create()
        assertEquals("Trip plan", s.rename(b.id, "  Trip   plan ")?.name)
        assertEquals("Trip plan", s.rename(b.id, "   ")?.name)
        assertEquals(BoardStore.MAX_NAME, s.rename(b.id, "x".repeat(200))?.name?.length)
        assertNull(s.rename("missing", "Nope"))
    }

    @Test fun duplicateCopiesTheBoardAndItsFiles() {
        val s = store()
        val b = s.create()
        s.updateCamera(b.id, Camera(5f, 6f, 1.5f))
        File(tmp.root, "boards/${b.id}/photo.png").writeText("pixels")
        time = 9_000L
        val copy = s.duplicate(b.id)
        assertNotNull(copy)
        assertEquals("Board 1 copy", copy!!.name)
        assertEquals(Camera(5f, 6f, 1.5f), copy.camera)
        assertEquals(9_000L, copy.createdAt)
        assertTrue(File(tmp.root, "boards/${copy.id}/photo.png").exists())
        assertEquals("Board 1 copy 2", s.duplicate(b.id)?.name)
        assertEquals(3, s.list().size)
    }

    @Test fun deleteCanBeUndone() {
        val s = store()
        val b = s.create()
        assertTrue(s.trash(b.id))
        assertTrue(s.list().isEmpty())
        assertTrue(s.restore(b.id))
        assertEquals(listOf("Board 1"), s.list().map { it.name })
        assertTrue(s.trash(b.id))
        s.purge(b.id)
        assertFalse(s.restore(b.id))
        assertTrue(s.list().isEmpty())
    }

    @Test fun savingADeletedBoardDoesNotBringItBack() {
        val s = store()
        val b = s.create()
        s.trash(b.id)
        s.save(b)
        s.updateCamera(b.id, Camera(1f, 1f, 1f))
        assertTrue(s.list().isEmpty())
    }

    @Test fun emptyTrashRemovesDeletedBoards() {
        val s = store()
        val b = s.create()
        s.trash(b.id)
        s.emptyTrash()
        assertFalse(s.restore(b.id))
    }

    @Test fun aDamagedBoardFileIsSkippedNotDeleted() {
        val s = store()
        s.create()
        val bad = File(tmp.root, "boards/broken")
        bad.mkdirs()
        File(bad, "board.json").writeText("{not json")
        assertEquals(listOf("Board 1"), s.list().map { it.name })
        assertTrue(File(bad, "board.json").exists())
    }

    @Test fun olderOrNewerFilesStillOpen() {
        val dir = File(tmp.root, "boards/old")
        dir.mkdirs()
        File(dir, "board.json").writeText(
            """{"id":"old","name":"Old one","createdAt":1,"updatedAt":2,"someFutureField":[1,2,3]}""",
        )
        val b = store().load("old")
        assertEquals("Old one", b?.name)
        assertEquals(Camera(), b?.camera)
    }

    @Test fun itemsAreSavedAndMarkTheBoardEdited() {
        val root = File(tmp.root, "boards")
        val b = store(root).create()
        time = 5_000L
        val items = listOf(Item("i1", ItemKind.Sticky, 1f, 2f, 180f, 180f, text = "Hi"))
        store(root).updateItems(b.id, items)
        val again = store(root).load(b.id)!!
        assertEquals(items, again.items)
        assertEquals(5_000L, again.updatedAt)
        store(root).updateCamera(b.id, Camera(1f, 1f, 2f))
        assertEquals(items, store(root).load(b.id)!!.items)
    }

    @Test fun unusedPhotoFilesAreCleanedWhenABoardOpens() {
        val s = store()
        val b = s.create()
        val dir = s.photosDir(b.id).apply { mkdirs() }
        listOf("keep.jpg", "keep-original.heic", "gone.jpg", "gone-original.jpg", "half.png.tmp").forEach {
            File(dir, it).writeText("x")
        }
        s.updateItems(b.id, listOf(Item("p", ItemKind.Photo, 0f, 0f, 10f, 10f, src = "keep.jpg")))
        s.cleanPhotos(b.id)
        assertEquals(setOf("keep.jpg", "keep-original.heic"), dir.list()!!.toSet())
    }

    @Test fun screenshotsInAStitchAreKeptSoItCanBeChangedLater() {
        val s = store()
        val b = s.create()
        val dir = s.photosDir(b.id).apply { mkdirs() }
        listOf("joined.png", "a.png", "a-original.png", "b.png", "gone.png").forEach { File(dir, it).writeText("x") }
        val parts = listOf(com.emilioeh.cudo.model.StitchPart("a.png"), com.emilioeh.cudo.model.StitchPart("b.png", 0.2f))
        s.updateItems(b.id, listOf(Item("p", ItemKind.Photo, 0f, 0f, 10f, 10f, src = "joined.png", stitch = parts)))
        s.cleanPhotos(b.id)
        assertEquals(setOf("joined.png", "a.png", "a-original.png", "b.png"), dir.list()!!.toSet())
    }

    @Test fun copiedBoardsBringTheirPhotos() {
        val s = store()
        val b = s.create()
        File(s.photosDir(b.id).apply { mkdirs() }, "a.jpg").writeText("pic")
        val copy = s.duplicate(b.id)!!
        assertEquals("pic", File(s.photosDir(copy.id), "a.jpg").readText())
    }
}
