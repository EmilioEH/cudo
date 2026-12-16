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

/** Gives the board its pictures. Returns null while a picture is still loading. */
interface PhotoSource {
    fun bitmap(src: String): ImageBitmap?

    /** Goes up each time a picture finishes loading, so the board draws again. */
    val version: Int
}

/**
 * Loads a board's photos from its folder in the background and keeps the recent ones in memory.
 */
@Stable
class PhotoLibrary(private val dir: File, private val scope: CoroutineScope) : PhotoSource {
    override var version by mutableIntStateOf(0)
        private set

    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 4).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().byteCount
    }
    private val loading = HashSet<String>()
    private val missing = HashSet<String>()

    override fun bitmap(src: String): ImageBitmap? {
        if (src.isEmpty()) return null
        cache.get(src)?.let { return it }
        if (src in missing || !loading.add(src)) return null
        scope.launch {
            val image = withContext(Dispatchers.IO) {
                try {
                    BitmapFactory.decodeFile(File(dir, src).path)?.apply { setHasMipMap(true) }?.asImageBitmap()
                } catch (e: OutOfMemoryError) {
                    cache.evictAll()
                    null
                }
            }
            loading -= src
            if (image != null) cache.put(src, image) else missing += src
            version++
        }
        return null
    }
}
