package com.emilioeh.cudo.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import com.emilioeh.cudo.data.BoardStore
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.exportBounds
import java.io.File
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ExportFormat(val label: String, val ext: String, val mime: String) {
    PNG("PNG", "png", "image/png"),
    JPG("JPG", "jpg", "image/jpeg"),
    PDF("PDF", "pdf", "application/pdf"),
}

/** What to export: the whole board, or one frame and what sits on it. */
data class ExportJob(val items: List<Item>, val area: Rect, val name: String)

object Exporter {
    /** Pictures are drawn up to 3 times board size, so a frame the size of a phone comes out sharp. */
    const val MAX_SCALE = 3f

    /** No side of a picture goes past this many pixels, so big boards still fit in memory. */
    const val MAX_SIDE = 4096

    /** PDF pages can't be bigger than this many points on a side. */
    private const val MAX_PDF_SIDE = 14_000f

    /** The whole board, or null when it's empty. */
    fun boardJob(items: List<Item>, name: String): ExportJob? {
        val b = exportBounds(items) ?: return null
        return ExportJob(items, Rect(b[0], b[1], b[2], b[3]), name)
    }

    /** One frame: everything inside its edges, cut off at the edges. */
    fun frameJob(items: List<Item>, frame: Item): ExportJob {
        val area = Rect(frame.x - frame.w / 2, frame.y - frame.h / 2, frame.x + frame.w / 2, frame.y + frame.h / 2)
        return ExportJob(items, area, frame.frameTitle())
    }

    /** How much bigger than board size a picture of [area] is drawn. */
    fun scaleFor(area: Rect): Float {
        val longest = max(area.width, area.height).coerceAtLeast(1f)
        return min(MAX_SCALE, MAX_SIDE / longest)
    }

    /** Draws the job's items on white, cut to its area. */
    fun render(painter: ItemPainter, job: ExportJob, scale: Float = scaleFor(job.area)): ImageBitmap {
        val w = (job.area.width * scale).roundToInt().coerceAtLeast(1)
        val h = (job.area.height * scale).roundToInt().coerceAtLeast(1)
        val image = ImageBitmap(w, h)
        draw(painter, job, Canvas(image), Size(w.toFloat(), h.toFloat()), scale)
        return image
    }

    private fun draw(painter: ItemPainter, job: ExportJob, canvas: Canvas, size: Size, scale: Float) {
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, size) {
            drawRect(Color.White)
            clipRect {
                withTransform({
                    scale(scale, scale, pivot = Offset.Zero)
                    translate(-job.area.left, -job.area.top)
                }) {
                    with(painter) { for (item in job.items) drawItem(item) }
                }
            }
        }
    }

    /** Writes the job as a picture or a one-page PDF. */
    fun write(painter: ItemPainter, job: ExportJob, format: ExportFormat, out: OutputStream) {
        when (format) {
            ExportFormat.PNG, ExportFormat.JPG -> {
                val bmp = render(painter, job).asAndroidBitmap()
                val how = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                bmp.compress(how, if (format == ExportFormat.PNG) 100 else 92, out)
                bmp.recycle()
            }
            ExportFormat.PDF -> {
                val scale = min(1f, MAX_PDF_SIDE / max(job.area.width, job.area.height).coerceAtLeast(1f))
                val w = (job.area.width * scale).roundToInt().coerceAtLeast(1)
                val h = (job.area.height * scale).roundToInt().coerceAtLeast(1)
                val doc = PdfDocument()
                try {
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
                    draw(painter, job, Canvas(page.canvas), Size(w.toFloat(), h.toFloat()), scale)
                    doc.finishPage(page)
                    doc.writeTo(out)
                } finally {
                    doc.close()
                }
            }
        }
    }

    /** A file name made from [name], with only letters, digits, spaces and dashes. */
    fun fileName(name: String, format: ExportFormat): String {
        val clean = name.map { if (it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_') it else ' ' }
            .joinToString("").trim().replace(Regex(" +"), " ").take(60)
        return "${clean.ifEmpty { "Cudo" }}.${format.ext}"
    }

    /** Saves to the phone: pictures go to Pictures/Cudo, PDFs to Downloads/Cudo. Returns false if it fails. */
    fun saveToPhone(context: Context, painter: ItemPainter, job: ExportJob, format: ExportFormat): Boolean {
        val resolver = context.contentResolver
        val pdf = format == ExportFormat.PDF
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName(job.name, format))
            put(MediaStore.MediaColumns.MIME_TYPE, format.mime)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                (if (pdf) Environment.DIRECTORY_DOWNLOADS else Environment.DIRECTORY_PICTURES) + "/Cudo",
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = if (pdf) MediaStore.Downloads.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val uri: Uri = resolver.insert(collection, values) ?: return false
        return try {
            resolver.openOutputStream(uri)?.use { write(painter, job, format, it) } ?: error("no stream")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            true
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            false
        } catch (e: OutOfMemoryError) {
            resolver.delete(uri, null, null)
            false
        }
    }

    /** Writes the file to the app's cache and opens the phone's share sheet for it. */
    fun share(context: Context, painter: ItemPainter, job: ExportJob, format: ExportFormat): Intent? {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, fileName(job.name, format))
            file.outputStream().use { write(painter, job, format, it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = format.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(send, null)
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }
}

/**
 * Photos for an export: the full-size originals where they were kept, shrunk only as far as
 * the export needs. Anything not loaded comes from [fallback].
 */
class ExportPhotos(private val dir: File?, private val fallback: PhotoSource?) : PhotoSource {
    override val version = 0
    private val loaded = HashMap<String, ImageBitmap>()

    override fun bitmap(src: String, need: Int): ImageBitmap? = loaded[src] ?: fallback?.bitmap(src)

    /** Loads the photos the job shows. Slow, so call it off the main thread. */
    fun load(job: ExportJob, scale: Float) {
        val folder = dir ?: return
        for (item in job.items) {
            if (item.kind != ItemKind.Photo || item.src.isEmpty() || item.src in loaded) continue
            val stem = item.src.substringBefore('.')
            val original = folder.listFiles()?.firstOrNull { it.name.startsWith(stem + BoardStore.ORIGINAL_MARK) }
            val file = original ?: File(folder, item.src)
            // Enough pixels for the photo's size in the export, given how much of it the crop keeps.
            val need = (max(item.w / item.crop.width, item.h / item.crop.height) * scale).roundToInt().coerceAtLeast(64)
            decode(file, need)?.let { loaded[item.src] = it }
        }
    }

    private fun decode(file: File, need: Int): ImageBitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / (sample * 2) >= need) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    } catch (e: OutOfMemoryError) {
        null
    }
}
