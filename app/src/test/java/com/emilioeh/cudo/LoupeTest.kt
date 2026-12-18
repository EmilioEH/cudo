package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.ui.Loupe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoupeTest {
    private val lineHeight = TextHeight { it.text.lines().size * it.fontSize * 1.25f }
    private var ids = 0
    private fun editor(items: List<Item>) =
        BoardEditor(items, mutableStateOf(Camera()), lineHeight, newId = { "n${++ids}" }).apply {
            viewport(1000f, 2000f, 2f)
            panMode = false
        }

    @Test fun draggingACornerShowsTheMagnifierUntilTheFingerLifts() {
        val e = editor(listOf(Item("b", ItemKind.Box, 0f, 0f, 200f, 100f)))
        e.select("b")
        val (hx, hy) = e.handles()!!.corners.last()
        e.dragStart(hx, hy)
        assertEquals(hx to hy, e.loupe)
        e.dragTo(hx + 40f, hy + 30f, 40f, 30f)
        assertEquals(hx + 40f to hy + 30f, e.loupe)
        e.dragEnd()
        assertNull(e.loupe)
    }

    @Test fun arrowEndsAndNewBoxesGetIt() {
        val line = Item("l", ItemKind.Line, 0f, 0f, 0f, 0f).withEnds(-100f, 0f, 100f, 0f)
        val e = editor(listOf(line))
        e.select("l")
        e.dragStart(e.screenX(100f), e.screenY(0f))
        assertNotNull(e.loupe)
        e.dragCancel()
        assertNull(e.loupe)

        e.select(null)
        e.placing = ItemKind.Box
        e.dragStart(100f, 1500f)
        assertNotNull(e.loupe)
        e.dragEnd()
        assertNull(e.loupe)
    }

    @Test fun onlySmallItemsGetItWhenMoved() {
        val e = editor(listOf(
            Item("small", ItemKind.Box, 0f, 0f, 30f, 20f),
            Item("big", ItemKind.Box, 0f, 400f, 300f, 200f),
        ))
        e.dragStart(e.screenX(0f), e.screenY(0f))
        assertNotNull(e.loupe)
        e.dragEnd()
        e.select(null)
        e.dragStart(e.screenX(0f), e.screenY(400f))
        assertNull(e.loupe)
        e.dragEnd()
    }

    @Test fun panningAndSelectBoxesDont() {
        val e = editor(emptyList())
        e.dragStart(500f, 1000f)
        e.dragTo(600f, 1100f, 100f, 100f)
        assertNull(e.loupe)
        e.dragEnd()
        e.panMode = true
        e.dragStart(500f, 1000f)
        assertNull(e.loupe)
    }

    @Test fun theCircleSitsAboveTheFingerOrBesideItNearTheTop() {
        val d = 2f
        val r = Loupe.RADIUS_DP * d
        val away = r + Loupe.GAP_DP * d
        // Plenty of room above.
        assertEquals(500f to 1000f - away, Loupe.place(500f, 1000f, 1000f, 2000f, d).let { it.x to it.y })
        // Near the top: to the left of the finger.
        val nearTop = Loupe.place(600f, 100f, 1000f, 2000f, d)
        assertEquals(600f - away, nearTop.x)
        assertTrue(nearTop.y - r >= 0f)
        // Near the top and the left edge: to the right instead.
        assertEquals(50f + away, Loupe.place(50f, 100f, 1000f, 2000f, d).x)
    }
}
