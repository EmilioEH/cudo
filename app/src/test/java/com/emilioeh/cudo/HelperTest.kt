package com.emilioeh.cudo

import com.emilioeh.cudo.helper.CollageSuggest
import com.emilioeh.cudo.helper.HelperLayout
import com.emilioeh.cudo.helper.HelperPrompts
import com.emilioeh.cudo.helper.PhotoInfo
import com.emilioeh.cudo.model.CollageCell
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelperTest {
    @Test fun readsJsonInsideWordsAndFences() {
        val a = HelperPrompts.extract("Sure! ```json\n{\"groups\":[{\"name\":\"A {x}\",\"notes\":[1]}]}\n``` done")
        assertNotNull(a)
        val g = HelperPrompts.parseSort("```{\"groups\":[{\"name\":\"Pricing\",\"notes\":[2,3]},{\"name\":\"Bugs\",\"notes\":[3,1]}]}```", 4)!!
        assertEquals(listOf("Pricing" to listOf(1, 2), "Bugs" to listOf(0), "Other" to listOf(3)), g)
        assertNull(HelperPrompts.parseSort("no idea", 3))
    }

    @Test fun fillNeedsOneValuePerItem() {
        assertEquals(listOf("a", "b"), HelperPrompts.parseFill("[\"a\",\"b\",\"c\"]", 2))
        assertNull(HelperPrompts.parseFill("[\"a\"]", 2))
        assertEquals(listOf("One", "Two", "Three"), HelperPrompts.parseNames("Here: [\"One\", \"Two\", \"Three\", \"Four\"]"))
    }

    @Test fun summaryText() {
        val s = HelperPrompts.parseSummary("{\"themes\":[\"Slow sign-in\"],\"decided\":[],\"next\":[\"Fix login\"]}")!!
        assertEquals("Summary\n\nThemes\n• Slow sign-in\n\nNext steps\n• Fix login", s.asText())
    }

    @Test fun sortingMakesTintedAreasInsideTheFrameThatGrows() {
        var n = 0
        val frame = Item("f", ItemKind.Frame, 0f, 0f, 400f, 400f, title = "Kickoff")
        val notes = (0 until 5).map { Item("n$it", ItemKind.Sticky, -100f + it * 40f, -100f + it * 30f, 110f, 110f, rotation = 3f, text = "note $it", group = "g") }
        val (after, areas) = HelperLayout.sort(listOf(frame) + notes, listOf("A" to listOf("n0", "n1", "n2", "n3"), "B" to listOf("n4")), { "new${n++}" })
        assertEquals(2, areas.size)
        val byId = after.associateBy { it.id }
        val a = byId.getValue(areas[0])
        assertEquals("A", a.title)
        assertTrue(a.fillArgb == HelperLayout.TINTS[0])
        // Every note sits upright inside its area, out of its old group.
        for (id in listOf("n0", "n1", "n2", "n3")) {
            val it = byId.getValue(id)
            assertTrue(a.covers(it.x, it.y))
            assertEquals(0f, it.rotation)
            assertEquals("", it.group)
        }
        // The frame still holds everything, and the areas are drawn behind the notes.
        val f = byId.getValue("f")
        for (it in after) if (it.id != "f") assertTrue(f.covers(it.x, it.y))
        assertTrue(after.indexOfFirst { it.id == areas[0] } < after.indexOfFirst { it.id == "n0" })
        assertTrue(after.indexOfFirst { it.id == "f" } < after.indexOfFirst { it.id == areas[0] })
    }

    @Test fun collageKeepsTheFaceInViewAndPicksADarkBackgroundForDarkPhotos() {
        // A tall photo with a face near its top, in a wide space: the view slides up to the face.
        val cell = CollageSuggest.focus(CollageCell("a"), PhotoInfo(600, 900, listOf(floatArrayOf(0.4f, 0.1f, 0.6f, 0.25f))), 300f, 150f)
        assertTrue(cell.panY < -0.6f)
        val bg = CollageSuggest.background(listOf(PhotoInfo(1, 1, color = 0xFF101418)), listOf(0xFFFFFFFF, 0xFF2B2F36, 0xFF000000), 0xFFFFFFFF)
        assertEquals(0xFF2B2F36, bg)
        // A tall photo goes in the tall space of a two-across layout set side by side.
        val (layout, order) = CollageSuggest.bestFit(com.emilioeh.cudo.model.Collage.of(listOf("w", "t")), listOf(PhotoInfo(900, 600), PhotoInfo(600, 900)))
        assertEquals(2, order.size)
        assertTrue(layout.count == 2)
    }

    @org.junit.Test fun namesWithoutJson() {
        val got = com.emilioeh.cudo.helper.HelperPrompts.parseNames("Here are some ideas:\n1. Undo bug\n2. \"Screen notes\"\n- Fix list")
        org.junit.Assert.assertEquals(listOf("Undo bug", "Screen notes", "Fix list"), got)
    }

    @org.junit.Test fun countedKinds() {
        org.junit.Assert.assertEquals("2 photos and a drawing", com.emilioeh.cudo.helper.HelperPrompts.counted(listOf("photo", "drawing", "photo")))
    }

    @org.junit.Test fun namesFromObjectSkipVague() {
        val got = com.emilioeh.cudo.helper.HelperPrompts.parseNames("{\"about\":\"Undo button notes\",\"names\":[\"Visual collection\",\"Undo button feedback\",\"Toolbar fixes\",\"Creative space\"]}")
        org.junit.Assert.assertEquals(listOf("Undo button feedback", "Toolbar fixes", "Visual collection"), got)
    }

    // Raw answers from the real Gemma 4 E2B (see cudo-review/helper-probe), and what the chips must show.
    @org.junit.Test fun realAnswersFencedObject() {
        val raw = "```json\n{\n  \"about\": \"This frame seems to be a sketch or wireframe for an application interface, possibly showing a flow or interaction.\",\n  \"names\": [\n    \"App navigation flow\",\n    \"User interaction path\",\n    \"Screen transition sketch\"\n  ]\n}\n```"
        org.junit.Assert.assertEquals(listOf("App navigation flow", "User interaction path", "Screen transition sketch"), com.emilioeh.cudo.helper.HelperPrompts.parseNames(raw))
    }

    @org.junit.Test fun realAnswersFencedArray() {
        val raw = "```json\n[\n  \"App interface screens\",\n  \"Hand drawn connection\",\n  \"Interaction flow diagram\"\n]\n```"
        org.junit.Assert.assertEquals(listOf("App interface screens", "Hand drawn connection", "Interaction flow diagram"), com.emilioeh.cudo.helper.HelperPrompts.parseNames(raw))
    }

    @org.junit.Test fun realAnswersLines() {
        val raw = "Screen issue fix\nApp error message\nImage dropping failure"
        org.junit.Assert.assertEquals(listOf("Screen issue fix", "App error message", "Image dropping failure"), com.emilioeh.cudo.helper.HelperPrompts.parseNames(raw))
    }

    // What the phone showed in 0.1.86: never "json" or a brace again.
    @org.junit.Test fun brokenJsonGivesNoJunk() {
        val raw = "```json\n{\n  \"about\": \"Two app screenshots with red circles around the undo button and an arrow to a message.\",\n  \"names\": [\"Undo button feedback\", \"Drop error notes\",\n}\n```"
        val got = com.emilioeh.cudo.helper.HelperPrompts.parseNames(raw)
        org.junit.Assert.assertFalse(got.any { it.equals("json", true) || it.any { c -> c in "{}[]" } })
        org.junit.Assert.assertEquals(listOf("Undo button feedback", "Drop error notes"), got)
    }

    @org.junit.Test fun onlyAboutGivesNothing() {
        val raw = "```json\n{\n  \"about\": \"Two app screenshots with red marks.\"\n}\n```"
        org.junit.Assert.assertEquals(emptyList<String>(), com.emilioeh.cudo.helper.HelperPrompts.parseNames(raw))
    }
}
