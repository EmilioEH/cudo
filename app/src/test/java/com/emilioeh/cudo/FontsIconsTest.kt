package com.emilioeh.cudo

import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.ui.FontEntry
import com.emilioeh.cudo.ui.Fonts
import com.emilioeh.cudo.ui.Symbol
import com.emilioeh.cudo.ui.Symbols
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FontsIconsTest {
    private val fonts = listOf(
        FontEntry("Inter", "Sans"),
        FontEntry("JetBrains Mono", "Mono"),
        FontEntry("Roboto Mono", "Mono"),
        FontEntry("Caveat", "Handwriting"),
    )

    @Test fun fontSearchMatchesAnyPartOfTheName() {
        assertEquals(listOf("JetBrains Mono", "Roboto Mono"), Fonts.search(fonts, "mono", null).map { it.name })
        assertEquals(listOf("Caveat"), Fonts.search(fonts, "", "Handwriting").map { it.name })
        assertEquals(emptyList<FontEntry>(), Fonts.search(fonts, "mono", "Sans"))
        assertEquals(4, Fonts.search(fonts, "  ", null).size)
    }

    @Test fun fontSearchPutsBuiltInFontsFirst() {
        val list = listOf(FontEntry("Azeret Mono", "Mono"), FontEntry("Mono Plus", "Mono"), FontEntry("JetBrains Mono", "Mono"))
        assertEquals(listOf("JetBrains Mono", "Mono Plus", "Azeret Mono"), Fonts.search(list, "mono", null).map { it.name })
    }

    private val icons = listOf(
        Symbol("a", listOf("home", "home_filled")),
        Symbol("b", listOf("arrow_forward")),
        Symbol("c", listOf("trending_up")),
        Symbol("d", listOf("search")),
    )

    @Test fun iconSearchTakesWordsInAnyForm() {
        assertEquals(listOf("arrow_forward"), Symbols.search(icons, "arrow forward").map { it.name })
        assertEquals(listOf("arrow_forward"), Symbols.search(icons, "Arrow_Forward").map { it.name })
        assertEquals(listOf("home_filled"), Symbols.search(icons, "home fill").map { it.name })
        assertEquals(4, Symbols.search(icons, "").size)
    }

    @Test fun iconSearchPutsNamesThatStartWithTheWordFirst() {
        val list = listOf(Symbol("x", listOf("app_settings")), Symbol("y", listOf("settings")))
        assertEquals(listOf("settings", "app_settings"), Symbols.search(list, "sett").map { it.name })
    }

    @Test fun commonIconsKeepTheirOrderAndSkipMissingOnes() {
        assertEquals(listOf("home", "search", "arrow_forward", "trending_up"), Symbols.commonOf(icons).map { it.name })
    }

    @Test fun iconsShowTheNameYouLookedFor() {
        val star = listOf(Symbol("s", listOf("grade", "star")))
        assertEquals("star", Symbols.search(star, "star").single().name)
        assertEquals("grade", Symbols.search(star, "grade").single().name)
        assertEquals("star", Symbols.commonOf(star).single().name)
    }

    @Test fun iconLabelReadsAsWords() {
        assertEquals("arrow forward", Symbol("b", listOf("arrow_forward")).label)
    }

    @Test fun fontNameAndIconSurviveSaving() {
        val json = Json { ignoreUnknownKeys = true }
        val text = Item("t", ItemKind.Text, 0f, 0f, 100f, 30f, text = "Hi", fontName = "Lobster")
        val icon = Item("i", ItemKind.Icon, 0f, 0f, 96f, 96f, text = "\uE9B2", glyph = "home", filled = true)
        assertEquals(text, json.decodeFromString(Item.serializer(), json.encodeToString(Item.serializer(), text)))
        assertEquals(icon, json.decodeFromString(Item.serializer(), json.encodeToString(Item.serializer(), icon)))
        // Boards saved before fonts and icons open as before.
        val old = json.decodeFromString(Item.serializer(), """{"id":"o","kind":"Text","x":0,"y":0,"w":10,"h":10}""")
        assertEquals("", old.fontName)
        assertEquals("", old.glyph)
    }

    @Test fun iconsTakeTheirColorFromTheTextColor() {
        val icon = Item("i", ItemKind.Icon, 0f, 0f, 96f, 96f, text = "\uE9B2", glyph = "home")
        val red = icon.withMainColor(0xFFF03E3E)
        assertEquals(0xFFF03E3E, red.inkColor)
        assertEquals(0xFFF03E3E, red.mainColor)
        assertTrue(!icon.hasCorners)
    }

    @Test fun iconsStaySquareWhenSized() {
        val icon = Item("i", ItemKind.Icon, 0f, 0f, 96f, 96f, text = "\uE9B2", glyph = "home")
        // Drag the bottom-right corner much further right than down.
        val big = icon.resizeCorner(1, 1, 200f, 60f)
        assertEquals(big.w, big.h, 0.01f)
    }
}
