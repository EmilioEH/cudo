package com.emilioeh.cudo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clipToBounds
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.itemsBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.editedText

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BoardsScreen(
    boards: List<Board>,
    now: Long,
    snackbar: SnackbarHostState,
    onOpen: (Board) -> Unit,
    onCreate: () -> Unit,
    onRename: (Board, String) -> Unit,
    onDuplicate: (Board) -> Unit,
    onDelete: (Board) -> Unit,
    onBackup: (Uri) -> Unit = {},
    onRestore: (Uri) -> Unit = {},
    today: () -> String = { java.time.LocalDate.now().toString() },
    onCardPlaced: (String, androidx.compose.ui.geometry.Rect) -> Unit = { _, _ -> },
) {
    var renaming by remember { mutableStateOf<Board?>(null) }
    var confirmRestore by remember { mutableStateOf<Uri?>(null) }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) onBackup(uri)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore = uri
    }
    val painter = rememberItemPainter()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { CudoMessageHost(snackbar, fromTop = false) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreate,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New board") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new-board"),
            )
        },
    ) { padding ->
        val dir = LocalLayoutDirection.current
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 168.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(dir) + 16.dp,
                end = padding.calculateEndPadding(dir) + 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.padding(top = 16.dp, bottom = 8.dp, start = 4.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("Cudo", style = MaterialTheme.typography.displaySmall)
                        Text(
                            when (boards.size) {
                                0 -> "Your boards live here, on your phone."
                                1 -> "1 board"
                                else -> "${boards.size} boards"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BackupMenu(
                        canBackUp = boards.isNotEmpty(),
                        onBackup = { saveBackup.launch("Cudo backup ${today()}.zip") },
                        onRestore = { openBackup.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                    )
                }
            }
            if (boards.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { EmptyBoards() }
            }
            items(boards, key = { it.id }) { board ->
                BoardCard(
                    board = board,
                    painter = painter,
                    now = now,
                    onOpen = { onOpen(board) },
                    onRename = { renaming = board },
                    onDuplicate = { onDuplicate(board) },
                    onDelete = { onDelete(board) },
                    modifier = Modifier.animateItem().onGloballyPositioned { onCardPlaced(board.id, it.boundsInRoot()) },
                )
            }
        }
    }

    confirmRestore?.let { uri ->
        AlertDialog(
            modifier = Modifier.windowEnter(),
            onDismissRequest = { confirmRestore = null },
            title = { Text("Restore boards?") },
            text = {
                Text(
                    "Boards in the backup are added to your list. Nothing you have now is replaced: " +
                        "a board you already have stays as it is, and a different version comes in as a copy.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmRestore = null; onRestore(uri) }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = null }) { Text("Cancel") }
            },
        )
    }

    renaming?.let { board ->
        RenameDialog(
            current = board.name,
            onDismiss = { renaming = null },
            onRename = { name ->
                renaming = null
                onRename(board, name)
            },
        )
    }
}

/** The ⋮ menu by the title: back up every board to one file, or bring boards back from one. */
@Composable
private fun BackupMenu(canBackUp: Boolean, onBackup: () -> Unit, onRestore: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Backup options")
        }
        GrowMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Back up all boards")
                        Text(
                            if (canBackUp) "Save them and their photos in one file" else "Make a board first",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                leadingIcon = { Icon(ToolIcons.Export, null) },
                enabled = canBackUp,
                onClick = { open = false; onBackup() },
            )
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Restore from a backup")
                        Text("Bring boards back from a backup file", style = MaterialTheme.typography.bodySmall)
                    }
                },
                leadingIcon = { Icon(ToolIcons.Restore, null) },
                onClick = { open = false; onRestore() },
            )
        }
    }
}

@Composable
private fun EmptyBoards() {
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoardPreview(
            colorIndex = 0,
            modifier = Modifier.size(width = 180.dp, height = 135.dp).clip(RoundedCornerShape(20.dp)),
        )
        Spacer(Modifier.height(20.dp))
        Text("No boards yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            "Tap New board to start one.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoardCard(
    board: Board,
    painter: ItemPainter,
    now: Long,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(
                onClickLabel = "Open",
                onLongClickLabel = "Board options",
                onClick = onOpen,
                onLongClick = { menu = true },
            )
            .semantics { contentDescription = board.name },
    ) {
        BoardThumbnail(board, painter, Modifier.fillMaxWidth().aspectRatio(4f / 3f))
        Row(
            Modifier.padding(start = 14.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    board.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    editedText(board.updatedAt, now),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Options for ${board.name}")
                }
                GrowMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Filled.Edit, null) },
                        onClick = { menu = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(ToolIcons.Copy, null) },
                        onClick = { menu = false; onDuplicate() },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Filled.Delete, null) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}

/** A small picture of everything on the board, or the board's color sticky when it's empty. */
@Composable
fun BoardThumbnail(board: Board, painter: ItemPainter, modifier: Modifier = Modifier) {
    val bounds = itemsBounds(board.items)
    if (bounds == null) {
        BoardPreview(board.colorIndex, modifier)
        return
    }
    val canvas = LocalCanvasColors.current
    val accent = Brand.boardColor(board.colorIndex)
    Canvas(modifier.background(canvas.background).background(accent.copy(alpha = 0.08f)).clipToBounds()) {
        val cam = Camera().fitting(bounds, size.width, size.height, density, margin = 0.08f)
        with(painter) { drawBoard(board.items, cam, density) }
    }
}

/** The picture for a board with nothing on it yet: dot paper and a sticky note in the board's color. */
@Composable
fun BoardPreview(colorIndex: Int, modifier: Modifier = Modifier) {
    val canvas = LocalCanvasColors.current
    val accent = Brand.boardColor(colorIndex)
    Box(modifier.background(canvas.background).background(accent.copy(alpha = 0.12f))) {
        Canvas(Modifier.fillMaxSize()) {
            val gap = 14.dp.toPx()
            val points = ArrayList<Offset>()
            var y = gap / 2
            while (y < size.height) {
                var x = gap / 2
                while (x < size.width) {
                    points += Offset(x, y)
                    x += gap
                }
                y += gap
            }
            drawPoints(points, PointMode.Points, canvas.dot, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
        Canvas(
            Modifier
                .align(Alignment.Center)
                .size(56.dp)
                .rotate(-6f),
        ) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.10f),
                topLeft = Offset(2.dp.toPx(), 4.dp.toPx()),
                size = size,
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            drawRoundRect(color = accent, size = Size(size.width, size.height), cornerRadius = CornerRadius(4.dp.toPx()))
        }
    }
}
