package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.ui.shrinkStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldPolishTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item>) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
        }

    private val lowNote = Item("a", ItemKind.Sticky, 0f, 400f, 160f, 160f, text = "Low on the screen")

    // The top bar covers 200 pixels, the keyboard and Done button 900.
    private fun BoardEditor.keyboardUp() = typingRoom(200f, 900f)
    private fun BoardEditor.keyboardDown() = typingRoom(200f, 150f)
    private fun BoardEditor.bottomOf(id: String) = screenY(items.first { it.id == id }.bounds()[3])
    private fun BoardEditor.topOf(id: String) = screenY(items.first { it.id == id }.bounds()[1])

    @Test fun theKeyboardNeverCoversTheNoteBeingTyped() {
        val e = editor(listOf(lowNote))
        e.keyboardDown()
        e.startEditing("a")
        // Nothing covers it yet, so the board stays put.
        assertEquals(Camera(), e.camera.value)
        e.keyboardUp()
        assertTrue(e.bottomOf("a") <= 2000f - 900f)
        assertTrue(e.topOf("a") >= 200f)
    }

    @Test fun doneTypingPutsTheBoardBackWhereItWas() {
        val e = editor(listOf(lowNote))
        e.keyboardDown()
        e.startEditing("a")
        e.keyboardUp()
        assertNotEquals(Camera(), e.camera.value)
        e.finishEditing()
        assertEquals(Camera(), e.camera.value)
    }

    @Test fun aBoardYouMovedWhileTypingStaysWhereYouPutIt() {
        val e = editor(listOf(lowNote))
        e.startEditing("a")
        e.keyboardUp()
        val moved = e.camera.value.panBy(0f, -50f, 2f)
        e.camera.value = moved
        e.finishEditing()
        assertEquals(moved, e.camera.value)
    }

    @Test fun aNoteAlreadyInTheClearDoesNotMove() {
        val e = editor(listOf(lowNote.copy(y = -200f)))
        e.keyboardUp()
        e.startEditing("a")
        assertEquals(Camera(), e.camera.value)
    }

    @Test fun longTextKeepsItsEndAboveTheKeyboard() {
        val e = editor(listOf(Item("t", ItemKind.Text, 0f, 0f, 300f, 30f, fontSize = 24f, text = "a")))
        e.keyboardUp()
        e.startEditing("t")
        e.setText((1..40).joinToString("\n") { "line $it" })
        val bottom = e.bottomOf("t")
        assertTrue(bottom <= 2000f - 900f)
        assertTrue(bottom >= 2000f - 900f - 40f)
    }

    @Test fun foldingWhileTypingKeepsTheNoteInSight() {
        val e = editor(listOf(lowNote.copy(y = 200f)))
        e.keyboardUp()
        e.startEditing("a")
        // A shorter screen, as when the phone folds.
        e.viewport(1000f, 1500f, 2f)
        assertTrue(e.bottomOf("a") <= 1500f - 900f)
        assertTrue(e.topOf("a") >= 200f)
    }

    @Test fun photosLoadOnlyAsLargeAsTheyShow() {
        assertEquals(1, shrinkStep(2048, 0))
        assertEquals(1, shrinkStep(2048, 2048))
        assertEquals(1, shrinkStep(2048, 1500))
        assertEquals(2, shrinkStep(2048, 1024))
        assertEquals(4, shrinkStep(2048, 400))
        // Never shrunk below what the screen shows, and never past 32 times.
        assertEquals(32, shrinkStep(4096, 1))
        assertTrue(2048 / shrinkStep(2048, 300) >= 300)
    }
}
