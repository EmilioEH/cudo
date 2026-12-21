package com.emilioeh.cudo.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.emilioeh.cudo.data.BoardStore
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The app's screens and the boards they show. File work happens off the main thread. */
@Stable
class AppState(
    private val store: BoardStore,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
) {
    var boards by mutableStateOf<List<Board>?>(null)
        private set
    var open by mutableStateOf<Board?>(null)
        private set
    var now by mutableLongStateOf(clock())
        private set
    val snackbar = SnackbarHostState()

    // One file job at a time, in the order asked, so a save always lands before the list re-reads.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val files = Dispatchers.IO.limitedParallelism(1)

    private suspend fun <T> io(block: () -> T): T = withContext(files) { block() }

    fun start() = scope.launch {
        io { store.emptyTrash() }
        refresh()
    }

    suspend fun refresh() {
        boards = io { store.list() }
        now = clock()
    }

    /** Loads a board for the board screen. Returns false if it no longer exists. */
    suspend fun load(id: String): Boolean {
        open = io {
            store.cleanPhotos(id)
            store.load(id)
        }
        return open != null
    }

    fun photosDir(id: String) = store.photosDir(id)

    fun close() {
        open = null
        scope.launch { refresh() }
    }

    fun create(then: (Board) -> Unit) = scope.launch {
        val board = io { store.create() }
        refresh()
        then(board)
    }

    fun rename(board: Board, name: String) = scope.launch {
        val renamed = io { store.rename(board.id, name) }
        if (renamed != null && open?.id == renamed.id) open = renamed
        refresh()
    }

    fun duplicate(board: Board) = scope.launch {
        io { store.duplicate(board.id) }
        refresh()
    }

    fun delete(board: Board) = scope.launch {
        if (!io { store.trash(board.id) }) return@launch
        refresh()
        snackbar.currentSnackbarData?.dismiss()
        val result = snackbar.showSnackbar(
            message = "Deleted ${board.name}",
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) io { store.restore(board.id) } else io { store.purge(board.id) }
        refresh()
    }

    /** Writes every board into one backup file. [open] gives the place to write, or null if it can't. */
    fun backup(open: () -> java.io.OutputStream?) = scope.launch {
        val count = io {
            try {
                open()?.use { store.backup(it) }
            } catch (e: Exception) {
                null
            }
        }
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(
            when (count) {
                null -> "The backup didn't work. Try again, or pick another place to save it."
                1 -> "Backed up 1 board."
                else -> "Backed up $count boards."
            },
        )
    }

    /** Brings back the boards in a backup file. Nothing already here is replaced. */
    fun restore(open: () -> java.io.InputStream?) = scope.launch {
        val result = io {
            try {
                open()?.use { store.restore(it) }
            } catch (e: Exception) {
                null
            }
        }
        refresh()
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(restoreMessage(result), duration = SnackbarDuration.Long)
    }

    /** Saves what's on a board. Works after the board has closed too. */
    fun saveItems(id: String, items: List<Item>) {
        open?.let { if (it.id == id) open = it.copy(items = items) }
        scope.launch { io { store.updateItems(id, items) } }
    }

    /** Saves where a board is being looked at. Works after the board has closed too. */
    fun saveCamera(id: String, camera: Camera) {
        open?.let { if (it.id == id) open = it.copy(camera = camera) }
        scope.launch { io { store.updateCamera(id, camera) } }
    }
}

/** What to tell after a restore, in plain words. */
fun restoreMessage(r: BoardStore.Restored?): String {
    if (r == null) return "That file isn't a Cudo backup, or it couldn't be read."
    fun boards(n: Int) = if (n == 1) "1 board" else "$n boards"
    val parts = buildList {
        if (r.added > 0) add("Brought back ${boards(r.added)}.")
        if (r.asCopies > 0) add("${boards(r.asCopies)} you already had came in as ${if (r.asCopies == 1) "a copy" else "copies"}, marked backup.")
        if (r.alreadyHere > 0) add("${boards(r.alreadyHere)} ${if (r.alreadyHere == 1) "was" else "were"} already here, unchanged.")
    }
    return parts.joinToString(" ").ifEmpty { "That backup has no boards in it." }
}

@Composable
fun CudoApp(store: BoardStore, clock: () -> Long = System::currentTimeMillis) {
    val scope = rememberCoroutineScope()
    val state = remember(store) { AppState(store, scope, clock) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var openId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state) { state.start() }
    LaunchedEffect(openId) {
        val id = openId
        if (id != null && state.open?.id != id && !state.load(id)) openId = null
    }

    val settings = remember(context) { com.emilioeh.cudo.data.AppSettings.from(context) }
    androidx.compose.runtime.CompositionLocalProvider(LocalSettings provides settings) {
    val board = state.open
    if (openId != null && board != null && board.id == openId) {
        BoardScreen(
            board = board,
            onSaveCamera = { camera -> state.saveCamera(board.id, camera) },
            onSaveItems = { items -> state.saveItems(board.id, items) },
            onRename = { name -> state.rename(board, name) },
            onDuplicate = { state.duplicate(board) },
            onDelete = {
                openId = null
                state.close()
                state.delete(board)
            },
            photosDir = remember(board.id) { state.photosDir(board.id) },
            onBack = {
                openId = null
                state.close()
            },
        )
    } else if (openId == null) {
        BoardsScreen(
            boards = state.boards.orEmpty(),
            now = state.now,
            snackbar = state.snackbar,
            onOpen = { openId = it.id },
            onCreate = { state.create { openId = it.id } },
            onRename = state::rename,
            onDuplicate = state::duplicate,
            onDelete = state::delete,
            onBackup = { uri -> state.backup { context.contentResolver.openOutputStream(uri, "wt") } },
            onRestore = { uri -> state.restore { context.contentResolver.openInputStream(uri) } },
        )
    }
    }
}
