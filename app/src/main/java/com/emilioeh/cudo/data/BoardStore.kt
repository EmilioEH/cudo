package com.emilioeh.cudo.data

import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.BoardColors
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * Keeps boards as small files in the app's own storage, one folder per board:
 *
 *     boards/<id>/board.json   the board itself
 *     boards/<id>/photos/      its photos: <name>.jpg to draw, and the untouched original next to it
 *
 * Deleted boards move to a trash folder first, so a delete can be undone.
 * Every write goes to a temporary file that then replaces the old one, so a crash mid-save
 * never leaves a half-written board behind.
 */
class BoardStore(
    private val root: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val trash = File(root.parentFile, root.name + "-trash")

    init {
        root.mkdirs()
    }

    private fun dir(id: String) = File(root, id)
    private fun file(id: String) = File(dir(id), BOARD_FILE)

    /** All boards, most recently edited first. Unreadable boards are skipped, never deleted. */
    @Synchronized
    fun list(): List<Board> =
        (root.listFiles() ?: emptyArray())
            .filter { it.isDirectory }
            .mapNotNull { read(File(it, BOARD_FILE)) }
            .sortedWith(compareByDescending<Board> { it.updatedAt }.thenBy { it.name })

    @Synchronized
    fun load(id: String): Board? = read(file(id))

    /** Where a board keeps its photos. */
    fun photosDir(id: String) = File(dir(id), PHOTOS)

    /**
     * Removes photo files that nothing on the saved board uses any more. Each photo's files start
     * with its name, so the original goes with the copy that's drawn. Call it when a board opens,
     * before any undo could bring a deleted photo back.
     */
    @Synchronized
    fun cleanPhotos(id: String) {
        val board = load(id) ?: return
        // A stitched photo or a collage also keeps the screenshots it was made from, so it can be changed later.
        val used = board.items.flatMap { item ->
            listOf(item.src) + item.stitch.map { it.src } + item.collage?.cells.orEmpty().map { it.src }
        }
            .filter { it.isNotEmpty() }
            .map { it.substringBefore('.') }
            .toSet()
        photosDir(id).listFiles()?.forEach { f ->
            val stem = f.name.substringBefore('.').substringBefore(ORIGINAL_MARK)
            if (stem !in used) f.delete()
        }
    }

    /** Makes a new empty board named "Board N", using the lowest free number. */
    @Synchronized
    fun create(): Board {
        val existing = list()
        val names = existing.map { it.name }.toSet()
        var n = 1
        while ("Board $n" in names) n++
        val now = clock()
        val board = Board(
            id = newId(),
            name = "Board $n",
            createdAt = now,
            updatedAt = now,
            colorIndex = nextColor(existing),
        )
        write(board)
        return board
    }

    /** Saves the board exactly as given. */
    @Synchronized
    fun save(board: Board) {
        if (!dir(board.id).isDirectory) return // deleted meanwhile: don't bring it back
        write(board)
    }

    /** Saves where the board is being looked at, leaving everything else as it is on disk. */
    @Synchronized
    fun updateCamera(id: String, camera: Camera) {
        val board = load(id) ?: return
        if (board.camera != camera) write(board.copy(camera = camera))
    }

    /** Saves what's on the board, leaving its name and view as they are on disk. */
    @Synchronized
    fun updateItems(id: String, items: List<Item>): Board? {
        val board = load(id) ?: return null
        if (board.items == items) return board
        val saved = board.copy(items = items, updatedAt = clock())
        write(saved)
        return saved
    }

    @Synchronized
    fun rename(id: String, name: String): Board? {
        val board = load(id) ?: return null
        val clean = cleanName(name) ?: return board
        if (clean == board.name) return board
        val renamed = board.copy(name = clean, updatedAt = clock())
        write(renamed)
        return renamed
    }

    /** Copies a board and everything in its folder. The copy is named "<name> copy". */
    @Synchronized
    fun duplicate(id: String): Board? {
        val board = load(id) ?: return null
        val names = list().map { it.name }.toSet()
        var name = "${board.name} copy"
        var n = 2
        while (name in names) name = "${board.name} copy ${n++}"
        val now = clock()
        val copy = board.copy(id = newId(), name = name, createdAt = now, updatedAt = now)
        dir(id).copyRecursively(dir(copy.id), overwrite = true)
        write(copy)
        return copy
    }

    /** Moves a board to the trash. [restore] brings it back; [purge] or [emptyTrash] removes it. */
    @Synchronized
    fun trash(id: String): Boolean {
        if (!dir(id).isDirectory) return false
        trash.mkdirs()
        val target = File(trash, id)
        target.deleteRecursively()
        return dir(id).renameTo(target)
    }

    @Synchronized
    fun restore(id: String): Boolean {
        val source = File(trash, id)
        if (!source.isDirectory || dir(id).exists()) return false
        return source.renameTo(dir(id))
    }

    @Synchronized
    fun purge(id: String) {
        File(trash, id).deleteRecursively()
    }

    @Synchronized
    fun emptyTrash() {
        trash.deleteRecursively()
    }

    private fun read(f: File): Board? = try {
        if (f.isFile) json.decodeFromString(Board.serializer(), f.readText()) else null
    } catch (e: Exception) {
        null
    }

    private fun write(board: Board) {
        val d = dir(board.id)
        d.mkdirs()
        val tmp = File(d, "$BOARD_FILE.tmp")
        tmp.writeText(json.encodeToString(Board.serializer(), board))
        Files.move(
            tmp.toPath(),
            file(board.id).toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }

    /** Picks the color used least, so new boards don't all look alike. */
    private fun nextColor(existing: List<Board>): Int {
        val counts = IntArray(BoardColors.COUNT)
        existing.forEach { counts[Math.floorMod(it.colorIndex, BoardColors.COUNT)]++ }
        val fewest = counts.min()
        return counts.indexOfFirst { it == fewest }
    }

    companion object {
        const val BOARD_FILE = "board.json"
        const val PHOTOS = "photos"
        /** An original sits next to its photo as <name>-original.<ext>. */
        const val ORIGINAL_MARK = "-original"
        const val MAX_NAME = 60

        fun cleanName(name: String): String? =
            name.replace(Regex("\\s+"), " ").trim().take(MAX_NAME).trim().ifEmpty { null }
    }
}
