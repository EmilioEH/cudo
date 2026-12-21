package com.emilioeh.cudo.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.emilioeh.cudo.edit.NewPhoto
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Brings photos from the phone into a board's photos folder. The original is kept untouched for
 * exports later, and a smaller copy (at most [MAX_EDGE] pixels on its long side) is what the
 * board draws. The copy is turned the right way up, as the camera meant it.
 */
class PhotoImporter(private val resolver: ContentResolver) {
    /** The longest side of the board's copy, in pixels: the photo sharpness setting. */
    @Volatile var maxEdge: Int = MAX_EDGE

    /** Copies one photo in. Returns null if it can't be read; nothing is left behind then. */
    fun import(uri: Uri, dir: File): NewPhoto? {
        dir.mkdirs()
        val name = UUID.randomUUID().toString()
        val type = resolver.getType(uri).orEmpty().lowercase()
        val ext = when {
            "png" in type -> "png"
            "webp" in type -> "webp"
            "heic" in type || "heif" in type -> "heic"
            "gif" in type -> "gif"
            else -> "jpg"
        }
        val original = File(dir, "$name${BoardStore.ORIGINAL_MARK}.$ext")
        var shown: File? = null
        try {
            val input = resolver.openInputStream(uri) ?: return null
            input.use { inp -> original.outputStream().use { inp.copyTo(it) } }
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(original)) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val scale = min(1f, maxEdge / max(1, max(w, h)).toFloat())
                if (scale < 1f) decoder.setTargetSize(max(1, (w * scale).roundToInt()), max(1, (h * scale).roundToInt()))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            try {
                // Screenshots and pictures with see-through parts stay sharp as PNG.
                val png = bitmap.hasAlpha() || ext == "png"
                val file = File(dir, "$name." + if (png) "png" else "jpg")
                shown = file
                val tmp = File(dir, "${file.name}.tmp")
                tmp.outputStream().use { out ->
                    bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, out)
                }
                if (!tmp.renameTo(file)) {
                    tmp.delete()
                    throw IllegalStateException("Couldn't save the photo")
                }
                return NewPhoto(file.name, bitmap.width, bitmap.height)
            } finally {
                bitmap.recycle()
            }
        } catch (e: Exception) {
            original.delete()
            shown?.delete()
            return null
        }
    }

    companion object {
        const val MAX_EDGE = 2048
    }
}
