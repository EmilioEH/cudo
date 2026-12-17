package com.emilioeh.cudo.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.emilioeh.cudo.edit.NewPhoto
import com.emilioeh.cudo.model.Collage
import com.emilioeh.cudo.model.CollageMath
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Makes a collage into one picture in a board's photos folder, using the full-size originals where
 * they were kept. Saves it at full size for exports, and a lighter copy for the board to draw.
 */
object Collager {
    /** The longer side of the full-size picture. */
    private const val FULL_SIDE = 4096f
    /** The longer side of the board's copy. */
    private const val SHOWN_SIDE = 1600.0

    /** Returns null if a photo can't be read or there isn't room; nothing is left behind then. */
    fun make(dir: File, collage: Collage): NewPhoto? {
        val cells = collage.shown
        if (cells.isEmpty()) return null
        val (fw, fh) = CollageMath.size(collage.shape, FULL_SIDE)
        val w = fw.roundToInt()
        val h = fh.roundToInt()
        val name = UUID.randomUUID().toString()
        val full = File(dir, "$name${BoardStore.ORIGINAL_MARK}.jpg")
        val shown = File(dir, "$name.jpg")
        var out: Bitmap? = null
        try {
            out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(collage.background.toInt())
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            val rects = CollageMath.cells(collage.layoutKind, w.toFloat(), h.toFloat(), collage.gap)
            val radius = collage.corner * min(w, h)
            cells.forEachIndexed { i, cell ->
                val r = rects[i]
                val cw = r[2] - r[0]
                val ch = r[3] - r[1]
                if (cw < 1f || ch < 1f) return@forEachIndexed
                val file = Stitcher.sourceFile(dir, cell.src)
                val (pw, ph) = PhotoFiles.size(file) ?: return null
                val part = CollageMath.source(cell, pw.toFloat(), ph.toFloat(), cw, ch)
                // Shrink while reading when the part that shows is much bigger than its cell.
                val partW = (part[2] - part[0]) * pw
                val partH = (part[3] - part[1]) * ph
                var sample = 1
                while (partW / (sample * 2) >= cw && partH / (sample * 2) >= ch) sample *= 2
                val sw = pw / sample
                val sh = ph / sample
                val crop = Rect(
                    (part[0] * sw).roundToInt().coerceIn(0, sw - 1),
                    (part[1] * sh).roundToInt().coerceIn(0, sh - 1),
                    (part[2] * sw).roundToInt().coerceIn(1, sw),
                    (part[3] * sh).roundToInt().coerceIn(1, sh),
                )
                if (crop.width() < 1 || crop.height() < 1) return null
                val picture = PhotoFiles.decode(file, sample, crop) ?: return null
                try {
                    canvas.save()
                    val box = RectF(r[0], r[1], r[2], r[3])
                    if (radius > 0f) {
                        val rr = min(radius, min(cw, ch) / 2)
                        canvas.clipPath(Path().apply { addRoundRect(box, rr, rr, Path.Direction.CW) })
                    } else {
                        canvas.clipRect(box)
                    }
                    canvas.drawBitmap(picture, null, box, paint)
                    canvas.restore()
                } finally {
                    picture.recycle()
                }
            }
            save(out, full)
            val scale = SHOWN_SIDE / max(w, h)
            val small = Bitmap.createScaledBitmap(out, max(1, (w * scale).roundToInt()), max(1, (h * scale).roundToInt()), true)
            try {
                save(small, shown)
                return NewPhoto(shown.name, small.width, small.height)
            } finally {
                small.recycle()
            }
        } catch (e: Exception) {
            full.delete()
            shown.delete()
            return null
        } catch (e: OutOfMemoryError) {
            full.delete()
            shown.delete()
            return null
        } finally {
            out?.recycle()
        }
    }

    private fun save(bitmap: Bitmap, file: File) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        // Photos keep well as JPEG, and it's much quicker and smaller than PNG at this size.
        tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        if (!tmp.renameTo(file)) {
            tmp.delete()
            throw IllegalStateException("Couldn't save the collage")
        }
    }
}
