@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.emilioeh.cudo.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.googlefonts.Font as GoogleFontOf
import com.emilioeh.cudo.R
import kotlinx.coroutines.withTimeoutOrNull

/** One Google font: its family name and its kind (Sans, Serif, Display, Handwriting or Mono). */
data class FontEntry(val name: String, val category: String)

/**
 * Google fonts. A few come with the app so they work without a connection; any other is
 * downloaded by the phone the first time it's used and kept there. Boards store only the font's
 * name, so a restored board downloads its fonts again on its own.
 */
object Fonts {
    val categories = listOf("Sans", "Serif", "Display", "Handwriting", "Mono")

    /** The fonts that come with the app. */
    val builtIn = listOf("Inter", "Merriweather", "JetBrains Mono", "Caveat", "Permanent Marker")

    private val provider = GoogleFont.Provider(
        providerAuthority = "com.google.android.gms.fonts",
        providerPackage = "com.google.android.gms",
        certificates = R.array.com_google_android_gms_fonts_certs,
    )

    private val families = HashMap<String, FontFamily>()

    /** Goes up each time a downloaded font finishes loading, so the board draws again with it. */
    var generation by mutableIntStateOf(0)
        private set

    private val ready = HashSet<String>()

    fun family(name: String): FontFamily = synchronized(families) { families.getOrPut(name) { build(name) } }

    fun isBuiltIn(name: String) = name in builtIn

    private fun build(name: String): FontFamily = when (name) {
        "Inter" -> variable(R.font.inter)
        "Merriweather" -> variable(R.font.merriweather)
        "JetBrains Mono" -> variable(R.font.jetbrains_mono)
        "Caveat" -> variable(R.font.caveat)
        "Permanent Marker" -> FontFamily(Font(R.font.permanent_marker))
        else -> {
            // Best effort: a font without bold or italic gets its nearest style instead of failing.
            val font = GoogleFont(name, bestEffort = true)
            FontFamily(
                GoogleFontOf(font, provider, FontWeight.Normal),
                GoogleFontOf(font, provider, FontWeight.Medium),
                GoogleFontOf(font, provider, FontWeight.Bold),
                GoogleFontOf(font, provider, FontWeight.Normal, FontStyle.Italic),
                GoogleFontOf(font, provider, FontWeight.Bold, FontStyle.Italic),
            )
        }
    }

    private fun variable(res: Int) = FontFamily(
        listOf(400, 500, 700).map { w ->
            Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
        },
    )

    /**
     * Downloads [name] if it isn't on the phone yet. Returns false when it couldn't be loaded,
     * for example with no connection.
     */
    suspend fun load(name: String, resolver: FontFamily.Resolver): Boolean {
        if (isBuiltIn(name) || synchronized(ready) { name in ready }) return true
        val ok = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
            try {
                resolver.preload(family(name))
                true
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                false
            }
        } ?: false
        if (ok) {
            synchronized(ready) { ready += name }
            generation++
        }
        return ok
    }

    /** Loads every font in [names]; returns the ones that couldn't be loaded. */
    suspend fun loadAll(names: Collection<String>, resolver: FontFamily.Resolver): List<String> =
        names.filterNot { load(it, resolver) }

    @Volatile
    private var list: List<FontEntry>? = null

    /** Every Google font, A to Z. */
    fun all(context: Context): List<FontEntry> = list ?: synchronized(this) {
        list ?: context.assets.open("google_fonts.tsv").bufferedReader().useLines { lines ->
            lines.mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size >= 2 && parts[0].isNotBlank()) FontEntry(parts[0], parts[1]) else null
            }.toList()
        }.also { list = it }
    }

    /** Fonts matching [query] (any part of the name) in [category], or all of them. */
    fun search(all: List<FontEntry>, query: String, category: String?): List<FontEntry> {
        val q = query.trim()
        val found = all.filter { (category == null || it.category == category) && (q.isEmpty() || it.name.contains(q, ignoreCase = true)) }
        if (q.isEmpty()) return found
        // Built-in fonts first, then names that start with what was typed, then the rest A to Z.
        return found.sortedBy {
            when {
                isBuiltIn(it.name) -> 0
                it.name.startsWith(q, ignoreCase = true) -> 1
                else -> 2
            }
        }
    }

    private const val PREFS = "cudo_prefs"
    private const val RECENT = "recent_fonts"
    private const val RECENT_MAX = 8

    /** Fonts picked lately, newest first. */
    fun recent(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(RECENT, "")!!
            .split('\n').filter { it.isNotBlank() }

    fun remember(context: Context, name: String) {
        val list = (listOf(name) + recent(context).filter { it != name }).take(RECENT_MAX)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(RECENT, list.joinToString("\n")).apply()
    }

    private const val LOAD_TIMEOUT_MS = 20_000L
}
