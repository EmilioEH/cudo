package com.emilioeh.cudo.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.helper.CollageSuggest
import com.emilioeh.cudo.helper.FaceFinder
import com.emilioeh.cudo.helper.FillKind
import com.emilioeh.cudo.helper.Helper
import com.emilioeh.cudo.helper.HelperLayout
import com.emilioeh.cudo.helper.HelperPrompts
import com.emilioeh.cudo.helper.HelperState
import com.emilioeh.cudo.helper.PhotoInfo
import com.emilioeh.cudo.model.Collage
import com.emilioeh.cudo.model.CollageLayout
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.insideFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * The helper on a board: which actions fit what's picked, running them on the phone's model, and
 * asking once to download the model first. Results land as one step that undo takes back.
 */
class BoardHelper(
    private val context: Context,
    private val editor: BoardEditor,
    private val scope: CoroutineScope,
    private val photosDir: () -> File?,
    /** Shows a message; with an action label, the callback runs if the action is tapped. */
    private val tell: (String, String?, (() -> Unit)?) -> Unit,
    /** Pictures of a frame as it shows on the board: the whole frame, then each photo in it up close. */
    private val framePictures: suspend (Item) -> List<ByteArray> = { emptyList() },
) {
    /** What the helper is busy with, like "Sorting 9 notes…", or null. */
    var busy by mutableStateOf<String?>(null)
        private set

    /** True while the download question shows. */
    var asking by mutableStateOf(false)
        private set

    private var job: Job? = null
    private var pending: (() -> Unit)? = null

    val ready get() = Helper.state == HelperState.Ready

    private fun notes(list: List<Item>) = list.filter { it.kind == ItemKind.Sticky && it.text.isNotBlank() }
    private fun texts(list: List<Item>) = list.filter { it.kind.hasText }

    /** The picked frame, when exactly one frame is picked. */
    private fun frame(): Item? = editor.picked.singleOrNull()?.takeIf { it.kind == ItemKind.Frame }

    /** What fits what's picked, in the order the card shows them. */
    fun actions(): List<HelperAction> {
        val picked = editor.picked
        val out = ArrayList<HelperAction>()
        val f = frame()
        if (f != null) {
            val inside = insideFrame(f, editor.items)
            out += HelperAction(ACTION_SUMMARY, HelperGlyphs.SUMMARY, "Sum up this frame", "Themes and next steps")
            val n = notes(inside).size
            if (n >= 2) out += HelperAction(ACTION_SORT, HelperGlyphs.SORT, "Sort the stickies inside", "$n notes, grouped by topic")
            out += HelperAction(ACTION_NAMES, HelperGlyphs.LABEL, "Name ideas", "For ${f.frameTitle()}")
            return out
        }
        val n = notes(picked).size
        if (n >= 2) {
            out += HelperAction(ACTION_SORT, HelperGlyphs.SORT, "Sort into groups", "$n notes, grouped by topic")
            out += HelperAction(ACTION_SUMMARY, HelperGlyphs.SUMMARY, "Sum up as a sticky", "Themes and next steps")
        }
        val t = texts(picked).size
        if (t >= 1) out += HelperAction(ACTION_FILL, HelperGlyphs.FILL, "Fill with…", "Names, places, copy")
        return out
    }

    /** How many items Fill with would write into. */
    fun fillCount() = texts(editor.picked).size

    /** Runs [block] now if the helper is on the phone, or after it downloads. */
    fun whenReady(block: () -> Unit) {
        if (ready) block() else {
            pending = block
            asking = true
        }
    }

    fun dismissAsk() {
        asking = false
        pending = null
    }

    fun download(wifiOnly: Boolean) {
        asking = false
        Helper.download(context, wifiOnly)
    }

    /** Called when the helper becomes ready: carries on with what was asked before the download. */
    fun onReady() {
        val p = pending ?: return
        pending = null
        p()
    }

    fun stop() {
        job?.cancel()
        job = null
        busy = null
    }

    private fun launch(label: String, work: suspend () -> Unit) {
        if (job?.isActive == true) return
        busy = label
        job = scope.launch {
            try {
                com.emilioeh.cudo.helper.Helper.busy { work() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                tell("The helper couldn't do that just now. Try again.", null, null)
            } finally {
                busy = null
            }
        }
    }

    fun run(action: String, onNames: (String) -> Unit) {
        when (action) {
            ACTION_SORT -> whenReady { sort() }
            ACTION_SUMMARY -> whenReady { summary() }
            ACTION_NAMES -> frame()?.let { onNames(it.id) }
        }
    }

    private fun sort() {
        val f = frame()
        val list = if (f != null) notes(insideFrame(f, editor.items)) else notes(editor.picked)
        if (list.size < 2) return
        val ordered = HelperLayout.readingOrder(list)
        launch("Sorting ${ordered.size} notes…") {
            val answer = Helper.ask(context, HelperPrompts.sort(ordered.map { it.text }))
            val groups = HelperPrompts.parseSort(answer, ordered.size)
            if (groups == null) {
                tell("Couldn't sort these notes. Try again.", null, null)
                return@launch
            }
            val named = groups.map { (name, idx) -> name to idx.map { ordered[it].id } }
            val (after, areas) = HelperLayout.sort(editor.items, named, editor::helperId)
            editor.applyHelper(after, areas.toSet())
            // The view glides to show the sorted notes, keeping the new areas picked.
            val shown = after.filter { it.id in areas }
            editor.glideToShow(floatArrayOf(shown.minOf { it.bounds()[0] }, shown.minOf { it.bounds()[1] } - 30f, shown.maxOf { it.bounds()[2] }, shown.maxOf { it.bounds()[3] }))
            tell("Sorted ${ordered.size} notes into ${areas.size} groups", "Undo") { editor.undo() }
        }
    }

    private fun summary() {
        val f = frame()
        val source = if (f != null) insideFrame(f, editor.items) else editor.picked
        val lines = HelperLayout.readingOrder(source).mapNotNull { item ->
            when {
                item.kind.hasText && item.text.isNotBlank() -> item.text
                item.kind == ItemKind.Frame -> item.title.takeIf { it.isNotBlank() }?.let { "Area: $it" }
                else -> null
            }
        }
        if (lines.isEmpty()) {
            tell("There's nothing written here to sum up yet", null, null)
            return
        }
        val bounds = (f?.let { listOf(it) } ?: source).let { items ->
            floatArrayOf(items.minOf { it.bounds()[0] }, items.minOf { it.bounds()[1] }, items.maxOf { it.bounds()[2] }, items.maxOf { it.bounds()[3] })
        }
        launch("Summing up…") {
            val answer = Helper.ask(context, HelperPrompts.summary(lines, f?.frameTitle()))
            val s = HelperPrompts.parseSummary(answer)
            if (s == null) {
                tell("Couldn't sum this up. Try again.", null, null)
                return@launch
            }
            val note = HelperLayout.summarySticky(s.asText(), bounds, editor.helperId())
            editor.applyHelper(editor.items + note, setOf(note.id))
            editor.glideTo(note.id)
            tell(if (f != null) "Added a summary beside ${f.frameTitle()}" else "Added a summary", "Undo") { editor.undo() }
        }
    }

    fun fill(kind: FillKind?, describe: String?) {
        whenReady {
            val targets = HelperLayout.readingOrder(texts(editor.picked))
            if (targets.isEmpty()) return@whenReady
            launch("Filling ${targets.size} items…") {
                val answer = Helper.ask(context, HelperPrompts.fill(targets.map { it.text.ifBlank { "Text" } }, kind, describe))
                val values = HelperPrompts.parseFill(answer, targets.size)
                if (values == null) {
                    tell("Couldn't fill these. Try again.", null, null)
                    return@launch
                }
                val byId = targets.map { it.id }.zip(values).toMap()
                editor.applyHelper(editor.items.map { byId[it.id]?.let { v -> it.copy(text = v) } ?: it }, editor.selectedIds)
                tell(if (targets.size == 1) "Filled 1 text item" else "Filled ${targets.size} text items", "Undo") { editor.undo() }
            }
        }
    }

    /** Three name ideas for a frame, from what's written in it and, when it has no words, its photos. */
    /** Names already offered for each frame, so a refresh brings new ones. */
    private val offered = HashMap<String, MutableList<String>>()

    /** Name ideas for a frame, or why there are none. Never quietly empty. */
    suspend fun nameIdeas(frameId: String): NameResult {
        val f = editor.items.firstOrNull { it.id == frameId } ?: return NameResult.Problem("This frame is gone")
        if (f.kind == ItemKind.Photo) return photoNames(f)
        val inside = insideFrame(f, editor.items)
        if (inside.isEmpty()) return NameResult.Problem("Put something in the frame first, like notes or photos")
        val words = inside.mapNotNull { it.text.takeIf { t -> it.kind.hasText && t.isNotBlank() } ?: it.title.takeIf { t -> it.kind == ItemKind.Frame && t.isNotBlank() } }.take(30)
        val holds = HelperPrompts.counted(inside.filter { !(it.kind.hasText && it.text.isNotBlank()) }.map { kindWord(it.kind) })
        val avoid = (offered.getOrPut(frameId) { ArrayList() }.takeLast(9) + usedNames(frameId)).distinctBy { it.lowercase() }
        // Frames with pictures or drawings are looked at; frames of words are read.
        val looks = inside.any { it.kind == ItemKind.Photo || it.kind == ItemKind.Draw || it.kind == ItemKind.Icon } || words.size < 2
        val pictures = if (looks) framePictures(f) else emptyList()
        var about = ""
        var circled = ""
        var problem: Throwable? = null
        val answer = runCatching {
            if (pictures.isNotEmpty()) {
                // First what kind of thing it is, its own title and what it's for; then names worded for that.
                val marks = inside.any { it.kind == ItemKind.Draw }
                val (labels, longs) = HelperPrompts.splitTexts(words)
                val got = Helper.talk(context, pictures, listOf(
                    { _ -> HelperPrompts.lookFirst("frame", pictures.size - 1, holds, marks) },
                    { said -> HelperPrompts.namesFor("frame", said.first(), marks, labels, longs, avoid) },
                ))
                about = got.first()
                if (marks) circled = HelperPrompts.circledOf(about)
                got.last()
            } else Helper.ask(context, HelperPrompts.namesAsk(words, holds, f.title, avoid, alone = true))
        }.onFailure { if (it is CancellationException) throw it; problem = it }.getOrNull()
        var names = answer?.let { HelperPrompts.parseNames(it) }.orEmpty()
        // One more, plainer try when the answer held fewer than two usable names.
        if (names.size < 2) {
            val again = runCatching { Helper.ask(context, HelperPrompts.namesRetry(about, words, avoid)) }
                .onFailure { if (it is CancellationException) throw it; problem = problem ?: it }.getOrNull()
            val more = again?.let { HelperPrompts.parseNames(it) }.orEmpty()
            names = (names + more).distinctBy { it.lowercase() }.take(3)
            if (names.size < 2) {
                Helper.noteProblem(context, problem, if (answer == null && again == null) "Name ideas" else "Name ideas got no names back: " + (again ?: answer ?: "").replace('\n', ' ').take(80))
                return if (answer == null && again == null) NameResult.Problem("The helper couldn't run just now. Tap refresh to try again.")
                else NameResult.Problem("No names came back this time. Tap refresh to try again.")
            }
        }
        names = HelperPrompts.bestFirst(names.map(HelperPrompts::sentenceCase), listOfNotNull(circled.takeIf { it.isNotEmpty() }))
        offered.getValue(frameId).addAll(names)
        return NameResult.Ideas(names)
    }

    /** Names of the other frames and photos on the board, so a new name doesn't repeat one. */
    private fun usedNames(except: String): List<String> = editor.items
        .filter { it.id != except && (it.kind == ItemKind.Frame || it.kind == ItemKind.Photo) && !it.hasStockName() && it.title.isNotBlank() }
        .map { it.title }.distinctBy { it.lowercase() }.take(12)

    /** Name ideas for one photo, from a picture of it as it shows on the board. */
    private suspend fun photoNames(p: Item): NameResult {
        val pictures = framePictures(p)
        if (pictures.isEmpty()) return NameResult.Problem("This photo couldn't be read just now. Tap refresh to try again.")
        val avoid = (offered.getOrPut(p.id) { ArrayList() }.takeLast(9) + usedNames(p.id)).distinctBy { it.lowercase() }
        // Marks drawn over the photo are what the owner cares about.
        val marks = editor.items.any { it.kind == ItemKind.Draw && overlaps(it, p) }
        var about = ""
        var problem: Throwable? = null
        val answer = runCatching {
            val got = Helper.talk(context, pictures.take(1), listOf(
                { _ -> HelperPrompts.lookFirst("picture", 0, "", marks) },
                { said -> HelperPrompts.namesFor("picture", said.first(), marks, emptyList(), 0, avoid) },
            ))
            about = got.first()
            got.last()
        }.onFailure { if (it is CancellationException) throw it; problem = it }.getOrNull()
        var names = answer?.let { HelperPrompts.parseNames(it) }.orEmpty()
        if (names.size < 2) {
            val again = runCatching { Helper.ask(context, HelperPrompts.namesRetry(about, emptyList(), avoid, thing = "picture")) }
                .onFailure { if (it is CancellationException) throw it; problem = problem ?: it }.getOrNull()
            names = (names + again?.let { HelperPrompts.parseNames(it) }.orEmpty()).distinctBy { it.lowercase() }.take(3)
            if (names.isEmpty()) {
                Helper.noteProblem(context, problem, if (answer == null && again == null) "Photo names" else "Photo names got no names back: " + (again ?: answer ?: "").replace('\n', ' ').take(80))
                return if (answer == null && again == null) NameResult.Problem("The helper couldn't run just now. Tap refresh to try again.")
                else NameResult.Problem("No names came back this time. Tap refresh to try again.")
            }
        }
        val circled = if (marks) HelperPrompts.circledOf(about) else ""
        names = HelperPrompts.bestFirst(names.map(HelperPrompts::sentenceCase), listOfNotNull(circled.takeIf { it.isNotEmpty() }))
        offered.getValue(p.id).addAll(names)
        return NameResult.Ideas(names)
    }

    private fun overlaps(a: Item, b: Item): Boolean {
        val x = a.bounds(); val y = b.bounds()
        return x[0] < y[2] && x[2] > y[0] && x[1] < y[3] && x[3] > y[1]
    }

    /** Items the helper already tried to name on this board, so each gets one try. */
    private val autoTried = HashSet<String>()

    /** The id the layers list is renaming right now; the helper leaves it alone. */
    var renamingId: String? = null

    /** Frames and photos still called something like "Frame 5" or "Photo", in the order they were added. */
    fun autoNameNext(): Item? {
        // A name you cleared asks for a fresh one, even if the helper tried this visit.
        if (editor.cleared.isNotEmpty()) {
            autoTried -= editor.cleared
            editor.cleared.clear()
        }
        val hid = com.emilioeh.cudo.model.hiddenIds(editor.items)
        return editor.items.firstOrNull { it.hasStockName() && it.id !in autoTried && it.id !in hid && it.id != renamingId && it.id != editor.editingId && nameable(it) }
    }

    /** A frame needs something in it, and a photo needs its picture. */
    private fun nameable(it: Item) = when (it.kind) {
        ItemKind.Frame -> insideFrame(it, editor.items).isNotEmpty()
        ItemKind.Photo -> it.src.isNotEmpty() || it.isStitch || it.isCollage
        else -> false
    }

    /**
     * Names the next frame or photo that still has a stock name, with the first of its name
     * ideas. Each item gets one try per visit to the board. True when a name was given.
     */
    suspend fun autoName(): Boolean {
        if (!ready || job?.isActive == true) return false
        val item = autoNameNext() ?: return false
        autoTried += item.id
        val result = runCatching { nameIdeas(item.id) }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        val name = (result as? NameResult.Ideas)?.names?.firstOrNull() ?: return false
        return editor.autoName(item.id, name)
    }

    private fun kindWord(k: ItemKind) = when (k) {
        ItemKind.Draw -> "hand-drawn mark"
        ItemKind.Photo -> "picture"
        ItemKind.Sticky -> "sticky note"
        ItemKind.Icon -> "icon"
        ItemKind.Frame -> "frame"
        else -> if (k.hasText) "text box" else "shape"
    }

    private val tried = HashSet<String>()

    /** The helper's collage: layout and order from the model, faces kept in view, a background to match. */
    suspend fun suggestCollage(c: Collage, another: Boolean): Pair<Collage, String>? {
        if (!ready) {
            whenReady { }
            return null
        }
        if (!another) tried.clear()
        tried += CollageSuggest.key(c.layout, c.cells.indices.toList())
        val infos = withContext(Dispatchers.IO) { c.cells.map { info(it.src) } }
        val candidates = CollageSuggest.candidates(c.cells.size)
        var pick: Pair<CollageLayout, List<Int>>? = null
        if (!another) {
            val images = withContext(Dispatchers.IO) { c.cells.take(6).mapNotNull { jpeg(it.src, 256) } }
            val prompt = HelperPrompts.collage(CollageSuggest.facts(infos), candidates.map { it.name to CollageSuggest.describe(it, c) })
            val answer = runCatching { Helper.ask(context, prompt, if (images.size == c.cells.size) images else emptyList()) }.getOrNull()
            pick = answer?.let { HelperPrompts.parseCollage(it, c.cells.size, candidates.map { l -> l.name }.toSet()) }
                ?.let { (name, order) -> CollageLayout.valueOf(name) to order }
        }
        val (layout, order) = pick?.takeIf { CollageSuggest.key(it.first.name, it.second) !in tried } ?: CollageSuggest.bestFit(c, infos, tried)
        tried += CollageSuggest.key(layout.name, order)
        val out = CollageSuggest.apply(c, layout, order, infos, collageBackgrounds)
        val faces = infos.sumOf { it.faces.size }
        val words = when {
            faces == 1 -> "Kept the face whole"
            faces > 1 -> "Kept the faces whole"
            else -> "Picked a layout for these photos"
        } + if (out.background != c.background) " and matched the background" else ""
        return out to words
    }

    private fun file(src: String): File? = photosDir()?.let { File(it, src) }?.takeIf { it.isFile }

    private fun small(src: String, edge: Int): Bitmap? {
        val f = file(src) ?: return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= edge) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun jpeg(src: String, edge: Int): ByteArray? {
        val b = small(src, edge) ?: return null
        return ByteArrayOutputStream().use { out ->
            b.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }

    private suspend fun info(src: String): PhotoInfo {
        val b = small(src, 640) ?: return PhotoInfo(1, 1)
        val tiny = Bitmap.createScaledBitmap(b, 1, 1, true)
        val color = tiny.getPixel(0, 0).toLong() and 0xFFFFFFFFL
        return PhotoInfo(b.width, b.height, FaceFinder.faces(b), color)
    }
}
