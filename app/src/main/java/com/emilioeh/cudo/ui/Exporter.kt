package com.emilioeh.cudo.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import com.emilioeh.cudo.data.PhotoFiles
import com.emilioeh.cudo.data.Stitcher
import com.emilioeh.cudo.model.Crop
import com.emilioeh.cudo.model.ExportPick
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

/** A photo exported on its own: its kept full-size file, cut as its crop says. */
data class PhotoExport(val file: File, val crop: Crop)

/**
 * What to export: the whole board, one frame and what sits on it, or one photo. A [photo] is
 * written straight from its file for pictures, so it keeps every pixel it has.
 */
data class ExportJob(
    val items: List<Item>,
    val area: Rect,
    val name: String,
    val photo: PhotoExport? = null,
    /** For a PDF only: one page for each of these areas instead of one page for [area]. */
    val pages: List<Rect> = emptyList(),
)

object Exporter {
    /** How JPG exports are compressed, 0 to 100: the JPG quality setting. */
    @Volatile var jpgQuality: Int = 92

    /** Pictures are drawn up to 3 times board size, so a frame the size of a phone comes out sharp. */
    const val MAX_SCALE = 3f

    /** No side of a picture goes past this many pixels, so big boards still fit in memory. */
    const val MAX_SIDE = 4096

    /** A photo exported on its own keeps up to this many pixels, like a stitch's full-size picture. */
    private const val MAX_PHOTO_PIXELS = 40_000_000L

    /** PDF pages can't be bigger than this many points on a side. */
    private const val MAX_PDF_SIDE = 14_000f

    /** The whole board, or null when it's empty. */
    fun boardJob(items: List<Item>, name: String): ExportJob? {
        val b = exportBounds(items) ?: return null
        return ExportJob(items, Rect(b[0], b[1], b[2], b[3]), name)
    }

    /** Just the picked items (and the arrows between them), or null when nothing is picked. */
    fun pickedJob(items: List<Item>, ids: Set<String>): ExportJob? {
        val picked = ExportPick.picked(items, ids)
        val b = exportBounds(picked) ?: return null
        return ExportJob(picked, Rect(b[0], b[1], b[2], b[3]), "Picked items")
    }

    /** The whole board as a PDF with each frame on its own page, in reading order. */
    fun framePagesJob(board: ExportJob): ExportJob {
        val pages = ExportPick.framePages(board.items).map { Rect(it[0], it[1], it[2], it[3]) }
        return board.copy(pages = pages)
    }

    /** One frame: everything inside its edges, cut off at the edges. */
    fun frameJob(items: List<Item>, frame: Item): ExportJob {
        val area = Rect(frame.x - frame.w / 2, frame.y - frame.h / 2, frame.x + frame.w / 2, frame.y + frame.h / 2)
        return ExportJob(items, area, frame.frameTitle())
    }

    /** One photo on its own, at full size, as it shows on the board but not turned. */
    fun photoJob(item: Item, dir: File?): ExportJob {
        val area = Rect(item.x - item.w / 2, item.y - item.h / 2, item.x + item.w / 2, item.y + item.h / 2)
        val name = if (item.isStitch) "Stitch" else "Photo"
        val file = dir?.let { Stitcher.sourceFile(it, item.src) }?.takeIf { it.isFile }
        return ExportJob(listOf(item.copy(rotation = 0f)), area, name, file?.let { PhotoExport(it, item.crop) })
    }

    /** True when the job's picture comes straight from a photo file and needs nothing drawn. */
    fun fromFile(job: ExportJob, format: ExportFormat) = job.photo != null && format != ExportFormat.PDF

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
                    with(painter) {
                        val hid = com.emilioeh.cudo.model.hiddenIds(job.items)
                        val clips = com.emilioeh.cudo.model.clipAreas(job.items)
                        for (item in job.items) if (item.id !in hid) drawClipped(item, clips)
                    }
                }
            }
        }
    }

    /** Writes the job as a picture or a one-page PDF. */
    fun write(painter: ItemPainter, job: ExportJob, format: ExportFormat, out: OutputStream) {
        val photo = job.photo
        if (photo != null && fromFile(job, format)) {
            writePhoto(photo, format, out)
            return
        }
        when (format) {
            ExportFormat.PNG, ExportFormat.JPG -> {
                val bmp = render(painter, job).asAndroidBitmap()
                val how = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                bmp.compress(how, if (format == ExportFormat.PNG) 100 else jpgQuality, out)
                bmp.recycle()
            }
            ExportFormat.PDF -> {
                val doc = PdfDocument()
                try {
                    val areas = job.pages.ifEmpty { listOf(job.area) }
                    areas.forEachIndexed { i, area ->
                        val scale = min(1f, MAX_PDF_SIDE / max(area.width, area.height).coerceAtLeast(1f))
                        val w = (area.width * scale).roundToInt().coerceAtLeast(1)
                        val h = (area.height * scale).roundToInt().coerceAtLeast(1)
                        val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                        draw(painter, job.copy(area = area), Canvas(page.canvas), Size(w.toFloat(), h.toFloat()), scale)
                        doc.finishPage(page)
                    }
                    doc.writeTo(out)
                } finally {
                    doc.close()
                }
            }
        }
    }

    /** A photo's file as a picture, the right way up, cut as its crop says. */
    private fun writePhoto(photo: PhotoExport, format: ExportFormat, out: OutputStream) {
        val (w, h) = PhotoFiles.size(photo.file) ?: error("Can't read the photo")
        val c = photo.crop
        val left = (c.l * w).roundToInt().coerceIn(0, w - 1)
        val top = (c.t * h).roundToInt().coerceIn(0, h - 1)
        val right = (c.r * w).roundToInt().coerceIn(left + 1, w)
        val bottom = (c.b * h).roundToInt().coerceIn(top + 1, h)
        var sample = 1
        while ((right - left).toLong() * (bottom - top) / (sample.toLong() * sample) > MAX_PHOTO_PIXELS) sample *= 2
        val cut = if (photo.crop == Crop.FULL) {
            null
        } else {
            // The crop in the shrunk picture's pixels.
            android.graphics.Rect(left / sample, top / sample, (right / sample).coerceAtLeast(left / sample + 1), (bottom / sample).coerceAtLeast(top / sample + 1))
        }
        var picture = PhotoFiles.decode(photo.file, sample, cut) ?: error("Can't read the photo")
        try {
            if (format == ExportFormat.JPG && picture.hasAlpha()) {
                // JPG has no see-through parts, so they go white rather than black.
                val flat = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
                android.graphics.Canvas(flat).apply {
                    drawColor(android.graphics.Color.WHITE)
                    drawBitmap(picture, 0f, 0f, null)
                }
                picture.recycle()
                picture = flat
            }
            val how = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            picture.compress(how, if (format == ExportFormat.PNG) 100 else jpgQuality, out)
        } finally {
            picture.recycle()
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
        // Read the right way up: a camera original may be stored sideways.
        val (w, h) = PhotoFiles.size(file) ?: (0 to 0)
        var sample = 1
        val longest = max(w, h)
        while (longest / (sample * 2) >= need) sample *= 2
        PhotoFiles.decode(file, sample)?.asImageBitmap()
    } catch (e: OutOfMemoryError) {
        null
    }
}
