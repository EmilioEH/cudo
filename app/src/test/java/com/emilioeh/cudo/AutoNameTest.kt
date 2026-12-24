package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.helper.HelperPrompts
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.NameBy
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The helper's names for frames and photos: which get one, and that yours always win. */
class AutoNameTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private fun editor(items: List<Item>) = BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n" }).apply { viewport(1000f, 2000f, 2f) }

    private val frame5 = Item("f", ItemKind.Frame, 0f, 0f, 400f, 300f, title = "Frame 5")
    private val photo = Item("p", ItemKind.Photo, 0f, 0f, 200f, 200f, src = "a.jpg")
    private val sticky = Item("s", ItemKind.Sticky, 300f, 300f, 100f, 100f, text = "Hi")

    @Test fun stockNamesAreFrameNumbersAndBlankPhotos() {
        assertTrue(frame5.hasStockName())
        assertTrue(frame5.copy(title = "").hasStockName())
        assertTrue(frame5.copy(title = "Frame").hasStockName())
        assertTrue(photo.hasStockName())
        assertFalse(frame5.copy(title = "Profile").hasStockName())
        assertFalse(photo.copy(title = "Beach").hasStockName())
        assertFalse(sticky.hasStockName())
        // A name you typed is yours, even if it looks like Cudo's.
        assertFalse(frame5.copy(nameBy = NameBy.YOU).hasStockName())
        assertFalse(frame5.copy(title = "Wish list", nameBy = NameBy.HELPER).hasStockName())
    }

    @Test fun theHelpersNameIsQuietAndKeepsThroughUndo() {
        val e = editor(listOf(frame5, photo))
        e.setLocked("p", true)
        assertTrue(e.autoName("f", "Image import failure"))
        val f = e.items.first { it.id == "f" }
        assertEquals("Image import failure", f.title)
        assertTrue(f.helperNamed)
        // Undo takes back the lock, not the name.
        e.undo()
        assertFalse(e.items.first { it.id == "p" }.locked)
        assertEquals("Image import failure", e.items.first { it.id == "f" }.title)
        e.redo()
        assertEquals("Image import failure", e.items.first { it.id == "f" }.title)
    }

    @Test fun theHelperNeverRenamesYourNames() {
        val e = editor(listOf(frame5, photo))
        e.rename("f", "Kickoff")
        assertFalse(e.autoName("f", "Something else"))
        assertEquals("Kickoff", e.items.first { it.id == "f" }.title)
        // A helper name is never replaced by a second helper name either.
        assertTrue(e.autoName("p", "Beach day"))
        assertFalse(e.autoName("p", "Sunny beach"))
        assertEquals("Beach day", e.items.first { it.id == "p" }.title)
    }

    @Test fun renamingTakesTheSparkleAwayButLeavingItAloneKeepsIt() {
        val e = editor(listOf(frame5, photo))
        e.autoName("p", "Beach day")
        e.rename("p", "Beach day")
        assertTrue(e.items.first { it.id == "p" }.helperNamed)
        e.rename("p", "Sunset walk")
        val p = e.items.first { it.id == "p" }
        assertEquals("Sunset walk", p.title)
        assertEquals(NameBy.YOU, p.nameBy)
        assertFalse(p.helperNamed)
    }

    @Test fun whoNamedItIsSaved() {
        val json = Json { ignoreUnknownKeys = true }
        val named = frame5.copy(title = "Wish list", nameBy = NameBy.HELPER)
        assertEquals(named, json.decodeFromString(Item.serializer(), json.encodeToString(Item.serializer(), named)))
        // Boards saved before this have no nameBy, and read as stock.
        val old = json.decodeFromString(Item.serializer(), """{"id":"x","kind":"Frame","x":0,"y":0,"w":10,"h":10,"title":"Frame 2"}""")
        assertTrue(old.hasStockName())
    }

    @Test fun photoPromptsAskAboutThePicture() {
        assertTrue("screenshot" in HelperPrompts.photoLook())
        val ask = HelperPrompts.namesAsk(emptyList(), "", "", listOf("Beach day"), alone = false, thing = "picture")
        assertTrue("Write 3 different names for this picture" in ask)
        assertTrue("Beach day" in ask)
        assertFalse("frame" in ask)
        assertTrue(HelperPrompts.namesRetry("A beach", emptyList(), emptyList(), thing = "picture").startsWith("Name a picture"))
    }

    /** Real Gemma 4 E2B answers for Frame 5's left screenshot (probe round 5c). */
    @Test fun aScreenshotIsNamedForWhatItSaysNotItsMarks() {
        val about = "The picture shows a drawing or a sketch done in a whiteboard app, with a message stating, \"Can't drop images into this app.\""
        val read = HelperPrompts.quotedWords(about)
        assertEquals(listOf("Can't drop images into this app"), read)
        val chips = listOf("Stick figure drawing attempt", "Whiteboard drawing failed upload", "Image drop error screen")
        assertEquals("Image drop error screen", HelperPrompts.bestFirst(chips, read).first())
        // Short bits like a clock or a status line aren't words to name it by.
        assertTrue(HelperPrompts.quotedWords("a status bar showing \"2:33\" and \"Heavy Rain for.\"").isEmpty())
        // A photo with no words keeps the model's order.
        val dog = listOf("Black puppy portrait", "Young dog resting on wood", "Cute black puppy photo")
        assertEquals(dog, HelperPrompts.bestFirst(dog, emptyList()))
    }

    @Test fun aBlankNameHandsNamingBackToTheHelper() {
        val e = editor(listOf(frame5, photo))
        e.autoName("f", "Sunset recording session")
        e.rename("f", "   ")
        val f = e.items.first { it.id == "f" }
        assertEquals("", f.title)
        assertTrue(f.hasStockName())
        assertTrue("f" in e.cleared)
        assertTrue(e.autoName("f", "Recording playback screen"))
        // Your own name too: clear it and the helper may name it.
        e.rename("p", "Beach")
        e.rename("p", "")
        assertTrue(e.items.first { it.id == "p" }.hasStockName())
    }
}
