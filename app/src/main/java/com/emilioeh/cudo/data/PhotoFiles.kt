package com.emilioeh.cudo.data

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Rect
import java.io.File

/**
 * Reads a board's kept photo files the right way up. Originals are kept exactly as they came from
 * the phone, so a camera photo may be stored sideways with a note saying which way to turn it;
 * the phone's own decoder follows that note, where the older one doesn't.
 */
object PhotoFiles {
    private class Stop : RuntimeException()

    /** The picture's width and height as it should show, or null if it can't be read. */
    fun size(file: File): Pair<Int, Int>? {
        var found: Pair<Int, Int>? = null
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { _, info, _ ->
                found = info.size.width to info.size.height
                throw Stop()
            }
        } catch (e: Exception) {
            // Stopped once the size was known, or the file can't be read.
        }
        return found?.takeIf { it.first > 0 && it.second > 0 }
    }

    /** The picture shrunk by [sample], then cut to [crop] (in the shrunk picture's pixels) if given. */
    fun decode(file: File, sample: Int = 1, crop: Rect? = null): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            if (sample > 1) decoder.setTargetSampleSize(sample)
            if (crop != null) decoder.crop = crop
        }
    } catch (e: Exception) {
        null
    }

    /** [bitmap] turned clockwise a quarter at a time; the old one is recycled when a new one is made. */
    fun turned(bitmap: Bitmap, turns: Int): Bitmap {
        val q = Math.floorMod(turns, 4)
        if (q == 0) return bitmap
        val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(90f * q) }, true)
        if (out !== bitmap) bitmap.recycle()
        return out
    }
}
