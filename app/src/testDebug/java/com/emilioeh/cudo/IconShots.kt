package com.emilioeh.cudo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Cudo's app icon drawn the way a launcher shows it: the whole 108 dp layer, a round crop, a
 * rounded-square crop, and the one-color layer on a light wallpaper color, at large and small sizes.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class IconShots {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** The layers at [px] for the full 108 dp, so the launcher's 72 dp middle is px * 2 / 3. */
    private fun layers(px: Int, mono: Boolean): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        if (mono) {
            c.drawColor(Color.rgb(0xDA, 0xD3, 0xFF))
            val m = ContextCompat.getDrawable(context, R.drawable.ic_launcher_mono)!!
            m.setBounds(0, 0, px, px)
            m.colorFilter = PorterDuffColorFilter(Color.rgb(0x2B, 0x22, 0x5E), PorterDuff.Mode.SRC_IN)
            m.draw(c)
        } else {
            for (id in listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
                val d = ContextCompat.getDrawable(context, id)!!
                d.setBounds(0, 0, px, px)
                d.draw(c)
            }
        }
        return b
    }

    /** The middle 72 dp of the layers, cut to a circle or a rounded square, [size] pixels wide. */
    private fun crop(full: Bitmap, size: Int, round: Boolean): Bitmap {
        val inner = full.width * 72 / 108
        val off = (full.width - inner) / 2
        val mid = Bitmap.createScaledBitmap(Bitmap.createBitmap(full, off, off, inner, inner), size, size, true)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = RectF(0f, 0f, size.toFloat(), size.toFloat())
        if (round) c.drawOval(r, p) else c.drawRoundRect(r, size * 0.24f, size * 0.24f, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(mid, 0f, 0f, p)
        return out
    }

    @Test fun iconSheet() {
        val full = layers(648, mono = false)
        val mono = layers(648, mono = true)
        val sizes = listOf(288, 144, 72, 36)
        val w = 648 + 24 + sizes.sumOf { it + 16 } * 2 + 200
        val sheet = Bitmap.createBitmap(w, 700, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(Color.rgb(0xEE, 0xED, 0xF2))
        c.drawBitmap(full, 0f, 0f, null)
        // The launcher's safe circle (66 dp) and its 72 dp crop, drawn over the full layer.
        val guide = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.argb(160, 255, 80, 80) }
        c.drawCircle(324f, 324f, 648f * 33 / 108, guide)
        c.drawRect(108f, 108f, 540f, 540f, guide)
        var x = 672f
        for (round in listOf(true, false)) {
            var y = 0f
            for (s in sizes) {
                c.drawBitmap(crop(full, s, round), x, y, null)
                y += s + 16
            }
            x += sizes.first() + 16
        }
        var y = 0f
        for (s in sizes.take(2)) {
            c.drawBitmap(crop(mono, s, round = false), x, y, null)
            y += s + 16
        }
        val dir = File("build/outputs/roborazzi").apply { mkdirs() }
        dir.resolve("icon-sheet.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // Everything drawn sits inside the safe circle, so no launcher shape cuts it.
        var outside = 0
        for (py in 0 until 648 step 2) for (px in 0 until 648 step 2) {
            val dx = px - 324f; val dy = py - 324f
            if (dx * dx + dy * dy > (648f * 33 / 108) * (648f * 33 / 108) && full.getPixel(px, py) != Color.rgb(0x11, 0x11, 0x1D)) outside++
        }
        assertTrue("pixels outside the safe circle: $outside", outside < 40)
    }
}
