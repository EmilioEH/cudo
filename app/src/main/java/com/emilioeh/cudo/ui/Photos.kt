package com.emilioeh.cudo.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** Gives the board its pictures. Returns null while a picture is still loading. */
interface PhotoSource {
    /**
     * The picture in [src]. [need] is about how many screen pixels the whole picture spans along
     * its longer side right now, so a small copy can do while it shows small; 0 asks for full size.
     */
    fun bitmap(src: String, need: Int = 0): ImageBitmap?

    /** Goes up each time a picture finishes loading, so the board draws again. */
    val version: Int
}

/**
 * How many times to shrink a picture whose longer side is [longest] pixels so it still has at
 * least [need] pixels: 1, 2, 4 and so on. Steps of two keep the copies few, and the picture is
 * never shrunk below what the screen shows.
 */
fun shrinkStep(longest: Int, need: Int): Int {
    if (need <= 0 || longest <= 0) return 1
    var step = 1
    while (step < MAX_SHRINK && longest / (step * 2) >= need) step *= 2
    return step
}

private const val MAX_SHRINK = 32

/**
 * Loads a board's photos from its folder in the background and keeps the recent ones in memory.
 *
 * Each photo loads only as large as it shows on screen, and only once something draws it, so a
 * board full of screenshots stays light. Zooming in loads a sharper copy; until it's ready the
 * nearest copy already in memory shows.
 */
@Stable
class PhotoLibrary(private val dir: File, private val scope: CoroutineScope) : PhotoSource {
    override var version by mutableIntStateOf(0)
        private set

    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 4).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().byteCount
    }
    /** Each photo's longer side in pixels, read from its file once. */
    private val longest = HashMap<String, Int>()
    private val loading = HashSet<String>()
    private val missing = HashSet<String>()

    private fun key(src: String, step: Int) = "$src@$step"

    override fun bitmap(src: String, need: Int): ImageBitmap? {
        if (src.isEmpty() || src in missing) return null
        val size = longest[src]
        if (size == null) {
            load(src, need)
            return null
        }
        val step = shrinkStep(size, need)
        cache.get(key(src, step))?.let { return it }
        load(src, need)
        // Something to show meanwhile: the sharpest copy in memory, else any smaller one.
        var s = step / 2
        while (s >= 1) {
            cache.get(key(src, s))?.let { return it }
            s /= 2
        }
        s = step * 2
        while (s <= MAX_SHRINK) {
            cache.get(key(src, s))?.let { return it }
            s *= 2
        }
        return null
    }

    private fun load(src: String, need: Int) {
        val known = longest[src]
        val tag = if (known == null) "$src@?" else key(src, shrinkStep(known, need))
        if (!loading.add(tag)) return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val file = File(dir, src)
                    val size = known ?: run {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.path, bounds)
                        max(bounds.outWidth, bounds.outHeight)
                    }
                    if (size <= 0) {
                        null
                    } else {
                        val step = shrinkStep(size, need)
                        val image = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = step })
                            ?.apply { setHasMipMap(true) }
                            ?.asImageBitmap()
                        image?.let { Triple(size, step, it) }
                    }
                } catch (e: OutOfMemoryError) {
                    cache.evictAll()
                    null
                }
            }
            loading -= tag
            if (result == null) {
                missing += src
            } else {
                longest[src] = result.first
                cache.put(key(src, result.second), result.third)
            }
            version++
        }
    }
}
