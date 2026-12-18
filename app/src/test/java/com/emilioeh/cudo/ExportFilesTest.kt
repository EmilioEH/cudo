package com.emilioeh.cudo

import com.emilioeh.cudo.data.BoardStore
import com.emilioeh.cudo.model.ExportPick
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.ui.restoreMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExportFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    private var time = 1_000L
    private var ids = 0
    private fun store(name: String = "boards") = BoardStore(File(tmp.root, name), clock = { time }, newId = { "id${++ids}" })

    private fun note(id: String, x: Float = 0f, y: Float = 0f) = Item(id, ItemKind.Sticky, x, y, 100f, 100f)

    // ---- picked items

    @Test fun pickedKeepsBoardOrderAndArrowsBetweenPickedItems() {
        val a = note("a")
        val b = note("b", 300f)
        val c = note("c", 600f)
        val ab = Item("ab", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "a", toId = "b")
        val bc = Item("bc", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "b", toId = "c")
        val items = listOf(b, ab, a, bc, c)
        assertEquals(listOf("b", "ab", "a"), ExportPick.picked(items, setOf("a", "b")).map { it.id })
        assertEquals(listOf("b", "ab", "a", "bc", "c"), ExportPick.picked(items, setOf("a", "b", "c")).map { it.id })
        assertTrue(ExportPick.picked(items, emptySet()).isEmpty())
    }

    // ---- frames as pages

    @Test fun framesComeInReadingOrder() {
        val topRight = Item("tr", ItemKind.Frame, 500f, 10f, 300f, 600f)
        val topLeft = Item("tl", ItemKind.Frame, 0f, 0f, 300f, 600f)
        val below = Item("b", ItemKind.Frame, -400f, 900f, 300f, 600f)
        val items = listOf(below, note("n"), topRight, topLeft)
        assertEquals(listOf("tl", "tr", "b"), ExportPick.framesInOrder(items).map { it.id })
        val pages = ExportPick.framePages(items)
        assertEquals(3, pages.size)
        assertEquals(listOf(-150f, -300f, 150f, 300f), pages[0].toList())
    }

    @Test fun noFramesMeansNoPages() {
        assertTrue(ExportPick.framePages(listOf(note("n"))).isEmpty())
    }

    // ---- backup and restore

    private fun backupOf(s: BoardStore): ByteArray = ByteArrayOutputStream().also { s.backup(it) }.toByteArray()

    @Test fun backupAndRestoreBringsBoardsAndPhotosBack() {
        val s = store()
        val b = s.create()
        s.updateItems(b.id, listOf(note("n"), Item("p", ItemKind.Photo, 0f, 0f, 100f, 100f, src = "pic.jpg")))
        s.photosDir(b.id).apply { mkdirs() }
        File(s.photosDir(b.id), "pic.jpg").writeText("small")
        File(s.photosDir(b.id), "pic-original.jpg").writeText("big")
        s.create()
        val zip = backupOf(s)

        val fresh = store("other")
        val r = fresh.restore(ByteArrayInputStream(zip))!!
        assertEquals(BoardStore.Restored(added = 2, alreadyHere = 0, asCopies = 0), r)
        assertEquals(s.list(), fresh.list())
        assertEquals("big", File(fresh.photosDir(b.id), "pic-original.jpg").readText())
        assertEquals("small", File(fresh.photosDir(b.id), "pic.jpg").readText())
    }

    @Test fun restoreNeverReplacesWhatsHere() {
        val s = store()
        val b = s.create()
        s.updateItems(b.id, listOf(note("old")))
        val zip = backupOf(s)

        // Same board, unchanged: left alone.
        assertEquals(BoardStore.Restored(0, 1, 0), s.restore(ByteArrayInputStream(zip)))
        assertEquals(1, s.list().size)

        // Changed since the backup: the backup comes in as a copy and today's board stays.
        time = 5_000L
        s.updateItems(b.id, listOf(note("new")))
        assertEquals(BoardStore.Restored(0, 0, 1), s.restore(ByteArrayInputStream(zip)))
        val boards = s.list()
        assertEquals(2, boards.size)
        assertEquals("new", s.load(b.id)!!.items.single().id)
        val copy = boards.single { it.id != b.id }
        assertEquals("Board 1 (backup)", copy.name)
        assertEquals("old", copy.items.single().id)

        // Again: the next copy gets its own name.
        assertEquals(BoardStore.Restored(0, 0, 1), s.restore(ByteArrayInputStream(zip)))
        assertTrue(s.list().any { it.name == "Board 1 (backup 2)" })
    }

    @Test fun otherFilesAreNotBackups() {
        val s = store()
        assertNull(s.restore(ByteArrayInputStream("not a zip".toByteArray())))
        val plainZip = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { it.putNextEntry(ZipEntry("hello.txt")); it.write(1); it.closeEntry() }
        }.toByteArray()
        assertNull(s.restore(ByteArrayInputStream(plainZip)))
        assertTrue(s.list().isEmpty())
    }

    @Test fun restoreIgnoresPathsOutsideItsFolders() {
        val s = store()
        val bad = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { z ->
                z.putNextEntry(ZipEntry(BoardStore.BACKUP_MARK)); z.write("{}".toByteArray()); z.closeEntry()
                z.putNextEntry(ZipEntry("boards/../../escape.txt")); z.write(1); z.closeEntry()
            }
        }.toByteArray()
        assertEquals(BoardStore.Restored(0, 0, 0), s.restore(ByteArrayInputStream(bad)))
        assertTrue(tmp.root.walkTopDown().none { it.name == "escape.txt" })
    }

    @Test fun restoreMessagesArePlain() {
        assertEquals("Brought back 2 boards.", restoreMessage(BoardStore.Restored(2, 0, 0)))
        assertEquals(
            "Brought back 1 board. 1 board you already had came in as a copy, marked backup. 3 boards were already here, unchanged.",
            restoreMessage(BoardStore.Restored(1, 3, 1)),
        )
        assertEquals("That backup has no boards in it.", restoreMessage(BoardStore.Restored(0, 0, 0)))
        assertEquals("That file isn't a Cudo backup, or it couldn't be read.", restoreMessage(null))
    }
}
