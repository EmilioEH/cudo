package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.ui.ArcState
import com.emilioeh.cudo.ui.Ring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The corner menu's rings, and the view moves behind Fit, the mini map and the layers list. */
class LayoutTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private fun editor(items: List<Item> = emptyList(), camera: Camera = Camera()) =
        BoardEditor(items, mutableStateOf(camera), lineHeight).apply { viewport(1000f, 2000f, 2f) }

    @Test fun backWalksUpOneRingThenCloses() {
        val arc = ArcState()
        arc.openAt(Ring.Make)
        arc.ring = Ring.Add
        arc.ring = Ring.Shapes
        assertTrue(arc.back())
        assertEquals(Ring.Add, arc.ring)
        assertTrue(arc.back())
        assertEquals(Ring.Make, arc.ring)
        assertTrue(arc.back())
        assertFalse(arc.open)
        assertFalse(arc.back())
    }

    @Test fun moreGoesBackToTheItemActions() {
        val arc = ArcState()
        arc.openAt(Ring.Act)
        arc.ring = Ring.More
        arc.back()
        assertEquals(Ring.Act, arc.ring)
    }

    @Test fun fitBoardShowsEverything() {
        val e = editor(
            listOf(
                Item("a", ItemKind.Sticky, -2000f, 0f, 150f, 150f),
                Item("b", ItemKind.Sticky, 2000f, 300f, 150f, 150f),
            ),
        )
        e.fitBoard()
        val v = e.viewBounds()
        assertTrue(v[0] <= -2075f && v[2] >= 2075f)
        assertTrue(v[1] <= -75f && v[3] >= 375f)
    }

    @Test fun fitOnAnEmptyBoardSaysSo() {
        val e = editor()
        e.fitBoard()
        assertNotNull(e.note)
        assertEquals(Camera(), e.camera.value)
    }

    @Test fun showItemCentersAndPicksIt() {
        val e = editor(listOf(Item("far", ItemKind.Sticky, 3000f, 1200f, 150f, 150f)), Camera(0f, 0f, 1.5f))
        e.showItem("far")
        assertEquals(3000f, e.camera.value.centerX, 0.01f)
        assertEquals(1200f, e.camera.value.centerY, 0.01f)
        assertEquals(1.5f, e.camera.value.zoom, 0.001f)
        assertEquals("far", e.selectedId)
    }

    @Test fun showFrameFillsTheScreen() {
        val e = editor(listOf(Item("f", ItemKind.Frame, 800f, 800f, 400f, 900f)), Camera(0f, 0f, 0.3f))
        e.showItem("f")
        val v = e.viewBounds()
        assertTrue(v[0] <= 600f && v[2] >= 1000f && v[1] <= 350f && v[3] >= 1250f)
        assertTrue(e.camera.value.zoom > 0.3f)
    }

    @Test fun lookAtKeepsTheZoom() {
        val e = editor(camera = Camera(0f, 0f, 2f))
        e.lookAt(500f, -300f)
        assertEquals(Camera(500f, -300f, 2f), e.camera.value)
    }
}
