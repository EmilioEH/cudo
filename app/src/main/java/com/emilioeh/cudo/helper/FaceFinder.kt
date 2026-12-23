package com.emilioeh.cudo.helper

import android.graphics.Bitmap
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The tiny face finder: where the faces are in a photo, as parts of it (left, top, right, bottom). */
object FaceFinder {
    /** Tests and pictures answer with their own faces. */
    @Volatile
    var override: ((Bitmap) -> List<FloatArray>)? = null

    private val detector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.08f)
                .build(),
        )
    }

    suspend fun faces(bitmap: Bitmap): List<FloatArray> {
        override?.let { return it(bitmap) }
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        return runCatching {
            detector.process(InputImage.fromBitmap(bitmap, 0)).await().map { f ->
                val b = f.boundingBox
                floatArrayOf((b.left / w).coerceIn(0f, 1f), (b.top / h).coerceIn(0f, 1f), (b.right / w).coerceIn(0f, 1f), (b.bottom / h).coerceIn(0f, 1f))
            }
        }.getOrDefault(emptyList())
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
}
