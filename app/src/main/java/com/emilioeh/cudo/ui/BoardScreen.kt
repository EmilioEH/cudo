package com.emilioeh.cudo.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.emilioeh.cudo.data.PhotoImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.emilioeh.cudo.model.Look
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.emilioeh.cudo.edit.Align
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.data.Stitcher
import com.emilioeh.cudo.data.Collager
import com.emilioeh.cudo.model.Collage
import com.emilioeh.cudo.model.CollageCell
import com.emilioeh.cudo.model.CollageLayout
import com.emilioeh.cudo.model.StitchPart
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Defaults
import com.emilioeh.cudo.model.Device
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.Shape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.rememberTextMeasurer
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Width where the inner screen layout (side panel, tools down the side) takes over. */
val WIDE_LAYOUT = 600.dp

enum class Tool(val label: String, val icon: ImageVector, val kind: ItemKind?, val coming: String = "", val short: String = label) {
    Select("Select", ToolIcons.Select, null),
    Frame("Frame", ToolIcons.Frame, ItemKind.Frame),
    Sticky("Sticky note", ToolIcons.Sticky, ItemKind.Sticky, short = "Note"),
    Text("Text", ToolIcons.Text, ItemKind.Text),
    Box("Box", ToolIcons.Box, ItemKind.Box),
    Arrow("Arrow", ToolIcons.Arrow, ItemKind.Line),
    Photo("Photo", ToolIcons.Photo, null),
    More("More", ToolIcons.More, null),
    ;

    val ready get() = coming.isEmpty()
}

/** Saves a value only when it changed since the last save. */
private class Saver<T>(var last: T) {
    fun flush(current: T, save: (T) -> Unit) {
        if (current != last) {
            last = current
            save(current)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    board: Board,
    onSaveCamera: (Camera) -> Unit,
    onSaveItems: (List<Item>) -> Unit,
    onRename: (String) -> Unit,
    onBack: () -> Unit,
    startSelected: String? = null,
    startPicked: List<String> = emptyList(),
    photosDir: File? = null,
    photoSource: PhotoSource? = null,
) {
    val camera = remember(board.id) { mutableStateOf(board.camera) }
    val painter = rememberItemPainter()
    val photoScope = rememberCoroutineScope()
    val library = remember(board.id, photosDir) { photosDir?.let { PhotoLibrary(it, photoScope) } }
    painter.photos = photoSource ?: library
    val editor = remember(board.id) { BoardEditor(board.items, camera, painter).apply {
            select(startSelected)
            if (startPicked.isNotEmpty()) pickAll(startPicked)
        } }
    val cameraSaver = remember(board.id) { Saver(board.camera) }
    val itemsSaver = remember(board.id) { Saver(board.items) }
    val saveCamera by rememberUpdatedState(onSaveCamera)
    val saveItems by rememberUpdatedState(onSaveItems)
    var renaming by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }
    LaunchedEffect(editor.selectedId) { styling = false }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun tell(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    LaunchedEffect(editor.note) {
        editor.note?.let {
            tell(it)
            editor.note = null
        }
    }

    val context = LocalContext.current
    val importer = remember(context) { PhotoImporter(context.contentResolver) }
    var importing by remember { mutableStateOf(0) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        val dir = photosDir
        if (dir != null && uris.isNotEmpty()) {
            importing = uris.size
            scope.launch {
                val added = withContext(Dispatchers.IO) { uris.mapNotNull { importer.import(it, dir) } }
                importing = 0
                editor.addPhotos(added)
                when (val failed = uris.size - added.size) {
                    0 -> Unit
                    1 -> tell(if (uris.size == 1) "That photo couldn't be added." else "One photo couldn't be added.")
                    else -> tell("$failed photos couldn't be added.")
                }
            }
        }
    }

    // Stitching: the screen opens when the editor asks, after picking screenshots if it needs them.
    var stitchParts by remember { mutableStateOf<List<StitchPart>?>(null) }
    var stitching by remember { mutableStateOf(false) }
    var stitchAdding by remember { mutableStateOf(0) }
    var stitchAcross by remember { mutableStateOf(false) }
    fun closeStitch() {
        editor.stitchAsk = null
        stitchParts = null
    }
    val stitchPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        val dir = photosDir
        if (dir == null || uris.isEmpty()) {
            if (stitchParts == null) closeStitch()
        } else {
            if (stitchParts == null) stitchParts = emptyList()
            stitchAdding = uris.size
            scope.launch {
                val added = withContext(Dispatchers.IO) { uris.mapNotNull { importer.import(it, dir) } }
                stitchAdding = 0
                val now = (stitchParts ?: emptyList()) + added.map { StitchPart(it.src) }
                stitchParts = now
                when (val failed = uris.size - added.size) {
                    0 -> Unit
                    1 -> tell(if (uris.size == 1) "That screenshot couldn't be added." else "One screenshot couldn't be added.")
                    else -> tell("$failed screenshots couldn't be added.")
                }
                if (now.isEmpty()) closeStitch()
            }
        }
    }
    val pickScreenshots = { stitchPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(editor.stitchAsk) {
        val ask = editor.stitchAsk
        if (ask != null && stitchParts == null) {
            stitchAcross = ask.across
            when {
                !ask.fromPhone -> stitchParts = ask.parts
                photosDir == null -> {
                    tell("Photos can't be added here.")
                    closeStitch()
                }
                else -> pickScreenshots()
            }
        }
    }
    fun finishStitch() {
        val ask = editor.stitchAsk ?: return
        val parts = stitchParts ?: return
        val dir = photosDir
        if (dir == null) {
            tell("Photos can't be stitched here.")
            return
        }
        stitching = true
        scope.launch {
            val photo = withContext(Dispatchers.IO) { Stitcher.stitch(dir, parts, stitchAcross) }
            stitching = false
            if (photo == null) {
                tell("Those screenshots couldn't be stitched.")
            } else {
                editor.finishStitch(photo, ask, parts, stitchAcross)
                closeStitch()
            }
        }
    }

    // Collages: the screen opens when the editor asks, after picking photos if it needs them.
    var collage by remember { mutableStateOf<Collage?>(null) }
    var collaging by remember { mutableStateOf(false) }
    var collageAdding by remember { mutableStateOf(0) }
    var replacingCell by remember { mutableStateOf<Int?>(null) }
    fun closeCollage() {
        editor.collageAsk = null
        collage = null
        replacingCell = null
    }
    val collagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        val dir = photosDir
        if (dir == null || uris.isEmpty()) {
            if (collage == null) closeCollage()
        } else {
            if (collage == null) collage = Collage()
            collageAdding = uris.size
            scope.launch {
                val added = withContext(Dispatchers.IO) { uris.mapNotNull { importer.import(it, dir) } }
                collageAdding = 0
                val was = collage ?: Collage()
                val cells = was.cells + added.map { CollageCell(it.src) }
                // A layout that no longer fits everyone moves up to one that does.
                val now = when {
                    was.cells.isEmpty() -> Collage.of(cells.map { it.src })
                    cells.size > was.layoutKind.count && was.cells.size == was.layoutKind.count ->
                        was.copy(cells = cells, layout = CollageLayout.forCount(cells.size).name)
                    else -> was.copy(cells = cells)
                }
                collage = now
                when (val failed = uris.size - added.size) {
                    0 -> Unit
                    1 -> tell(if (uris.size == 1) "That photo couldn't be added." else "One photo couldn't be added.")
                    else -> tell("$failed photos couldn't be added.")
                }
                if (now.cells.isEmpty()) closeCollage()
            }
        }
    }
    val replacePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val dir = photosDir
        val at = replacingCell
        replacingCell = null
        if (dir != null && uri != null && at != null) {
            scope.launch {
                val added = withContext(Dispatchers.IO) { importer.import(uri, dir) }
                val was = collage ?: return@launch
                if (added == null) {
                    tell("That photo couldn't be added.")
                } else if (at < was.cells.size) {
                    collage = was.copy(cells = was.cells.toMutableList().also { it[at] = CollageCell(added.src) })
                }
            }
        }
    }
    val pickCollagePhotos = { collagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(editor.collageAsk) {
        val ask = editor.collageAsk
        if (ask != null && collage == null) {
            when {
                !ask.fromPhone -> collage = ask.collage
                photosDir == null -> {
                    tell("Photos can't be added here.")
                    closeCollage()
                }
                else -> pickCollagePhotos()
            }
        }
    }
    fun finishCollage() {
        val ask = editor.collageAsk ?: return
        val made = collage ?: return
        val dir = photosDir
        if (dir == null) {
            tell("Collages can't be made here.")
            return
        }
        // Only the photos that show are kept with it.
        val kept = made.copy(cells = made.shown)
        collaging = true
        scope.launch {
            val photo = withContext(Dispatchers.IO) { Collager.make(dir, kept) }
            collaging = false
            if (photo == null) {
                tell("That collage couldn't be made.")
            } else {
                editor.finishCollage(photo, ask, kept)
                closeCollage()
            }
        }
    }

    fun flushAll() {
        cameraSaver.flush(camera.value, saveCamera)
        itemsSaver.flush(editor.items, saveItems)
    }

    // Autosave shortly after things stop changing, when the app goes to the background,
    // and when the board closes.
    LaunchedEffect(board.id) {
        snapshotFlow { camera.value }.collectLatest {
            delay(700)
            cameraSaver.flush(it, saveCamera)
        }
    }
    LaunchedEffect(board.id) {
        snapshotFlow { editor.items }.collectLatest {
            delay(400)
            itemsSaver.flush(it, saveItems)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, board.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) flushAll()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            flushAll()
        }
    }

    val leave = {
        editor.finishEditing()
        flushAll()
        onBack()
    }
    BackHandler { if (!editor.back()) leave() }
    BackHandler(enabled = editor.stitchAsk != null && stitchParts != null) { if (!stitching) closeStitch() }
    BackHandler(enabled = editor.collageAsk != null && collage != null) { if (!collaging) closeCollage() }

    val onTool: (Tool) -> Unit = { tool ->
        when {
            !tool.ready -> tell(tool.coming)
            tool == Tool.Photo -> {
                editor.finishEditing()
                editor.placing = null
                if (photosDir == null) {
                    tell("Photos can't be added here.")
                } else {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
            tool.kind == ItemKind.Sticky || tool.kind == ItemKind.Text -> {
                editor.finishEditing()
                editor.placeInView(tool.kind)
            }
            else -> {
                editor.finishEditing()
                editor.select(null)
                editor.placing = tool.kind
            }
        }
    }
    val current = when (editor.placing) {
        ItemKind.Box -> Tool.Box
        ItemKind.Frame -> Tool.Frame
        ItemKind.Line -> Tool.Arrow
        else -> Tool.Select
    }

    TypingRoom(editor)
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalCanvasColors.current.background)) {
        val wide = maxWidth >= WIDE_LAYOUT
        val selected = editor.selected
        val picked = editor.picked
        val showHint = editor.items.isEmpty() && editor.editingId == null && editor.placing == null && importing == 0
        val cropping = editor.croppingId != null
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    BoardCanvas(editor, painter, Modifier.fillMaxSize())
                    EditOverlay(editor, painter)
                    if (showHint) EmptyHint(Modifier.align(Alignment.Center).padding(horizontal = 96.dp))
                    Box(
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Start + WindowInsetsSides.Top + WindowInsetsSides.Bottom,
                                ),
                            ),
                    ) {
                        TopBar(
                            name = board.name,
                            editor = editor,
                            onBack = leave,
                            onRename = { renaming = true },
                            modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(12.dp),
                        )
                        PlaceHint(editor, Modifier.align(Alignment.TopCenter).padding(top = 76.dp))
                        TopNotes(editor, importing, Modifier.align(Alignment.TopCenter).padding(top = 76.dp))
                        if (!cropping) {
                            ToolBar(
                                vertical = true,
                                current = current,
                                onTool = onTool,
                                editor = editor,
                                modifier = Modifier.align(Alignment.CenterStart).padding(12.dp),
                            )
                        } else {
                            CropBar(editor, Modifier.align(Alignment.BottomCenter).padding(12.dp))
                        }
                        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = if (cropping) 84.dp else 16.dp))
                    }
                    DoneTyping(editor, Modifier.align(Alignment.BottomCenter))
                }
                SidePanel(
                    name = board.name,
                    camera = camera,
                    editor = editor,
                    painter = painter,
                    onRename = { renaming = true },
                    modifier = Modifier.width(300.dp).fillMaxHeight(),
                )
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                BoardCanvas(editor, painter, Modifier.fillMaxSize())
                EditOverlay(editor, painter)
                if (showHint) EmptyHint(Modifier.align(Alignment.Center).padding(horizontal = 32.dp))
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    TopBar(
                        name = board.name,
                        editor = editor,
                        onBack = leave,
                        onRename = { renaming = true },
                        modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(12.dp),
                    )
                    PlaceHint(editor, Modifier.align(Alignment.TopCenter).padding(top = 76.dp))
                    TopNotes(editor, importing, Modifier.align(Alignment.TopCenter).padding(top = 76.dp))
                    if (cropping) {
                        CropBar(editor, Modifier.align(Alignment.BottomCenter).padding(12.dp))
                    } else if (picked.isNotEmpty() && editor.editingId == null) {
                        Chrome(
                            Modifier.align(Alignment.BottomCenter).padding(12.dp),
                            shape = RoundedCornerShape(22.dp),
                        ) {
                            if (selected != null) {
                                SelectionControls(
                                    editor,
                                    selected,
                                    Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    onStyle = { styling = true },
                                )
                            } else {
                                GroupControls(editor, picked, Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                            }
                        }
                    } else if (editor.editingId == null) {
                        ToolBar(
                            vertical = false,
                            current = current,
                            onTool = onTool,
                            editor = editor,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                        )
                    }
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
                }
                DoneTyping(editor, Modifier.align(Alignment.BottomCenter))
            }
        }
        val ask = editor.stitchAsk
        val parts = stitchParts
        if (ask != null && parts != null) {
            StitchScreen(
                parts = parts,
                photos = photoSource ?: library,
                onChange = { stitchParts = it },
                onCancel = { closeStitch() },
                onDone = { finishStitch() },
                onAdd = if (photosDir != null) pickScreenshots else null,
                working = stitching,
                adding = stitchAdding,
                snackbar = snackbar,
                editing = ask.editing != null,
                across = stitchAcross,
                onAcross = { across ->
                    stitchAcross = across
                    stitchParts = parts.map { it.untrimmed() }
                },
            )
        }
        val collageAsk = editor.collageAsk
        val shown = collage
        if (collageAsk != null && shown != null) {
            CollageScreen(
                collage = shown,
                photos = photoSource ?: library,
                onChange = { collage = it },
                onCancel = { closeCollage() },
                onDone = { finishCollage() },
                onAdd = if (photosDir != null) pickCollagePhotos else null,
                onReplace = if (photosDir != null) { at ->
                    replacingCell = at
                    replacePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } else null,
                working = collaging,
                adding = collageAdding,
                snackbar = snackbar,
                editing = collageAsk.editing != null,
            )
        }
    }

    val styled = editor.selected
    if (styling && styled != null && !styled.locked && editor.editingId == null && editor.croppingId == null) {
        ModalBottomSheet(onDismissRequest = { styling = false }) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            ) {
                Text("Style", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 4.dp))
                StyleControls(editor, styled, painter)
            }
        }
    }

    ExportDialog(editor, board.name, photosDir, photoSource ?: library, ::tell)

    if (renaming) {
        RenameDialog(
            current = board.name,
            onDismiss = { renaming = false },
            onRename = { name ->
                renaming = false
                onRename(name)
            },
        )
    }
}

/** The text box shown over a sticky or text item while you type in it. */
@Composable
private fun EditOverlay(editor: BoardEditor, painter: ItemPainter) {
    val item = editor.editing ?: return
    val d = LocalDensity.current.density
    val z = editor.camera.value.zoom
    val sx = editor.screenX(item.x)
    val sy = editor.screenY(item.y)
    val wPx = item.w * z * d
    val hPx = item.h * z * d
    val sticky = item.kind == ItemKind.Sticky
    var value by remember(item.id) { mutableStateOf(TextFieldValue(item.text, TextRange(item.text.length))) }
    val focus = remember(item.id) { FocusRequester() }
    LaunchedEffect(item.id) { focus.requestFocus() }
    val font = if (sticky) painter.stickyFont(item) else item.fontSize
    val color = painter.textInk(item)

    CompositionLocalProvider(LocalDensity provides Density(d, 1f)) {
        Box(
            Modifier
                .offset { IntOffset((sx - wPx / 2).roundToInt(), (sy - hPx / 2).roundToInt()) }
                .size(with(LocalDensity.current) { wPx.toDp() }, with(LocalDensity.current) { hPx.toDp() })
                .graphicsLayer { rotationZ = item.rotation }
                .pointerInput(item.id) { detectTapGestures { focus.requestFocus() } }
                .padding(if (sticky) (Defaults.STICKY_PADDING * z).dp else 0.dp),
            contentAlignment = if (sticky) Alignment.Center else Alignment.TopStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = {
                    value = it
                    editor.setText(it.text)
                },
                textStyle = painter.textStyle(item, font * z, color),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .testTag("typing"),
            )
        }
    }
}

/**
 * Tells the editor how much of the board the top bar, the keyboard and the Done button cover, so
 * the text you're typing stays in sight. Kept apart so only this redraws as the keyboard slides.
 */
@Composable
private fun TypingRoom(editor: BoardEditor) {
    val d = LocalDensity.current
    val keyboard = WindowInsets.ime.getBottom(d)
    val navigation = WindowInsets.navigationBars.getBottom(d)
    val top = WindowInsets.safeDrawing.getTop(d) + with(d) { TYPING_TOP_ROOM.toPx() }
    val below = maxOf(keyboard, navigation) + with(d) { TYPING_DONE_ROOM.toPx() }
    SideEffect { editor.typingRoom(top, below) }
}

/** Room for the top bar above the text being typed. */
private val TYPING_TOP_ROOM = 76.dp
/** Room for the Done button above the keyboard. */
private val TYPING_DONE_ROOM = 68.dp

/** A Done button just above the keyboard while typing. */
@Composable
private fun DoneTyping(editor: BoardEditor, modifier: Modifier = Modifier) {
    if (editor.editingId == null) return
    Box(modifier.imePadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
        Chrome(Modifier.padding(12.dp)) {
            Row(
                Modifier
                    .clickable(role = Role.Button) {
                        editor.finishEditing()
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Done", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun EmptyHint(modifier: Modifier = Modifier) {
    Text(
        "Tap Note or Text to add one, Box to draw a highlight, or Photo to add pictures.\nUse two fingers to move around and pinch to zoom.",
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** Short notes at the top of the board: photos being added, or how cropping works. */
@Composable
private fun TopNotes(editor: BoardEditor, importing: Int, modifier: Modifier = Modifier) {
    val text = when {
        importing > 0 -> if (importing == 1) "Adding your photo…" else "Adding $importing photos…"
        editor.croppingId != null -> "Drag a corner or edge to crop. Drag inside to move it."
        editor.addMode -> "Tap items to add or remove them"
        else -> return
    }
    Chrome(modifier.padding(horizontal = 16.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

/** Cancel, Reset and Done while cropping a photo. */
@Composable
private fun CropBar(editor: BoardEditor, modifier: Modifier = Modifier) {
    Chrome(modifier, shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            LabeledButton(ToolIcons.Undo, "Cancel", editor::cancelCrop, description = "Cancel crop")
            LabeledButton(ToolIcons.Photo, "Reset", editor::resetCrop, description = "Show the whole photo")
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(role = Role.Button, onClick = editor::finishCrop)
                    .semantics(mergeDescendants = true) { contentDescription = "Done cropping" }
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimary)
                Text("Done", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun PlaceHint(editor: BoardEditor, modifier: Modifier = Modifier) {
    val text = when (editor.placing) {
        ItemKind.Box -> if (editor.boxShape == Shape.Box) {
            "Drag over what you want to box"
        } else {
            "Drag to draw a ${editor.boxShape.label.lowercase()}, or tap for one"
        }
        ItemKind.Frame -> "Drag to draw a frame, or tap for one at ${editor.frameDevice.label} size"
        ItemKind.Line -> if (editor.lineHeads) {
            "Drag from one item to another to connect them with an arrow"
        } else {
            "Drag from one item to another to connect them with a line"
        }
        else -> return
    }
    Chrome(modifier.padding(horizontal = 16.dp)) {
        Text(
            text,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun TopBar(
    name: String,
    editor: BoardEditor,
    onBack: () -> Unit,
    onRename: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val camera = editor.camera
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Chrome {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to boards")
            }
        }
        Chrome(Modifier.weight(1f, fill = false).widthIn(min = 64.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clickable(onClickLabel = "Rename board", role = Role.Button, onClick = onRename)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
            )
        }
        Spacer(Modifier.weight(0.001f))
        Chrome {
            Row {
                IconButton(
                    onClick = editor::undo,
                    enabled = editor.canUndo,
                    modifier = Modifier.alpha(if (editor.canUndo) 1f else 0.35f),
                ) {
                    Icon(ToolIcons.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = editor::redo,
                    enabled = editor.canRedo,
                    modifier = Modifier.alpha(if (editor.canRedo) 1f else 0.35f),
                ) {
                    Icon(ToolIcons.Redo, contentDescription = "Redo")
                }
            }
        }
        Chrome {
            IconButton(onClick = { editor.exportTarget = BoardEditor.EXPORT_BOARD }) {
                Icon(ToolIcons.Export, contentDescription = "Export board")
            }
        }
        Chrome {
            val percent = camera.value.zoomPercent
            Text(
                "$percent%",
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clickable(onClickLabel = "Reset zoom to 100%", role = Role.Button) {
                        camera.value = camera.value.withZoom(1f)
                    }
                    .widthIn(min = 60.dp)
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .semantics { contentDescription = "Zoom $percent percent" },
            )
        }
    }
}

@Composable
private fun ToolBar(vertical: Boolean, current: Tool, onTool: (Tool) -> Unit, editor: BoardEditor, modifier: Modifier = Modifier) {
    val button: @Composable (Tool) -> Unit = { tool ->
        if (tool == Tool.Select) {
            PointerButton(editor, on = current == Tool.Select) { onTool(Tool.Select) }
        } else if (tool == Tool.Arrow) {
            LineToolButton(editor, on = current == Tool.Arrow) { onTool(Tool.Arrow) }
        } else if (tool == Tool.Frame) {
            FrameToolButton(editor, on = current == Tool.Frame) { onTool(Tool.Frame) }
        } else if (tool == Tool.Box) {
            ShapeToolButton(editor, on = current == Tool.Box) { onTool(Tool.Box) }
        } else if (tool == Tool.More) {
            MoreToolButton(editor)
        } else {
            ToolButton(tool, tool == current) { onTool(tool) }
        }
    }
    Chrome(modifier, shape = RoundedCornerShape(22.dp)) {
        if (vertical) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Tool.entries.forEach { button(it) }
            }
        } else {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(4.dp),
            ) {
                Tool.entries.forEach { button(it) }
            }
        }
    }
}

/**
 * The pointer: shows Move or Select, whichever is in use, and opens a menu to switch.
 * Move drags the board with one finger; Select draws a box to pick several items.
 */
@Composable
private fun PointerButton(editor: BoardEditor, on: Boolean, onPick: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val move = editor.panMode
    Box {
        LabeledButton(
            if (move) ToolIcons.Move else ToolIcons.Select,
            if (move) "Move" else "Select",
            { open = true },
            on = on,
            description = if (move) "Move. Tap to switch" else "Select. Tap to switch",
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fun choose(pan: Boolean) {
                editor.panMode = pan
                onPick()
                open = false
            }
            PointerRow(ToolIcons.Move, "Move", "One finger moves the board", chosen = move) { choose(true) }
            PointerRow(ToolIcons.Select, "Select", "One finger draws a box to pick items", chosen = !move) { choose(false) }
        }
    }
}

/** The arrow tool: shows Arrow or Line, whichever it makes, and opens a menu to pick. */
@Composable
private fun LineToolButton(editor: BoardEditor, on: Boolean, onPick: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val heads = editor.lineHeads
    Box {
        LabeledButton(
            if (heads) ToolIcons.Arrow else ToolIcons.Line,
            if (heads) "Arrow" else "Line",
            { open = true },
            on = on,
            description = if (heads) "Arrow. Tap to pick arrow or line" else "Line. Tap to pick arrow or line",
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fun choose(arrow: Boolean) {
                editor.lineHeads = arrow
                onPick()
                open = false
            }
            PointerRow(ToolIcons.Arrow, "Arrow", "Points from one item to another", chosen = on && heads) { choose(true) }
            PointerRow(ToolIcons.Line, "Line", "A plain line, no arrowhead", chosen = on && !heads) { choose(false) }
        }
    }
}

/** The frame tool: opens a menu of screen sizes. A tap on the board makes a frame that size. */
@Composable
private fun FrameToolButton(editor: BoardEditor, on: Boolean, onPick: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        LabeledButton(ToolIcons.Frame, "Frame", { open = true }, on = on, description = "Frame. Tap to pick a screen size")
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (d in Device.entries) {
                PointerRow(ToolIcons.Frame, d.label, "${d.w} by ${d.h}", chosen = on && editor.frameDevice == d) {
                    editor.frameDevice = d
                    onPick()
                    open = false
                }
            }
        }
    }
}

fun shapeIcon(shape: Shape): ImageVector = when (shape) {
    Shape.Box, Shape.Rounded -> ToolIcons.Box
    Shape.Circle -> ToolIcons.Circle
    Shape.Diamond -> ToolIcons.Diamond
    Shape.Triangle -> ToolIcons.Triangle
}

private fun shapeNote(shape: Shape) = when (shape) {
    Shape.Box, Shape.Rounded -> "Round its corners in Style"
    Shape.Circle -> "Round, or an oval if you stretch it"
    Shape.Diamond -> "A decision in a flow chart"
    Shape.Triangle -> "Point it any way by turning it"
}

/** The shape tool: shows the shape it draws and opens a menu to pick another. */
@Composable
private fun ShapeToolButton(editor: BoardEditor, on: Boolean, onPick: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val shape = editor.boxShape
    Box {
        LabeledButton(shapeIcon(shape), shape.short, { open = true }, on = on, description = "${shape.label}. Tap to pick a shape")
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (s in Shape.picks) {
                PointerRow(shapeIcon(s), s.label, shapeNote(s), chosen = on && shape == s) {
                    editor.boxShape = s
                    onPick()
                    open = false
                }
            }
        }
    }
}

/** More tools: stitching screenshots, and collages. */
@Composable
private fun MoreToolButton(editor: BoardEditor) {
    var open by remember { mutableStateOf(false) }
    Box {
        LabeledButton(ToolIcons.More, "More", { open = true }, description = "More tools")
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PointerRow(ToolIcons.Stitch, "Stitch screenshots", "Join them into one picture", chosen = false) {
                open = false
                editor.stitchFromPhone()
            }
            PointerRow(ToolIcons.Collage, "Collage", "Lay out photos in a grid", chosen = false) {
                open = false
                editor.collageFromPhone()
            }
        }
    }
}

/** Changes the selected box to another shape. */
@Composable
private fun ShapeButton(editor: BoardEditor, item: Item) {
    var open by remember { mutableStateOf(false) }
    Box {
        LabeledButton(shapeIcon(item.shape), "Shape", { open = true }, description = "Change shape")
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (s in Shape.picks) {
                PointerRow(shapeIcon(s), s.label, null, chosen = item.shape == s) {
                    editor.setShape(s)
                    open = false
                }
            }
        }
    }
}

/** Straight, curved or angled, for the selected line. */
@Composable
private fun RouteButton(editor: BoardEditor, item: Item) {
    var open by remember { mutableStateOf(false) }
    val icon = when (item.route) {
        Route.Straight -> ToolIcons.RouteStraight
        Route.Curved -> ToolIcons.RouteCurved
        Route.Angled -> ToolIcons.RouteAngled
    }
    Box {
        LabeledButton(icon, "Type", { open = true }, description = "Line type")
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun row(i: ImageVector, route: Route, note: String) =
                PointerRow(i, route.name, note, chosen = item.route == route) {
                    editor.setRoute(route)
                    open = false
                }
            row(ToolIcons.RouteStraight, Route.Straight, "The shortest way across")
            row(ToolIcons.RouteCurved, Route.Curved, "A smooth bend")
            row(ToolIcons.RouteAngled, Route.Angled, "Square corners, like a flow chart")
        }
    }
}

/** Arrowheads on the selected line: none, at the end, at the start, or both. */
@Composable
private fun EndsButton(editor: BoardEditor, item: Item) {
    var open by remember { mutableStateOf(false) }
    val icon = when {
        item.startHead && item.endHead -> ToolIcons.EndsBoth
        item.endHead -> ToolIcons.EndsEnd
        item.startHead -> ToolIcons.EndsStart
        else -> ToolIcons.EndsNone
    }
    Box {
        LabeledButton(icon, "Ends", { open = true }, description = "Arrowheads")
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun row(i: ImageVector, label: String, start: Boolean, end: Boolean) =
                PointerRow(i, label, null, chosen = item.startHead == start && item.endHead == end) {
                    editor.setHeads(start, end)
                    open = false
                }
            row(ToolIcons.EndsEnd, "Arrow at the end", false, true)
            row(ToolIcons.EndsStart, "Arrow at the start", true, false)
            row(ToolIcons.EndsBoth, "Arrows at both ends", true, true)
            row(ToolIcons.EndsNone, "No arrows", false, false)
        }
    }
}

@Composable
private fun PointerRow(icon: ImageVector, label: String, note: String?, chosen: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                if (note != null) {
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
        trailingIcon = if (chosen) {
            { Icon(Icons.Filled.Check, contentDescription = "In use", tint = MaterialTheme.colorScheme.primary) }
        } else {
            null
        },
        onClick = onClick,
        modifier = Modifier.semantics { selected = chosen },
    )
}

@Composable
private fun ToolButton(tool: Tool, selected: Boolean, onClick: () -> Unit) {
    LabeledButton(tool.icon, tool.short, onClick, on = selected, dim = !tool.ready, description = tool.label)
}

/** An icon with its name written under it, so every button says what it does. */
@Composable
private fun LabeledButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    on: Boolean = false,
    dim: Boolean = false,
    description: String = label,
    toggle: Boolean = false,
) {
    val tint = if (on) MaterialTheme.colorScheme.primary else LocalCanvasColors.current.chromeContent
    Column(
        Modifier
            .widthIn(min = 46.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                if (toggle || on) this.selected = on
            }
            .padding(horizontal = 2.dp)
            .alpha(if (dim) 0.4f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            maxLines = 1,
            color = tint,
            modifier = Modifier.padding(top = 3.dp).clearAndSetSemantics { },
        )
    }
}

/** Colors and actions for the selected item: on the bottom bar of the cover screen, in the side panel inside. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectionControls(
    editor: BoardEditor,
    item: Item,
    modifier: Modifier = Modifier,
    wrap: Boolean = false,
    onStyle: (() -> Unit)? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!item.locked && item.kind != ItemKind.Photo) {
            var picking by remember { mutableStateOf(false) }
            val dots: @Composable () -> Unit = {
                for (c in Palette.argb) ColorDot(c, selected = item.mainColor == c, onClick = { editor.setMainColor(c) })
                val custom = item.mainColor.takeIf { it != Look.NONE && it !in Palette.argb }
                if (custom != null) ColorDot(custom, selected = true, onClick = { picking = true })
                MoreColorsQuick { picking = true }
            }
            if (wrap) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) { dots() }
            } else {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) { dots() }
            }
            if (picking) {
                ColorPickerDialog(
                    initial = item.mainColor.takeIf { it != Look.NONE } ?: Palette.argb[Palette.RED],
                    onDismiss = { picking = false },
                    onPick = {
                        picking = false
                        editor.setMainColor(it)
                    },
                )
            }
        }
        val actions: @Composable () -> Unit = {
            if (!item.locked) {
                if (item.kind == ItemKind.Box) {
                    ShapeButton(editor, item)
                    LabeledButton(ToolIcons.Outline, "Outline", { editor.setFilled(false) }, on = !item.hasFill, description = "Outline ${item.shape.label.lowercase()}", toggle = true)
                    LabeledButton(ToolIcons.Filled, "Filled", { editor.setFilled(true) }, on = item.hasFill, description = "Filled ${item.shape.label.lowercase()}", toggle = true)
                } else if (item.kind == ItemKind.Photo) {
                    LabeledButton(ToolIcons.Crop, "Crop", editor::startCrop, description = "Crop photo")
                    if (item.isStitch) LabeledButton(ToolIcons.Stitch, "Edit stitch", editor::editStitch)
                    if (item.isCollage) LabeledButton(ToolIcons.Collage, "Edit collage", editor::editCollage)
                    LabeledButton(ToolIcons.Export, "Export", { editor.exportTarget = item.id }, description = when { item.isStitch -> "Export stitch"; item.isCollage -> "Export collage"; else -> "Export photo" })
                } else if (item.kind == ItemKind.Frame) {
                    var naming by remember { mutableStateOf(false) }
                    LabeledButton(Icons.Filled.Edit, "Name", { naming = true }, description = "Name frame")
                    LabeledButton(ToolIcons.Export, "Export", { editor.exportTarget = item.id }, description = "Export frame")
                    if (naming) {
                        RenameDialog(
                            current = item.frameTitle(),
                            onDismiss = { naming = false },
                            onRename = {
                                naming = false
                                editor.setTitle(it)
                            },
                            title = "Name frame",
                        )
                    }
                } else if (item.kind == ItemKind.Line) {
                    EndsButton(editor, item)
                    RouteButton(editor, item)
                } else {
                    LabeledButton(Icons.Filled.Edit, "Edit", { editor.startEditing(item.id) }, description = "Edit text")
                }
                if (onStyle != null) LabeledButton(ToolIcons.Style, "Style", onStyle)
                SelectMoreButton(editor)
                ArrangeButton(editor)
                LabeledButton(ToolIcons.Copy, "Duplicate", editor::duplicate)
                LabeledButton(Icons.Filled.Lock, "Lock", editor::toggleLock)
                LabeledButton(Icons.Filled.Delete, "Delete", editor::delete)
            } else {
                LabeledButton(ToolIcons.Unlock, "Unlock", editor::toggleLock)
                SelectMoreButton(editor)
                Text(
                    "Locked. Unlock to move or change it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp),
                )
            }
        }
        if (wrap) {
            FlowRow(verticalArrangement = Arrangement.Center) { actions() }
        } else {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) { actions() }
        }
    }
}

/** Select more: while it's on, taps add or take away items. */
@Composable
private fun SelectMoreButton(editor: BoardEditor) {
    LabeledButton(
        ToolIcons.SelectMore,
        "Select more",
        { editor.addMode = !editor.addMode },
        on = editor.addMode,
        toggle = true,
    )
}

/** One Arrange button with the four ways to change what sits in front. */
@Composable
private fun ArrangeButton(editor: BoardEditor) {
    var open by remember { mutableStateOf(false) }
    Box {
        LabeledButton(ToolIcons.Arrange, "Arrange", { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val forward = editor.canBringForward
            val backward = editor.canSendBackward
            MenuRow(ToolIcons.ToFront, "Bring to front", forward) { editor.bringToFront(); open = false }
            // The one-step moves keep the menu open, so a few taps can walk an item through a pile.
            MenuRow(ToolIcons.Forward, "Bring forward", forward) { editor.bringForward() }
            MenuRow(ToolIcons.Backward, "Send backward", backward) { editor.sendBackward() }
            MenuRow(ToolIcons.ToBack, "Send to back", backward) { editor.sendToBack(); open = false }
        }
    }
}

/** Align and even spacing for two or more picked items. */
@Composable
private fun AlignButton(editor: BoardEditor, count: Int) {
    var open by remember { mutableStateOf(false) }
    Box {
        LabeledButton(ToolIcons.AlignItemsLeft, "Align", { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fun pick(how: Align) { editor.align(how); open = false }
            MenuRow(ToolIcons.AlignItemsLeft, "Align left", true) { pick(Align.Left) }
            MenuRow(ToolIcons.AlignItemsCenter, "Align centers", true) { pick(Align.Center) }
            MenuRow(ToolIcons.AlignItemsRight, "Align right", true) { pick(Align.Right) }
            HorizontalDivider()
            MenuRow(ToolIcons.AlignItemsTop, "Align top", true) { pick(Align.Top) }
            MenuRow(ToolIcons.AlignItemsMiddle, "Align middles", true) { pick(Align.Middle) }
            MenuRow(ToolIcons.AlignItemsBottom, "Align bottom", true) { pick(Align.Bottom) }
            HorizontalDivider()
            val three = count >= 3
            MenuRow(ToolIcons.SpaceAcross, "Space evenly across", three, if (three) null else "Pick 3 or more") {
                editor.spaceEvenly(across = true); open = false
            }
            MenuRow(ToolIcons.SpaceDown, "Space evenly down", three, if (three) null else "Pick 3 or more") {
                editor.spaceEvenly(across = false); open = false
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, enabled: Boolean, note: String? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column {
                Text(label)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall)
            }
        },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
        onClick = onClick,
        enabled = enabled,
    )
}

/** Actions for two or more picked items: on the bottom bar of the cover screen, in the side panel inside. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupControls(editor: BoardEditor, picked: List<Item>, modifier: Modifier = Modifier, wrap: Boolean = false) {
    val anyUnlocked = picked.any { !it.locked }
    val actions: @Composable () -> Unit = {
        Text(
            if (editor.pickedGroup != null) "Group of ${picked.size}" else "${picked.size} picked",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        if (editor.canStitchPicked) LabeledButton(ToolIcons.Stitch, "Stitch", editor::stitchPicked, description = "Stitch picked photos")
        if (editor.canCollagePicked) LabeledButton(ToolIcons.Collage, "Collage", editor::collagePicked, description = "Make a collage of picked photos")
        if (editor.canGroup) LabeledButton(ToolIcons.Group, "Group", editor::group, description = "Group picked items")
        if (editor.canUngroup) LabeledButton(ToolIcons.Ungroup, "Ungroup", editor::ungroup, description = "Ungroup picked items")
        AlignButton(editor, picked.size)
        SelectMoreButton(editor)
        ArrangeButton(editor)
        LabeledButton(ToolIcons.Copy, "Duplicate", editor::duplicate)
        LabeledButton(ToolIcons.Export, "Export", { editor.exportTarget = BoardEditor.EXPORT_PICKED }, description = "Export picked items")
        if (anyUnlocked) {
            LabeledButton(Icons.Filled.Lock, "Lock", editor::toggleLock)
            LabeledButton(Icons.Filled.Delete, "Delete", editor::delete)
        } else {
            LabeledButton(ToolIcons.Unlock, "Unlock", editor::toggleLock)
        }
    }
    if (wrap) {
        FlowRow(modifier, verticalArrangement = Arrangement.Center) { actions() }
    } else {
        Row(
            modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) { actions() }
    }
}

/** The rainbow button for any color, on the quick color row. */
@Composable
private fun MoreColorsQuick(onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "More colors" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759),
                            Color(0xFF007AFF), Color(0xFFAF52DE), Color(0xFFFF3B30),
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White))
        }
    }
}

@Composable
private fun SidePanel(
    name: String,
    camera: MutableState<Camera>,
    editor: BoardEditor,
    painter: ItemPainter,
    onRename: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier) {
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.End + WindowInsetsSides.Top + WindowInsetsSides.Bottom,
                        ),
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                PanelLabel("Board")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onRename) {
                        Icon(Icons.Filled.Edit, contentDescription = "Rename board")
                    }
                }
                Spacer(Modifier.height(20.dp))
                PanelLabel("Zoom")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { camera.value = camera.value.withZoom(Camera.nextStepDown(camera.value.zoom)) }) {
                        Icon(ToolIcons.Minus, contentDescription = "Zoom out")
                    }
                    Text(
                        "${camera.value.zoomPercent}%",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(64.dp),
                    )
                    IconButton(onClick = { camera.value = camera.value.withZoom(Camera.nextStepUp(camera.value.zoom)) }) {
                        Icon(ToolIcons.Plus, contentDescription = "Zoom in")
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = "Reset zoom to 100%") { camera.value = camera.value.withZoom(1f) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                Spacer(Modifier.height(20.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(20.dp))
                val selected = editor.selected
                val picked = editor.picked
                PanelLabel(
                    when {
                        selected != null -> kindName(selected)
                        picked.size > 1 -> "Several items"
                        else -> "Selection"
                    },
                )
                if (editor.croppingId != null) {
                    Text(
                        "Cropping. Tap Done when it looks right, or Cancel to leave it as it was.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (picked.size > 1) {
                    GroupControls(editor, picked, wrap = true)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Drag any of them to move them together.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (selected == null) {
                    Text(
                        if (editor.panMode) {
                            "Nothing selected. Tap an item to change it. Dragging empty space moves the board. " +
                                "To pick several, tap the Move button and choose Select. Long press picks up a locked item."
                        } else {
                            "Nothing selected. Tap an item to change it, or drag across empty space to pick several. " +
                                "Long press picks up a locked item."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    SelectionControls(editor, selected, wrap = true)
                    if (!selected.locked) {
                        Spacer(Modifier.height(12.dp))
                        StyleControls(editor, selected, painter)
                    }
                }
            }
        }
    }
}

private fun kindName(item: Item) = when (item.kind) {
    ItemKind.Sticky -> "Sticky note"
    ItemKind.Box -> item.shape.label
    ItemKind.Text -> "Text"
    ItemKind.Photo -> "Photo"
    ItemKind.Frame -> "Frame"
    ItemKind.Line -> "Line"
}

/** The most photos one pick can add. */
private const val MAX_PHOTOS = 20

@Composable
private fun PanelLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

/** Export the board, a frame, a photo or the picked items as a picture or PDF, then save it to the phone or share it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportDialog(
    editor: BoardEditor,
    boardName: String,
    photosDir: File?,
    photos: PhotoSource?,
    tell: (String) -> Unit,
) {
    val target = editor.exportTarget ?: return
    val isBoard = target == BoardEditor.EXPORT_BOARD
    val isPicked = target == BoardEditor.EXPORT_PICKED
    val picked = if (isBoard || isPicked) null else editor.items.firstOrNull { it.id == target }
    val photo = picked?.takeIf { it.kind == ItemKind.Photo }
    val frame = picked?.takeIf { it.kind == ItemKind.Frame }
    val baseJob = remember(target) {
        when {
            isPicked -> Exporter.pickedJob(editor.items, editor.picked.map { it.id }.toSet())
            photo != null -> Exporter.photoJob(photo, photosDir)
            frame != null -> Exporter.frameJob(editor.items, frame)
            else -> Exporter.boardJob(editor.items, boardName)
        }
    }
    if (baseJob == null) {
        LaunchedEffect(target) {
            editor.exportTarget = null
            tell(if (isPicked) "Pick some items to export first." else "There's nothing on the board to export yet.")
        }
        return
    }
    val frameCount = remember(target) { if (isBoard) editor.items.count { it.kind == ItemKind.Frame } else 0 }
    val context = LocalContext.current
    val measurer = rememberTextMeasurer(cacheSize = 16)
    val painter = remember(measurer) { ItemPainter(measurer) }
    var format by remember { mutableStateOf(ExportFormat.PNG) }
    // A board with frames comes out as a page for each frame unless asked for one page.
    var perFrame by remember { mutableStateOf(true) }
    val pages = format == ExportFormat.PDF && frameCount > 0 && perFrame
    val job = if (pages) Exporter.framePagesJob(baseJob) else baseJob
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun run(share: Boolean) {
        busy = true
        scope.launch {
            val source = ExportPhotos(photosDir, photos)
            painter.photos = source
            val (saved, shareIntent) = withContext(Dispatchers.IO) {
                if (!Exporter.fromFile(job, format)) {
                    source.load(job, if (format == ExportFormat.PDF) 2f else Exporter.scaleFor(job.area))
                }
                if (share) {
                    val intent = Exporter.share(context, painter, job, format)
                    (intent != null) to intent
                } else {
                    Exporter.saveToPhone(context, painter, job, format) to null
                }
            }
            busy = false
            editor.exportTarget = null
            when {
                !saved -> tell("The export didn't work. Try again, or try a smaller part of the board.")
                shareIntent != null -> context.startActivity(shareIntent)
                format == ExportFormat.PDF -> tell("Saved to Downloads, in the Cudo folder.")
                else -> tell("Saved to your photos, in the Cudo album.")
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) editor.exportTarget = null },
        title = {
            Text(
                when {
                    isPicked -> "Export picked items"
                    photo?.isStitch == true -> "Export stitch"
                    photo?.isCollage == true -> "Export collage"
                    photo != null -> "Export photo"
                    frame != null -> "Export frame"
                    else -> "Export board"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    when {
                        isPicked -> "Just the picked items, with nothing else around them."
                        photo != null -> "The picture at full size, cut as it shows on the board."
                        frame != null -> "${frame.frameTitle()} and everything on it."
                        else -> "Everything on the board."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (f in ExportFormat.entries) {
                        FilterChip(
                            selected = format == f,
                            onClick = { format = f },
                            label = { Text(f.label) },
                            enabled = !busy,
                        )
                    }
                }
                if (format == ExportFormat.PDF && frameCount > 0) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = perFrame,
                            onClick = { perFrame = true },
                            label = { Text(if (frameCount == 1) "Frame as a page" else "Page per frame") },
                            enabled = !busy,
                        )
                        FilterChip(
                            selected = !perFrame,
                            onClick = { perFrame = false },
                            label = { Text("Whole board") },
                            enabled = !busy,
                        )
                    }
                }
                Text(
                    when {
                        format == ExportFormat.PNG -> "Sharpest for screens and text."
                        format == ExportFormat.JPG -> "Smaller file, good for photos."
                        pages && frameCount == 1 -> "One page with just the frame, good for printing."
                        pages -> "$frameCount pages, one for each frame, top to bottom and left to right."
                        else -> "One page, good for printing."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (busy) Text("Working on it…", style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = { run(share = false) }, enabled = !busy) { Text("Save to phone") }
        },
        dismissButton = {
            TextButton(onClick = { run(share = true) }, enabled = !busy) { Text("Share") }
        },
    )
}
