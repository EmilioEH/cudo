package com.emilioeh.cudo

import com.emilioeh.cudo.model.CutMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CutMaskTest {
    private val sky = 0xFF7BB8F0.toInt()
    private val sun = 0xFFFFD43B.toInt()
    private val hill = 0xFF3E8E4E.toInt()

    /** A 40 by 30 picture: sky on top with a sun in it, a hill along the bottom. */
    private fun picture(): IntArray = IntArray(40 * 30) { i ->
        val x = i % 40
        val y = i / 40
        when {
            y >= 20 -> hill
            (x - 30) * (x - 30) + (y - 8) * (y - 8) <= 16 -> sun
            else -> sky
        }
    }

    @Test fun tapTakesTheLikeColorsAndATapAgainBringsThemBack() {
        val m = CutMask(40, 30, picture())
        val r = m.tap(5, 5)!!
        assertFalse(r.broughtBack)
        assertTrue(m.removed[5 * 40 + 5])
        assertFalse("the sun stays", m.removed[8 * 40 + 30])
        assertFalse("the hill stays", m.removed[25 * 40 + 5])
        assertTrue(m.tap(5, 5)!!.broughtBack)
        assertFalse(m.anythingRemoved)
    }

    @Test fun tapWithPartsTakesTheWholePart() {
        val parts = IntArray(40 * 30) { i -> if (i / 40 >= 20) 1 else 0 }
        val m = CutMask(40, 30, picture(), parts)
        val r = m.tap(5, 25)!!
        assertFalse(r.background)
        assertEquals(40 * 10, m.removed.count { it })
    }

    @Test fun loopTakesEverythingInsideIt() {
        val m = CutMask(40, 30, picture())
        val loop = listOf(24f to 2f, 36f to 2f, 36f to 14f, 24f to 14f)
        assertTrue(m.lasso(loop) > 0)
        assertTrue("the sun goes", m.removed[8 * 40 + 30])
        assertTrue("the sky inside the loop goes too", m.removed[3 * 40 + 25])
        assertFalse("outside the loop stays", m.removed[3 * 40 + 5])
    }

    @Test fun loopHugsTheFoundParts() {
        // Part 1 is the hill; part 2 is the sun.
        val parts = IntArray(40 * 30) { i ->
            val x = i % 40; val y = i / 40
            when { y >= 20 -> 1; (x - 30) * (x - 30) + (y - 8) * (y - 8) <= 16 -> 2; else -> 0 }
        }
        val m = CutMask(40, 30, picture(), parts)
        // Most of the sun, and a sliver of the hill's top edge.
        val loop = listOf(25f to 3f, 33f to 3f, 33f to 21f, 25f to 21f)
        assertTrue(m.lasso(loop) > 0)
        assertTrue("all of the sun goes, even outside the loop", m.removed[8 * 40 + 34])
        assertFalse("the clipped hill stays", m.removed[20 * 40 + 30])
        assertTrue("the background inside goes", m.removed[16 * 40 + 26])
    }

    @Test fun brushAndBringBackUndoAsOneStroke() {
        val m = CutMask(40, 30, picture())
        m.startStroke()
        m.brushLine(2f, 25f, 20f, 25f, 2f, bringBack = false)
        m.endStroke()
        assertTrue(m.removed[25 * 40 + 10])
        m.startStroke()
        m.brush(10f, 25f, 2f, bringBack = true)
        m.endStroke()
        assertFalse(m.removed[25 * 40 + 10])
        m.undo()
        assertTrue(m.removed[25 * 40 + 10])
        m.undo()
        assertFalse(m.anythingRemoved)
        m.redo()
        assertTrue(m.removed[25 * 40 + 10])
    }
}
