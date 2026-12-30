package com.emilioeh.cudo

import com.emilioeh.cudo.model.Arrange
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Tidy
import com.emilioeh.cudo.ui.FlyStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** Arranged things gliding to their places. */
class FlyStageTest {
    private val pile = (0 until 9).map { Item("n$it", ItemKind.Sticky, 40f * (it % 3), 50f * (it / 3), 100f, 100f, rotation = it * 3f - 12f) } +
        Item("p", ItemKind.Photo, 400f, 300f, 200f, 140f, rotation = 8f) + Item("mark", ItemKind.Draw, 430f, 320f, 40f, 30f)
    private val ids = pile.map { it.id }.toSet()

    private fun send(stage: FlyStage, how: Tidy): List<Item> {
        val r = Arrange.lay(pile, ids, how)!!
        stage.send(Any(), pile, r.items, r.leads)
        return r.items
    }

    @Test
    fun itStartsWhereThingsWereAndLandsWhereTheyGo() {
        val stage = FlyStage()
        val to = send(stage, Tidy.Grid)
        assertEquals(pile, stage.shown(to))
        var ms = 0
        while (stage.busy && ms < 5000) {
            stage.step(16f, 1f)
            ms += 16
            for (i in stage.shown(to)) assertTrue(i.x.isFinite() && i.y.isFinite() && i.rotation.isFinite())
            for (p in stage.flying.values) assertTrue(abs(p.stretch) < 0.4f && p.lift in 0f..1f)
        }
        assertTrue("took $ms ms", ms in 600..1500)
        assertEquals(to, stage.shown(to))
        assertEquals(1f, stage.outlines, 0f)
    }

    @Test
    fun aFrameRateDoesntChangeWhereItIs() {
        fun at(step: Float): List<Item> {
            val stage = FlyStage()
            val to = send(stage, Tidy.Column)
            repeat((320 / step).toInt()) { stage.step(step, 1f) }
            return stage.shown(to)
        }
        at(8f).zip(at(16f)).forEach { (a, b) -> assertTrue(hypot(a.x - b.x, a.y - b.y) < 12f) }
    }

    @Test
    fun aMarkStaysOnItsPhotoAllTheWay() {
        val stage = FlyStage()
        val to = send(stage, Tidy.Row)
        val (x0, y0) = pile.first { it.id == "p" }.toLocal(430f, 320f)
        repeat(40) {
            stage.step(16f, 1f)
            val now = stage.shown(to)
            val mark = now.first { it.id == "mark" }
            val (x, y) = now.first { it.id == "p" }.toLocal(mark.x, mark.y)
            assertEquals(x0, x, 0.2f)
            assertEquals(y0, y, 0.2f)
        }
    }

    @Test
    fun changingItsMindMidAirDoesntJump() {
        val stage = FlyStage()
        val first = send(stage, Tidy.Row)
        repeat(12) { stage.step(16f, 1f) }
        val before = stage.shown(first).associateBy { it.id }
        val r = Arrange.lay(pile, ids, Tidy.Column)!!
        stage.send(Any(), first, r.items, r.leads)
        for (i in stage.shown(r.items)) {
            val b = before.getValue(i.id)
            assertTrue("${i.id} jumped", hypot(i.x - b.x, i.y - b.y) < 0.5f)
        }
    }

    @Test
    fun somethingDraggedMidAirGoesWhereTheFingerIs() {
        val stage = FlyStage()
        val to = send(stage, Tidy.Row)
        repeat(8) { stage.step(16f, 1f) }
        val dragged = to.map { if (it.id == "n0") it.moveBy(30f, 0f) else it }
        assertEquals(dragged.first { it.id == "n0" }, stage.shown(dragged).first { it.id == "n0" })
        assertFalse(stage.shown(dragged).first { it.id == "n8" } == dragged.first { it.id == "n8" })
    }
}
