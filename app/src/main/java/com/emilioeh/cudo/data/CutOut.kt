package com.emilioeh.cudo.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import com.emilioeh.cudo.edit.NewPhoto
import com.emilioeh.cudo.model.Crop
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Takes the background away from a photo with Google's on-device subject finder, which runs on
 * the phone with no upload. The finder comes through Google Play services and downloads once.
 */
object CutOut {
    /** What a cutout came to. */
    sealed interface Result {
        /**
         * The cutout as a new photo, and where it sat in the part of the picture that was cut:
         * left, top, right and bottom as shares of its width and height (0 to 1).
         */
        class Done(val photo: NewPhoto, val trim: FloatArray) : Result
        data object NoSubject : Result
        /** The finder isn't on the phone yet and couldn't be downloaded. */
        data object NotReady : Result
        data object Failed : Result
    }

    /** The longest side the finder is given, in pixels: sharp enough, and light on memory. */
    private const val MAX_INPUT = 4096
    /** The board's copy of a cutout is at most this on its long side. */
    private const val SHOWN_EDGE = 2048
    /** How long to wait for the finder to download the first time, in milliseconds. */
    private const val DOWNLOAD_WAIT_MS = 90_000L

    /** Cuts the subject out of the [crop] part of the photo [src] in [dir]. Leaves nothing behind when it fails. */
    suspend fun cut(context: Context, dir: File, src: String, crop: Crop = Crop.FULL, shownEdge: Int = SHOWN_EDGE): Result {
        val picture = withContext(Dispatchers.IO) { load(Stitcher.sourceFile(dir, src), crop) } ?: return Result.Failed
        val segmenter = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
        try {
            if (!ready(context, segmenter)) return Result.NotReady
            val found = try {
                segmenter.process(InputImage.fromBitmap(picture, 0)).await().foregroundBitmap
            } catch (e: Exception) {
                return Result.Failed
            } ?: return Result.NoSubject
            return withContext(Dispatchers.Default) { save(dir, found, picture.width, picture.height, shownEdge) }
        } finally {
            segmenter.close()
            picture.recycle()
        }
    }

    /** A photo opened in Cut out: a working copy to edit on, and the parts the finder saw in it. */
    class Prepared(val work: Bitmap, val mask: com.emilioeh.cudo.model.CutMask, val src: String, val crop: Crop)

    /** The working copy's longest side: quick to change under a finger, sharp enough to judge. */
    private const val WORK_EDGE = 1280

    /**
     * Opens the [crop] part of the photo [src] for Cut out, with nothing taken out yet. The finder
     * tells its people, pets and objects apart from the background where it can; without it a tap
     * takes the patch of like colors instead. Null when the photo can't be read.
     */
    suspend fun prepare(context: Context, dir: File, src: String, crop: Crop = Crop.FULL): Prepared? {
        val picture = withContext(Dispatchers.IO) { load(Stitcher.sourceFile(dir, src), crop) } ?: return null
        val work = try {
            val scale = min(1f, WORK_EDGE / max(picture.width, picture.height).toFloat())
            if (scale < 1f) {
                Bitmap.createScaledBitmap(picture, max(1, (picture.width * scale).roundToInt()), max(1, (picture.height * scale).roundToInt()), true)
                    .also { picture.recycle() }
            } else {
                picture
            }
        } catch (e: OutOfMemoryError) {
            picture.recycle()
            return null
        }
        val w = work.width
        val h = work.height
        val px = IntArray(w * h)
        work.getPixels(px, 0, w, 0, 0, w, h)
        val parts = findParts(context, work)
        return Prepared(work, com.emilioeh.cudo.model.CutMask(w, h, px, parts), src, crop)
    }

    /** Each pixel's part: 0 for the background, 1 and up for each subject found. Null without the finder. */
    private suspend fun findParts(context: Context, work: Bitmap): IntArray? {
        val options = SubjectSegmenterOptions.Builder()
            .enableMultipleSubjects(SubjectSegmenterOptions.SubjectResultOptions.Builder().enableConfidenceMask().build())
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        return try {
            if (!ready(context, segmenter)) return null
            val result = segmenter.process(InputImage.fromBitmap(work, 0)).await()
            val w = work.width
            val parts = IntArray(w * work.height)
            result.subjects.forEachIndexed { k, subject ->
                val mask = subject.confidenceMask ?: return@forEachIndexed
                mask.rewind()
                for (y in 0 until subject.height) for (x in 0 until subject.width) {
                    val c = mask.get()
                    val gx = subject.startX + x
                    val gy = subject.startY + y
                    if (c > 0.5f && gx in 0 until w && gy in 0 until work.height) parts[gy * w + gx] = k + 1
                }
            }
            parts
        } catch (e: Exception) {
            null
        } finally {
            segmenter.close()
        }
    }

    /**
     * Saves what's left after Cut out at full sharpness: the photo again at its best size, with
     * the mask from the working copy stretched over it.
     */
    suspend fun finish(dir: File, prepared: Prepared, shownEdge: Int = SHOWN_EDGE): Result {
        val mask = prepared.mask
        if (mask.everythingRemoved) return Result.NoSubject
        val picture = withContext(Dispatchers.IO) { load(Stitcher.sourceFile(dir, prepared.src), prepared.crop) } ?: return Result.Failed
        return withContext(Dispatchers.Default) {
            try {
                val w = picture.width
                val h = picture.height
                val px = IntArray(w * h)
                picture.getPixels(px, 0, w, 0, 0, w, h)
                val removed = mask.removed
                val mw = mask.w
                val mh = mask.h
                for (y in 0 until h) {
                    val my = min(mh - 1, y * mh / h)
                    for (x in 0 until w) {
                        val mx = min(mw - 1, x * mw / w)
                        if (removed[my * mw + mx]) px[y * w + x] = 0
                    }
                }
                val cut = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                cut.setPixels(px, 0, w, 0, 0, w, h)
                save(dir, cut, w, h, shownEdge)
            } catch (e: OutOfMemoryError) {
                Result.Failed
            } finally {
                picture.recycle()
            }
        }
    }

    /** Whether the finder is on the phone, downloading it first if it isn't. */
    private suspend fun ready(context: Context, segmenter: com.google.android.gms.common.api.OptionalModuleApi): Boolean {
        val installer = ModuleInstall.getClient(context)
        return try {
            if (installer.areModulesAvailable(segmenter).await().areModulesAvailable()) return true
            installer.installModules(ModuleInstallRequest.newBuilder().addApi(segmenter).build()).await()
            var waited = 0L
            while (waited < DOWNLOAD_WAIT_MS) {
                if (installer.areModulesAvailable(segmenter).await().areModulesAvailable()) return true
                delay(1000)
                waited += 1000
            }
            false
        } catch (e: Exception) {
            false
        }
    }

    /** The part of the picture that shows on the board, the right way up, at most [MAX_INPUT] on its long side. */
    private fun load(file: File, crop: Crop): Bitmap? = try {
        val whole = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            // Shrink so the shown part, not the whole picture, lands near the limit.
            val part = max(w * crop.width, h * crop.height)
            val scale = min(1f, MAX_INPUT / max(1f, part))
            if (scale < 1f) decoder.setTargetSize(max(1, (w * scale).roundToInt()), max(1, (h * scale).roundToInt()))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        if (crop.isFull) {
            whole
        } else {
            val l = (crop.l * whole.width).roundToInt().coerceIn(0, whole.width - 1)
            val t = (crop.t * whole.height).roundToInt().coerceIn(0, whole.height - 1)
            val r = (crop.r * whole.width).roundToInt().coerceIn(l + 1, whole.width)
            val b = (crop.b * whole.height).roundToInt().coerceIn(t + 1, whole.height)
            Bitmap.createBitmap(whole, l, t, r - l, b - t).also { if (it !== whole) whole.recycle() }
        }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    /** Trims the cutout to its subject and saves it as a kept original and a board copy, both PNG. */
    private fun save(dir: File, found: Bitmap, pw: Int, ph: Int, shownEdge: Int): Result {
        val w = found.width
        val h = found.height
        val px = IntArray(w * h)
        found.getPixels(px, 0, w, 0, 0, w, h)
        var l = w
        var t = h
        var r = -1
        var b = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if ((px[row + x] ushr 24) > 8) {
                    if (x < l) l = x
                    if (x > r) r = x
                    if (y < t) t = y
                    if (y > b) b = y
                }
            }
        }
        if (r < l || b < t) return Result.NoSubject
        // A little room around the subject, so its edge isn't cut hard against the photo's.
        val pad = max(2, (max(r - l, b - t) * 0.02f).roundToInt())
        l = max(0, l - pad); t = max(0, t - pad); r = min(w - 1, r + pad); b = min(h - 1, b + pad)
        val name = UUID.randomUUID().toString()
        val full = File(dir, "$name${BoardStore.ORIGINAL_MARK}.png")
        val shown = File(dir, "$name.png")
        var trimmed: Bitmap? = null
        var small: Bitmap? = null
        return try {
            dir.mkdirs()
            trimmed = Bitmap.createBitmap(found, l, t, r - l + 1, b - t + 1)
            write(trimmed, full)
            val scale = min(1f, shownEdge / max(trimmed.width, trimmed.height).toFloat())
            small = if (scale < 1f) Bitmap.createScaledBitmap(trimmed, max(1, (trimmed.width * scale).roundToInt()), max(1, (trimmed.height * scale).roundToInt()), true) else trimmed
            write(small, shown)
            // The finder's picture can differ in size from the one it was given; shares keep it right.
            val sx = pw.toFloat() / w
            val sy = ph.toFloat() / h
            Result.Done(
                NewPhoto(shown.name, small.width, small.height),
                floatArrayOf(l * sx / pw, t * sy / ph, (r + 1) * sx / pw, (b + 1) * sy / ph),
            )
        } catch (e: Exception) {
            full.delete()
            shown.delete()
            Result.Failed
        } catch (e: OutOfMemoryError) {
            full.delete()
            shown.delete()
            Result.Failed
        } finally {
            if (small != null && small !== trimmed) small.recycle()
            trimmed?.recycle()
            found.recycle()
        }
    }

    private fun write(bitmap: Bitmap, file: File) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!tmp.renameTo(file)) {
            tmp.delete()
            throw IllegalStateException("Couldn't save the cutout")
        }
    }
}

/** Waits for a Play services task. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}
