@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.emilioeh.cudo.ui

import android.content.Context
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import com.emilioeh.cudo.R

/** One icon: its letter in the icon font and its names, like "home". */
data class Symbol(val char: String, val names: List<String>) {
    val name get() = names.first()

    /** The same icon, with [lead] as the name it shows. */
    fun named(lead: String) = if (lead == name || lead !in names) this else copy(names = listOf(lead) + (names - lead))

    /** The name in plain words: "arrow_forward" reads "arrow forward". */
    val label get() = name.replace('_', ' ')
}

/** The rounded icon set that comes with the app, outlined or filled. */
object Symbols {
    val outlined = FontFamily(
        Font(R.font.material_symbols_rounded, variationSettings = FontVariation.Settings(FontVariation.Setting("FILL", 0f))),
    )
    val filled = FontFamily(
        Font(R.font.material_symbols_rounded, variationSettings = FontVariation.Settings(FontVariation.Setting("FILL", 1f))),
    )

    fun family(filled: Boolean) = if (filled) this.filled else outlined

    /** The ones shown first, before any search. */
    val common = listOf(
        "home", "search", "settings", "person", "group", "favorite", "star", "check_circle", "cancel", "add",
        "delete", "edit", "menu", "close", "arrow_forward", "arrow_back", "arrow_upward", "arrow_downward",
        "chevron_right", "more_vert", "share", "mail", "call", "chat", "notifications", "calendar_month",
        "schedule", "photo_camera", "image", "mic", "play_arrow", "pause", "stop", "skip_next", "volume_up",
        "music_note", "headphones", "shopping_cart", "lock", "visibility", "thumb_up", "thumb_down", "info",
        "warning", "error", "help", "location_on", "map", "cloud", "download", "upload", "wifi",
        "battery_full", "bolt", "lightbulb", "flag", "bookmark", "account_circle", "filter_list", "sort",
        "refresh", "link", "attach_file", "send", "bar_chart", "trending_up", "credit_card", "home_work",
    )

    @Volatile
    private var list: List<Symbol>? = null

    /** Every icon, in the icon font's order. */
    fun all(context: Context): List<Symbol> = list ?: synchronized(this) {
        list ?: context.assets.open("material_symbols.txt").bufferedReader().useLines { lines ->
            lines.mapNotNull { line ->
                val parts = line.trim().split(' ')
                if (parts.size < 2) return@mapNotNull null
                val code = parts[0].toIntOrNull(16) ?: return@mapNotNull null
                // The shortest name is usually the plain one, like "star" rather than "grade".
                Symbol(String(Character.toChars(code)), parts.drop(1).sortedBy { it.length })
            }.toList()
        }.also { list = it }
    }

    /** The common icons first, then the rest; or with a [query], the icons whose names match. */
    fun search(all: List<Symbol>, query: String): List<Symbol> {
        val words = query.trim().lowercase().split(Regex("[\\s_]+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return all
        val hits = all.mapNotNull { s ->
            // Show each icon by the name that matched, so searching "person" never shows "perm identity".
            val match = s.names.firstOrNull { n -> words.all { w -> n.contains(w) } } ?: return@mapNotNull null
            s.named(match)
        }
        // Names that start with the search come first.
        return hits.sortedBy { s -> if (s.name.startsWith(words.first())) 0 else 1 }
    }

    fun commonOf(all: List<Symbol>): List<Symbol> {
        val byName = HashMap<String, Symbol>()
        for (s in all) for (n in s.names) byName.putIfAbsent(n, s)
        return common.mapNotNull { n -> byName[n]?.named(n) }.distinctBy { it.char }
    }
}
