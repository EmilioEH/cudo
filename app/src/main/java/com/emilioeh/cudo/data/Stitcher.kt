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
    /** The board's copy is at most this wide, and at most [SHOWN_PIXELS] pixels. */
    private const val SHOWN_WIDTH = 1080
    private const val SHOWN_PIXELS = 16_000_000L

    /** The best file for a part: its kept original if there is one, else the board's copy. */
    fun sourceFile(dir: File, src: String): File {
        val stem = src.substringBefore('.')
        return dir.listFiles()?.firstOrNull { it.name.startsWith(stem + BoardStore.ORIGINAL_MARK) } ?: File(dir, src)
    }

    /** Returns null if a screenshot can't be read or there isn't room; nothing is left behind then. */
    fun stitch(dir: File, parts: List<StitchPart>): NewPhoto? {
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
            val width = StitchMath.width(parts, sizes, MAX_PIXELS)
            val heights = StitchMath.heights(parts, sizes, width)
            out = Bitmap.createBitmap(width, heights.sum(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            var y = 0
            parts.forEachIndexed { i, part ->
                val (w, h) = sizes[i]
                // Shrink while reading when the picture is much wider than the result.
                var sample = 1
                while (w / (sample * 2) >= width) sample *= 2
                val picture = BitmapFactory.decodeFile(files[i].path, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: return null
                try {
                    val ph = picture.height
                    val from = Rect(0, (part.top * ph).roundToInt(), picture.width, (part.bottom * ph).roundToInt().coerceAtLeast((part.top * ph).roundToInt() + 1))
                    canvas.drawBitmap(picture, from, Rect(0, y, width, y + heights[i]), paint)
                } finally {
                    picture.recycle()
                }
                y += heights[i]
                if (h <= 0) return null
            }
            save(out, full)
            val scale = minOf(1.0, SHOWN_WIDTH.toDouble() / width, kotlin.math.sqrt(SHOWN_PIXELS.toDouble() / (width.toDouble() * out.height)))
            if (scale < 1.0) {
                val small = Bitmap.createScaledBitmap(out, max(1, (width * scale).roundToInt()), max(1, (out.height * scale).roundToInt()), true)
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
