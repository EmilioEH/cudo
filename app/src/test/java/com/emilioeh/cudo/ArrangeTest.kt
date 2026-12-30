package com.emilioeh.cudo

import androidx.compose.runtime.mutableStateOf
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.edit.TextHeight
import com.emilioeh.cudo.model.Arrange
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.PickKind
import com.emilioeh.cudo.model.Tidy
import com.emilioeh.cudo.model.insideFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** Arranging several picked items, and picking by kind. */
class ArrangeTest {
    private fun item(id: String, kind: ItemKind, x: Float, y: Float, w: Float = 100f, h: Float = 100f, rot: Float = 0f) =
        Item(id = id, kind = kind, x = x, y = y, w = w, h = h, rotation = rot)

    private fun note(id: String, x: Float, y: Float, rot: Float = 0f) = item(id, ItemKind.Sticky, x, y, rot = rot)
    private fun arrow(id: String, a: String, b: String) = item(id, ItemKind.Line, 0f, 0f, 10f, 0f).copy(fromId = a, toId = b)

    private fun editor(items: List<Item>, w: Float = 1000f, h: Float = 2000f): BoardEditor =
        BoardEditor(items, mutableStateOf(Camera()), TextHeight { it.h }).also { it.viewport(w, h, 2f) }

    private fun ids(list: List<Item>) = list.map { it.id }.toSet()
    private fun at(list: List<Item>, id: String) = list.first { it.id == id }

    private fun overlap(a: Arrange.Piece, b: Arrange.Piece): Boolean =
        a.l < b.r - 0.01f && b.l < a.r - 0.01f && a.t < b.b - 0.01f && b.t < a.b - 0.01f

    // ---- layouts

    @Test
    fun aGridKeepsSizesAndSpacing() {
        val pile = (0 until 6).map { note("n$it", 40f * (it % 3) + 7f * it, 50f * (it / 3)) }
        val r = Arrange.lay(pile, ids(pile), Tidy.Grid, gap = 16f, across = 3)!!
        assertEquals(3, r.across)
        val xs = r.items.map { it.x }.distinct().sorted()
        val ys = r.items.map { it.y }.distinct().sorted()
        assertEquals(3, xs.size)
        assertEquals(2, ys.size)
        assertEquals(116f, xs[1] - xs[0], 0.01f)
        assertEquals(116f, ys[1] - ys[0], 0.01f)
        assertTrue(r.items.all { it.w == 100f && it.h == 100f })
    }

    @Test
    fun theGridTakesTheShapeOfThePile() {
        val wide = (0 until 8).map { note("n$it", 110f * (it % 4), 90f * (it / 4)) }
        assertEquals(4, Arrange.lay(wide, ids(wide), Tidy.Grid)!!.across)
        val tall = (0 until 8).map { note("n$it", 90f * (it % 2), 110f * (it / 2)) }
        assertEquals(2, Arrange.lay(tall, ids(tall), Tidy.Grid)!!.across)
    }

    @Test
    fun aSlightTiltStraightensAndABigOneStays() {
        val pile = listOf(note("a", 0f, 0f, 8f), note("b", 60f, 10f, 353f), note("c", 200f, 0f, 45f))
        val r = Arrange.lay(pile, ids(pile), Tidy.Row)!!.items
        assertEquals(0f, at(r, "a").rotation, 0.01f)
        assertEquals(0f, ((at(r, "b").rotation % 360f) + 360f) % 360f, 0.01f)
        assertEquals(45f, at(r, "c").rotation, 0.01f)
        assertEquals(at(r, "a").y, at(r, "b").y, 0.01f)
        assertEquals(at(r, "a").y, at(r, "c").y, 0.01f)
    }

    @Test
    fun lockedItemsStayAndArentCounted() {
        val pile = listOf(note("a", 0f, 0f), note("b", 30f, 30f).copy(locked = true), note("c", 60f, 60f))
        assertEquals(2, Arrange.pieces(pile, ids(pile)).size)
        assertEquals(at(pile, "b"), at(Arrange.lay(pile, ids(pile), Tidy.Column)!!.items, "b"))
    }

    @Test
    fun aGroupMovesAsOnePiece() {
        val pile = listOf(note("a", 0f, 0f).copy(group = "g"), note("b", 30f, 40f).copy(group = "g"), note("c", 60f, 60f), note("d", 10f, 80f))
        assertEquals(3, Arrange.pieces(pile, ids(pile)).size)
        val r = Arrange.lay(pile, ids(pile), Tidy.Column)!!.items
        assertEquals(30f, at(r, "b").x - at(r, "a").x, 0.01f)
        assertEquals(40f, at(r, "b").y - at(r, "a").y, 0.01f)
    }

    @Test
    fun aMarkOnAPhotoRidesWithItEvenWhenItIsntPicked() {
        val list = listOf(
            item("p", ItemKind.Photo, 0f, 0f, 200f, 150f, rot = 10f), note("n", 130f, 90f),
            item("mark", ItemKind.Draw, 30f, 20f, 40f, 40f),
            item("far", ItemKind.Draw, 900f, 900f, 40f, 40f),
        )
        val r = Arrange.lay(list, setOf("p", "n"), Tidy.Column)!!.items
        val (lx, ly) = at(list, "p").toLocal(30f, 20f)
        val (nx, ny) = at(r, "p").toLocal(at(r, "mark").x, at(r, "mark").y)
        assertEquals(lx, nx, 0.05f)
        assertEquals(ly, ny, 0.05f)
        assertEquals(at(list, "far"), at(r, "far"))
    }

    @Test
    fun wordsOnABoxStayOnIt() {
        val list = listOf(
            item("box", ItemKind.Box, 0f, 0f, 200f, 80f), item("label", ItemKind.Text, 0f, 0f, 120f, 30f),
            item("box2", ItemKind.Box, 100f, 60f, 200f, 80f), item("label2", ItemKind.Text, 110f, 60f, 120f, 30f),
        )
        assertEquals(2, Arrange.pieces(list, ids(list)).size)
        val r = Arrange.lay(list, ids(list), Tidy.Column)!!.items
        assertEquals(at(r, "box").x, at(r, "label").x, 0.01f)
        assertEquals(at(r, "box2").y, at(r, "label2").y, 0.01f)
    }

    @Test
    fun lettersOfAWordStayTogether() {
        val word = (0 until 5).map { item("s$it", ItemKind.Draw, 20f * it, 0f, 14f, 24f) }
        val list = word + note("n", 40f, 200f)
        assertEquals(2, Arrange.pieces(list, ids(list)).size)
        val r = Arrange.lay(list, ids(list), Tidy.Row)!!.items
        for (i in 1 until 5) assertEquals(20f, at(r, "s$i").x - at(r, "s${i - 1}").x, 0.01f)
    }

    @Test
    fun aPickedFrameCarriesWhatsOnIt() {
        val list = listOf(
            item("f1", ItemKind.Frame, 0f, 0f, 400f, 600f), note("a", 50f, 50f),
            item("f2", ItemKind.Frame, 300f, 100f, 400f, 600f), note("b", 450f, 50f),
        )
        val r = Arrange.lay(list, setOf("f1", "f2"), Tidy.Row)!!.items
        assertEquals(50f, at(r, "a").x - at(r, "f1").x, 0.01f)
        assertEquals(150f, at(r, "b").x - at(r, "f2").x, 0.01f)
        assertEquals(416f, abs(at(r, "f2").x - at(r, "f1").x), 0.01f)
    }

    @Test
    fun oneFramePickedWithItsItemsTidiesInside() {
        val list = listOf(item("f", ItemKind.Frame, 0f, 0f, 400f, 600f), note("a", -40f, 0f), note("b", 20f, 20f), note("c", 60f, -30f))
        val r = Arrange.lay(list, ids(list), Tidy.Grid)!!.items
        assertEquals(at(list, "f"), at(r, "f"))
        assertEquals(3, insideFrame(at(r, "f"), r).size)
        assertTrue(at(r, "a") != at(list, "a") || at(r, "b") != at(list, "b"))
    }

    @Test
    fun aFrameGrowsWhenItHasTo() {
        val list = listOf(item("f", ItemKind.Frame, 0f, 0f, 300f, 300f)) + (0 until 6).map { note("n$it", 10f * it - 30f, 5f * it) }
        val r = Arrange.lay(list, ids(list) - "f", Tidy.Column)!!.items
        val f = at(r, "f")
        assertEquals(-150f, f.x - f.w / 2, 0.01f)
        assertEquals(-150f, f.y - f.h / 2, 0.01f)
        for (i in 0 until 6) at(r, "n$i").bounds().let { b -> assertTrue(b[1] >= f.y - f.h / 2 + 19.9f && b[3] <= f.y + f.h / 2 - 19.9f) }
    }

    @Test
    fun itemsOnTwoFramesStayOnTheirOwn() {
        val list = listOf(
            item("f1", ItemKind.Frame, 0f, 0f, 400f, 400f), item("f2", ItemKind.Frame, 600f, 0f, 400f, 400f),
            note("a", 0f, 0f), note("b", 20f, 20f), note("c", 600f, 0f), note("d", 620f, 10f),
        )
        val r = Arrange.lay(list, setOf("a", "b", "c", "d"), Tidy.Row)!!.items
        assertEquals(setOf("a", "b"), ids(insideFrame(at(r, "f1"), r)))
        assertEquals(setOf("c", "d"), ids(insideFrame(at(r, "f2"), r)))
        assertNull(Arrange.lay(list, setOf("a", "c"), Tidy.Row))
    }

    @Test
    fun itSetsThingsDownBesideWhatIsntPicked() {
        val list = listOf(
            item("p1", ItemKind.Photo, 0f, 0f), note("a", 120f, 0f), item("p2", ItemKind.Photo, 240f, 0f),
            note("b", 0f, 120f), item("p3", ItemKind.Photo, 120f, 120f), note("c", 240f, 120f),
        )
        val r = Arrange.lay(list, setOf("p1", "p2", "p3"), Tidy.Row)!!.items
        for (p in listOf("p1", "p2", "p3")) for (n in listOf("a", "b", "c")) {
            val a = at(r, p).bounds()
            val b = at(r, n).bounds()
            assertFalse("$p on $n", a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3])
        }
        // A backdrop behind the lot isn't in the way.
        val back = listOf(item("back", ItemKind.Box, 120f, 60f, 900f, 900f)) + list.filter { it.kind == ItemKind.Photo }
        val s = Arrange.lay(back, setOf("p1", "p2", "p3"), Tidy.Row)!!.items
        assertEquals(60f, at(s, "p1").y, 8f)
    }

    @Test
    fun arrowsSetTheOrder() {
        val list = listOf(note("c", 0f, 0f), note("a", 300f, 40f), note("b", 150f, 90f), note("d", 140f, 300f), arrow("1", "a", "b"), arrow("2", "b", "c"), arrow("3", "a", "d"))
        val r = Arrange.lay(list, ids(list), Tidy.Flow)!!.items
        assertTrue(at(r, "a").x < at(r, "b").x && at(r, "b").x < at(r, "c").x)
        assertEquals(at(r, "b").x, at(r, "d").x, 0.01f)
        val down = Arrange.lay(list, ids(list), Tidy.Flow, tall = true)!!.items
        assertTrue(at(down, "a").y < at(down, "b").y && at(down, "b").y < at(down, "c").y)
    }

    @Test
    fun arrowsInACircleStillArrange() {
        val list = listOf(note("a", 0f, 0f), note("b", 100f, 0f), note("c", 200f, 0f), arrow("1", "a", "b"), arrow("2", "b", "c"), arrow("3", "c", "a"), note("x", 40f, 40f))
        val r = Arrange.lay(list, ids(list), Tidy.Flow)!!.items
        assertTrue(at(r, "a").x < at(r, "b").x && at(r, "b").x < at(r, "c").x)
        assertTrue(at(r, "x").y > at(r, "a").y + 100f)
    }

    @Test
    fun bestFitLooksAtThePile() {
        val row = listOf(note("a", 0f, 0f), note("b", 130f, 20f), note("c", 260f, -10f))
        assertEquals(Tidy.Row, Arrange.best(row, ids(row)))
        val column = row.map { it.copy(x = it.y, y = it.x) }
        assertEquals(Tidy.Column, Arrange.best(column, ids(column)))
        val mixed = row + item("p", ItemKind.Photo, 100f, 300f)
        assertEquals(Tidy.Type, Arrange.best(mixed, ids(mixed)))
        val square = row + note("d", 100f, 300f)
        assertEquals(Tidy.Grid, Arrange.best(square, ids(square)))
        val joined = mixed + arrow("1", "a", "b") + arrow("2", "b", "p")
        assertEquals(Tidy.Flow, Arrange.best(joined, ids(joined)))
    }

    @Test
    fun onlyTheWaysThatMakeSense() {
        val notes = listOf(note("a", 0f, 0f), note("b", 130f, 20f))
        assertFalse(Tidy.Type in Arrange.ways(notes, ids(notes)))
        assertFalse(Tidy.Flow in Arrange.ways(notes, ids(notes)))
        val more = notes + item("p", ItemKind.Photo, 0f, 200f) + arrow("l", "a", "p")
        assertTrue(Arrange.ways(more, ids(more)).containsAll(Tidy.entries))
        assertTrue(Arrange.ways(more, setOf("a", "l")).isEmpty())
    }

    /** Messy boards of every kind of thing: pieces never overlap, sizes hold, and what isn't picked stays. */
    @Test
    fun randomBoardsAlwaysComeOutClean() {
        val kinds = listOf(ItemKind.Sticky, ItemKind.Photo, ItemKind.Box, ItemKind.Text, ItemKind.Draw, ItemKind.Icon)
        repeat(400) { seed ->
            val rnd = Random(seed)
            val n = rnd.nextInt(2, 30)
            val things = (0 until n).map { i ->
                item("i$i", kinds[rnd.nextInt(kinds.size)], rnd.nextFloat() * 900, rnd.nextFloat() * 900, 20 + rnd.nextFloat() * 300, 20 + rnd.nextFloat() * 300, rnd.nextFloat() * 360)
                    .copy(locked = rnd.nextInt(10) == 0, group = if (rnd.nextInt(5) == 0) "g${rnd.nextInt(3)}" else "")
            }
            val lines = (0 until rnd.nextInt(6)).map { i -> arrow("l$i", "i${rnd.nextInt(n)}", "i${rnd.nextInt(n)}") }
            val list = things + lines
            val picked = list.filter { rnd.nextInt(5) > 0 }.map { it.id }.toSet()
            val groups = list.filter { it.id in picked && it.group.isNotEmpty() }.map { it.group }.toSet()
            val whole = picked + list.filter { it.group in groups }.map { it.id }
            for (how in Tidy.entries) for (tall in listOf(false, true)) {
                val gap = rnd.nextInt(13) * 8f
                val r = Arrange.lay(list, whole, how, gap, tall = tall) ?: continue
                assertEquals(list.map { it.id }, r.items.map { it.id })
                val moved = Arrange.pieces(list, whole)
                val by = r.items.associateBy { it.id }
                // Where each piece's own box went, by how its first item moved.
                val after = moved.map { p ->
                    val now = by.getValue(p.lead.id)
                    if (p.turn == 0f) {
                        val dx = now.x - p.lead.x
                        val dy = now.y - p.lead.y
                        Arrange.Piece(p.kind, now, emptyList(), 0f, floatArrayOf(p.l + dx, p.t + dy, p.r + dx, p.b + dy))
                    } else {
                        Arrange.Piece(p.kind, now, emptyList(), 0f, now.bounds())
                    }
                }
                for (i in after.indices) for (j in 0 until i) {
                    assertFalse("seed $seed $how: ${after[i].lead.id} over ${after[j].lead.id}", overlap(after[i], after[j]))
                }
                for (it in list) {
                    val now = by.getValue(it.id)
                    assertTrue(now.x.isFinite() && now.y.isFinite())
                    assertEquals(it.w, now.w, 0f)
                    assertEquals(it.h, now.h, 0f)
                    if (it.locked || it.id !in r.leads) assertEquals(it, now)
                }
            }
        }
    }

    @Test
    fun aBigBoardIsQuick() {
        val rnd = Random(5)
        val list = (0 until 400).map { item("i$it", if (it % 3 == 0) ItemKind.Photo else ItemKind.Sticky, rnd.nextFloat() * 5000, rnd.nextFloat() * 5000, 80 + rnd.nextFloat() * 90) }
        Arrange.lay(list, ids(list), Tidy.Grid)
        val t = System.nanoTime()
        for (how in Tidy.entries) assertNotNull(Arrange.lay(list, ids(list), how))
        assertTrue((System.nanoTime() - t) / 1e6 < 3000)
    }

    // ---- on the board

    private fun pile() = listOf(
        note("a", 0f, 0f), note("b", 40f, 30f), note("c", 10f, 90f), note("d", 120f, 80f),
        item("p", ItemKind.Photo, 60f, 160f, 180f, 120f), arrow("l", "a", "p"),
    )

    @Test
    fun tryingLayoutsIsOneStepBack() {
        val e = editor(pile())
        val before = e.items
        e.pickAll(before.map { it.id })
        for (how in listOf(Tidy.Best, Tidy.Grid, Tidy.Row, Tidy.Type, Tidy.Flow, Tidy.Column)) e.arrange(how)
        assertEquals(Tidy.Column, e.arranged)
        e.arrangeSpace(40f)
        val last = e.items
        e.undo()
        assertEquals(before, e.items)
        assertNull(e.arranged)
        assertFalse(e.canUndo)
        e.redo()
        assertEquals(last, e.items)
        assertEquals(Tidy.Column, e.arranged)
        assertEquals(6, e.selectedIds.size)
    }

    @Test
    fun eachLayoutStartsFromWhereThingsWere() {
        val a = editor(pile()).also { it.pickAll(pile().map { i -> i.id }) }
        a.arrange(Tidy.Grid)
        val b = editor(pile()).also { it.pickAll(pile().map { i -> i.id }) }
        for (how in listOf(Tidy.Flow, Tidy.Row, Tidy.Column, Tidy.Grid)) b.arrange(how)
        assertEquals(a.items, b.items)
    }

    @Test
    fun aNewPickStartsANewStep() {
        val e = editor(pile())
        e.pickAll(e.items.map { it.id })
        e.arrange(Tidy.Grid)
        val first = e.items
        e.pickAll(listOf("a", "b", "c"))
        assertNull(e.arranged)
        e.arrange(Tidy.Column)
        e.undo()
        assertEquals(first, e.items)
        assertTrue(e.canUndo)
    }

    @Test
    fun spaceAndAcrossChangeTheGridThatShows() {
        val e = editor((0 until 6).map { note("n$it", 30f * (it % 3), 40f * (it / 3)) })
        e.pickAll(e.items.map { it.id })
        assertEquals(16f, e.arrangeGap, 0f)
        e.arrange(Tidy.Grid)
        e.arrangeColumns(2)
        assertEquals(2, e.arrangeAcross)
        assertEquals(2, e.items.map { it.x }.distinct().size)
        e.arrangeSpace(32f)
        assertEquals(2, e.arrangeAcross)
        val xs = e.items.map { it.x }.distinct().sorted()
        assertEquals(132f, xs[1] - xs[0], 0.01f)
        e.undo()
        assertFalse(e.canUndo)
        assertEquals(32f, e.arrangeGap, 0f)
    }

    @Test
    fun theViewBringsTheResultClearOfTheControls() {
        // The Fold's cover screen with the panel open, then its inner screen.
        for ((w, h) in listOf(475f to 751f, 933f to 704f)) for (how in listOf(Tidy.Row, Tidy.Column, Tidy.Grid)) {
            val e = editor((0 until 12).map { note("n$it", 90f * (it % 4), 70f * (it / 4)) }, w * 2, h * 2)
            e.insetRight = (if (w < 600) 216f else 392f) * 2
            e.pickAll(e.items.map { it.id })
            e.arrange(how)
            e.glide?.let(e::moveView)
            val b = e.extent()!!
            assertTrue(e.screenX(b[0]) >= 40f * 2 && e.screenX(b[2]) <= w * 2 - e.insetRight - 10f * 2)
            assertTrue(e.screenY(b[1]) >= 100f * 2 && e.screenY(b[3]) <= (h - 80f) * 2)
            // Nothing under the map in the bottom corner.
            assertTrue(e.screenX(b[0]) >= 180f * 2 || e.screenY(b[3]) <= (h - (if (w < 600) 208f else 236f)) * 2)
        }
    }

    @Test
    fun arrowsFollowAndTheMoveIsPlayed() {
        val e = editor(pile())
        e.pickAll(e.items.map { it.id })
        val was = e.items
        e.arrange(Tidy.Column)
        assertEquals(was, e.flight!!.from)
        val l = at(e.items, "l")
        val (ex, ey) = l.lineEnd()
        assertTrue(at(e.items, "p").covers(ex, ey, 10f))
        val f = e.flight
        e.undo()
        assertTrue(e.flight !== f)
        e.moveView(Camera())
        e.flight = null
        e.pickAll(listOf("a"))
        e.restyle { it.copy(color = 2) }
        e.undo()
        assertNull(e.flight)
    }

    // ---- picking by kind

    @Test
    fun aTapKeepsOneKindAndMoreTapsAddOthers() {
        val e = editor(pile())
        e.pickAll(e.items.map { it.id })
        assertEquals(listOf(PickKind.Sticky to 4, PickKind.Photo to 1, PickKind.Line to 1), e.pickKinds.map { it.kind to it.count })
        assertTrue(e.pickKinds.all { it.on })
        e.tapKind(PickKind.Sticky)
        assertEquals(setOf("a", "b", "c", "d"), e.selectedIds)
        assertEquals(listOf(true, false, false), e.pickKinds.map { it.on })
        e.tapKind(PickKind.Photo)
        assertEquals(setOf("a", "b", "c", "d", "p"), e.selectedIds)
        e.tapKind(PickKind.Sticky)
        assertEquals(setOf("p"), e.selectedIds)
        assertEquals(3, e.pickKinds.size)
        e.tapKind(PickKind.Photo)
        assertEquals(6, e.selectedIds.size)
    }

    @Test
    fun narrowingBringsOutWhatWasHidden() {
        val e = editor(listOf(note("a", 0f, 0f), item("p", ItemKind.Photo, 3000f, 0f)), 950f, 1502f)
        e.pickAll(listOf("a", "p"))
        e.tapKind(PickKind.Sticky)
        assertNull(e.glide)
        e.tapKind(PickKind.Photo)
        e.tapKind(PickKind.Photo)
        assertEquals(setOf("p"), e.selectedIds)
        e.moveView(e.glide!!)
        assertTrue(e.screenX(3000f) in 0f..950f)
    }

    @Test
    fun theBarForgetsWhenThePickChanges() {
        val e = editor(pile())
        e.pickAll(e.items.map { it.id })
        e.tapKind(PickKind.Sticky)
        e.pickAll(listOf("a", "b"))
        assertTrue(e.pickKinds.isEmpty())
        e.pickAll(listOf("a", "p"))
        assertEquals(2, e.pickKinds.size)
        e.select(null)
        assertTrue(e.pickKinds.isEmpty())
    }

    @Test
    fun aGroupIsAKindOfItsOwn() {
        val e = editor(listOf(note("a", 0f, 0f).copy(group = "g"), item("p", ItemKind.Photo, 40f, 0f).copy(group = "g"), note("b", 300f, 0f)))
        e.pickAll(listOf("a", "p", "b"))
        assertEquals(listOf(PickKind.Sticky to 1, PickKind.Group to 1), e.pickKinds.map { it.kind to it.count })
        e.tapKind(PickKind.Group)
        assertEquals(setOf("a", "p"), e.selectedIds)
        e.tapKind(PickKind.Sticky)
        assertEquals(3, e.selectedIds.size)
        // Everything is picked again, so a tap keeps only that kind.
        e.tapKind(PickKind.Sticky)
        assertEquals(setOf("b"), e.selectedIds)
        e.delete()
        assertTrue(e.pickKinds.isEmpty())
    }
}
