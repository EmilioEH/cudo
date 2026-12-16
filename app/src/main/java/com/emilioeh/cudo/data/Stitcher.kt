package com.emilioeh.cudo.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.emilioeh.cudo.edit.NewPhoto
import com.emilioeh.cudo.model.StitchMath
import com.emilioeh.cudo.model.StitchPart
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Joins screenshots into one tall picture in a board's photos folder: each one as wide as the
 * widest, trimmed as its [StitchPart] says, one under the next. Uses the full-size originals
 * where they were kept, saves the result at full size for exports, and a lighter copy for the
 * board to draw.
 */
object Stitcher {
    /** The biggest the full-size picture gets. Past this it's made narrower. */
    private const val MAX_PIXELS = 40_000_000L
    /** The board's copy is at most this wide (or tall, across), and at most [SHOWN_PIXELS] pixels. */
    private const val SHOWN_SIDE = 1080.0
    private const val SHOWN_PIXELS = 16_000_000.0

    /** The best file for a part: its kept original if there is one, else the board's copy. */
    fun sourceFile(dir: File, src: String): File {
        val stem = src.substringBefore('.')
        return dir.listFiles()?.firstOrNull { it.name.startsWith(stem + BoardStore.ORIGINAL_MARK) } ?: File(dir, src)
    }

    /**
     * Returns null if a screenshot can't be read or there isn't room; nothing is left behind then.
     * [across] puts the screenshots side by side, all as tall as the tallest, instead of one under
     * the next.
     */
    fun stitch(dir: File, parts: List<StitchPart>, across: Boolean = false): NewPhoto? {
        if (parts.isEmpty()) return null
        val files = parts.map { sourceFile(dir, it.src) }
        val sizes = files.map { f ->
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            o.outWidth to o.outHeight
        }
        if (sizes.any { it.first <= 0 || it.second <= 0 }) return null
        val name = UUID.randomUUID().toString()
        val full = File(dir, "$name${BoardStore.ORIGINAL_MARK}.png")
        val shown = File(dir, "$name.png")
        var out: Bitmap? = null
        try {
            val side = StitchMath.side(parts, sizes, MAX_PIXELS, across)
            val lengths = StitchMath.lengths(parts, sizes, side, across)
            out = if (across) {
                Bitmap.createBitmap(lengths.sum(), side, Bitmap.Config.ARGB_8888)
            } else {
                Bitmap.createBitmap(side, lengths.sum(), Bitmap.Config.ARGB_8888)
            }
            val canvas = Canvas(out)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            var at = 0
            parts.forEachIndexed { i, part ->
                val other = if (across) sizes[i].second else sizes[i].first
                // Shrink while reading when the picture is much bigger than the result.
                var sample = 1
                while (other / (sample * 2) >= side) sample *= 2
                val picture = BitmapFactory.decodeFile(files[i].path, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: return null
                try {
                    val along = if (across) picture.width else picture.height
                    val from0 = (part.start * along).roundToInt()
                    val from1 = (part.end * along).roundToInt().coerceAtLeast(from0 + 1)
                    if (across) {
                        canvas.drawBitmap(picture, Rect(from0, 0, from1, picture.height), Rect(at, 0, at + lengths[i], side), paint)
                    } else {
                        canvas.drawBitmap(picture, Rect(0, from0, picture.width, from1), Rect(0, at, side, at + lengths[i]), paint)
                    }
                } finally {
                    picture.recycle()
                }
                at += lengths[i]
            }
            save(out, full)
            val w = out.width.toDouble()
            val h = out.height.toDouble()
            // The board's copy: no side past SHOWN_SIDE across the stitch, and no more than SHOWN_PIXELS.
            val scale = minOf(1.0, SHOWN_SIDE / (if (across) h else w), kotlin.math.sqrt(SHOWN_PIXELS / (w * h)))
            if (scale < 1.0) {
                val small = Bitmap.createScaledBitmap(out, max(1, (w * scale).roundToInt()), max(1, (h * scale).roundToInt()), true)
                try {
                    save(small, shown)
                    return NewPhoto(shown.name, small.width, small.height)
                } finally {
                    small.recycle()
                }
            }
            full.copyTo(shown, overwrite = true)
            return NewPhoto(shown.name, out.width, out.height)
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
        tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!tmp.renameTo(file)) {
            tmp.delete()
            throw IllegalStateException("Couldn't save the stitched picture")
        }
    }
}
