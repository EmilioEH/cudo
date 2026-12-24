package com.emilioeh.cudo.helper

import android.content.Context

/**
 * The screens this phone has shown Cudo on, with the height of the status bar on each, so the
 * helper can hide the status bar in screenshots taken on this phone. Otherwise the model reads
 * the time and the weather there (like "Heavy Rain forecast") and names the picture after them.
 */
object PhoneScreens {
    private const val PREFS = "cudo_helper"
    private const val KEY = "phone_screens"

    /** One screen: its size in pixels, portrait way up, and the status bar's height in pixels. */
    data class Screen(val short: Int, val long: Int, val bar: Int)

    fun parse(saved: Set<String>): List<Screen> = saved.mapNotNull { s ->
        val p = s.split('x').mapNotNull { it.toIntOrNull() }
        if (p.size == 3 && p.all { it > 0 }) Screen(minOf(p[0], p[1]), maxOf(p[0], p[1]), p[2]) else null
    }

    /** Remembers the screen Cudo is showing on now. */
    fun record(context: Context, width: Int, height: Int, bar: Int) {
        if (width <= 0 || height <= 0 || bar <= 0) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = prefs.getStringSet(KEY, emptySet()).orEmpty()
        val line = "${minOf(width, height)}x${maxOf(width, height)}x$bar"
        if (line !in now) prefs.edit().putStringSet(KEY, now + line).apply()
    }

    fun known(context: Context): List<Screen> =
        parse(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(KEY, emptySet()).orEmpty())

    /**
     * The share of a picture's height that is the status bar, when the picture is a screenshot
     * from one of [screens]: the same size, or the same shape scaled down. Null for other pictures.
     */
    fun barShare(width: Int, height: Int, screens: List<Screen>): Float? {
        if (width <= 0 || height <= 0) return null
        val portrait = height >= width
        for (s in screens) {
            val w = if (portrait) s.short else s.long
            val h = if (portrait) s.long else s.short
            val exact = width == w && height == h
            val scaled = width <= w && kotlin.math.abs(width.toFloat() / height - w.toFloat() / h) < 0.002f * (w.toFloat() / h)
            if (exact || scaled) return s.bar.toFloat() / h
        }
        return null
    }
}
