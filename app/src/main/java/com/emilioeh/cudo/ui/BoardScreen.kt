package com.emilioeh.cudo.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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

/** Width where the open screen's layout (bigger corner menu, board name, mini map) takes over. */
val WIDE_LAYOUT = 600.dp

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
    var pickingIcon by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }
    // Downloads the Google fonts this board uses that aren't on the phone yet.
    val fontResolver = androidx.compose.ui.platform.LocalFontFamilyResolver.current
    val boardFonts = editor.items.mapNotNullTo(HashSet()) { it.fontName.ifEmpty { null } }
    LaunchedEffect(boardFonts) {
        val missing = Fonts.loadAll(boardFonts, fontResolver)
        if (missing.isNotEmpty()) {
            editor.note = if (missing.size == 1) {
                "Couldn't download the font ${missing.first()}, so a stand-in shows until you're online."
            } else {
                "Couldn't download ${missing.size} fonts, so stand-ins show until you're online."
            }
        }
    }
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

    // The corner menu, and the settings for which side it sits on and whether the mini map shows.
    val prefs = remember(context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var arcLeft by remember { mutableStateOf(prefs.getBoolean(PREF_ARC_LEFT, false)) }
    var mapOnWide by remember { mutableStateOf(prefs.getBoolean(PREF_MAP_WIDE, true)) }
    var mapOnCover by remember { mutableStateOf(prefs.getBoolean(PREF_MAP_COVER, false)) }
    val arc = remember(board.id) { ArcState() }
    var layersOpen by remember { mutableStateOf(false) }
    var namingFrame by remember { mutableStateOf(false) }
    val hasPick = editor.selectedIds.isNotEmpty()
    // Picking something opens the menu by itself to what you can do with it; letting go of
    // everything, like tapping empty board, folds it back.
    LaunchedEffect(editor.selectedIds) {
        if (editor.selectedIds.isNotEmpty()) arc.openAt(Ring.Act) else if (arc.open) arc.close()
    }
    BackHandler(enabled = layersOpen) { layersOpen = false }
    BackHandler(enabled = arc.open) { arc.back() }

    TypingRoom(editor)
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalCanvasColors.current.background)) {
        val wide = maxWidth >= WIDE_LAYOUT
        val showHint = editor.items.isEmpty() && editor.editingId == null && editor.placing == null && importing == 0
        val cropping = editor.croppingId != null
        val typing = editor.editingId != null
        val mapShown = if (wide) mapOnWide else mapOnCover
        val hooks = ArcHooks(
            addPhotos = {
                if (photosDir == null) {
                    tell("Photos can't be added here.")
                } else {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            },
            icons = { pickingIcon = true },
            rename = { renaming = true },
            layers = { layersOpen = true },
            miniMapShown = mapShown,
            toggleMiniMap = {
                if (wide) {
                    mapOnWide = !mapOnWide
                    prefs.edit().putBoolean(PREF_MAP_WIDE, mapOnWide).apply()
                } else {
                    mapOnCover = !mapOnCover
                    prefs.edit().putBoolean(PREF_MAP_COVER, mapOnCover).apply()
                }
            },
            style = { styling = true },
            nameFrame = { namingFrame = true },
            flip = {
                arcLeft = !arcLeft
                prefs.edit().putBoolean(PREF_ARC_LEFT, arcLeft).apply()
            },
        )
        val drawing = editor.placing != null
        val hubIcon: ImageVector
        val hubDescription: String
        when {
            arc.open && arc.ring.parent != null -> { hubIcon = ToolIcons.BackArrow; hubDescription = "Back" }
            arc.open -> { hubIcon = ToolIcons.Close; hubDescription = "Close menu" }
            drawing -> { hubIcon = ToolIcons.Close; hubDescription = "Stop drawing" }
            hasPick -> { hubIcon = ToolIcons.Pencil; hubDescription = "Item actions" }
            else -> { hubIcon = ToolIcons.Plus; hubDescription = "Open tools" }
        }
        val onHub = {
            when {
                arc.open -> arc.back()
                drawing -> editor.back()
                hasPick -> arc.openAt(Ring.Act)
                else -> {
                    editor.addMode = false
                    arc.openAt(Ring.Make)
                }
            }
            Unit
        }
        val topRoom = if (mapShown && !wide) 128.dp else 76.dp
        Box(Modifier.fillMaxSize()) {
            BoardCanvas(editor, painter, Modifier.fillMaxSize())
            EditOverlay(editor, painter)
            if (showHint) EmptyHint(Modifier.align(Alignment.Center).padding(horizontal = if (wide) 96.dp else 32.dp))
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                TopPill(
                    name = board.name,
                    showName = wide,
                    editor = editor,
                    onBack = leave,
                    onRename = { renaming = true },
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                )
                if (mapShown && !typing && !cropping) {
                    MiniMap(editor, Modifier.align(Alignment.TopEnd).padding(12.dp))
                }
                PlaceHint(editor, Modifier.align(Alignment.TopCenter).padding(top = topRoom))
                TopNotes(editor, importing, Modifier.align(Alignment.TopCenter).padding(top = topRoom))
                if (!typing && !cropping && !layersOpen) {
                    LayersTab(
                        onClick = {
                            arc.close()
                            layersOpen = true
                        },
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                }
                if (cropping) {
                    CropBar(editor, Modifier.align(Alignment.BottomCenter).padding(12.dp))
                } else if (!typing) {
                    ArcMenu(
                        open = arc.open,
                        items = if (arc.open) arcItems(arc, editor, hooks) else emptyList(),
                        title = if (arc.ring == Ring.Act) pickedTitle(editor) else arc.ring.title,
                        hubIcon = hubIcon,
                        hubDescription = hubDescription,
                        onHub = onHub,
                        left = arcLeft,
                        size = if (wide) ArcSize.Large else ArcSize.Small,
                        modifier = Modifier.align(if (arcLeft) Alignment.BottomStart else Alignment.BottomEnd),
                    )
                }
                SnackbarHost(
                    snackbar,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (cropping) 84.dp else 16.dp,
                            start = if (arcLeft) 84.dp else 16.dp,
                            end = if (arcLeft) 16.dp else 84.dp,
                        ),
                )
            }
            DoneTyping(editor, Modifier.align(Alignment.BottomCenter))
            if (wide) {
                AnimatedVisibility(
                    visible = layersOpen && !typing && !cropping,
                    enter = slideInHorizontally { -it },
                    exit = slideOutHorizontally { -it },
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        modifier = Modifier.width(300.dp).fillMaxHeight(),
                    ) {
                        LayersPanel(
                            editor,
                            onClose = { layersOpen = false },
                            onPicked = {},
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(
                                        WindowInsetsSides.Start + WindowInsetsSides.Top + WindowInsetsSides.Bottom,
                                    ),
                                )
                                .padding(top = 8.dp),
                        )
                    }
                }
            }
        }
        if (!wide && layersOpen && !typing && !cropping) {
            ModalBottomSheet(onDismissRequest = { layersOpen = false }) {
                LayersPanel(
                    editor,
                    onClose = { layersOpen = false },
                    onPicked = { layersOpen = false },
                    modifier = Modifier.padding(bottom = 16.dp),
                )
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
                LookButtons(editor, styled)
                StyleControls(editor, styled, painter)
            }
        }
    }

    val framed = editor.selected
    if (namingFrame && framed != null && framed.kind == ItemKind.Frame) {
        RenameDialog(
            current = framed.frameTitle(),
            onDismiss = { namingFrame = false },
            onRename = {
                namingFrame = false
                editor.setTitle(it)
            },
            title = "Name frame",
        )
    }

    ExportDialog(editor, board.name, photosDir, photoSource ?: library, ::tell)

    if (pickingIcon) {
        IconPickerDialog(
            onDismiss = { pickingIcon = false },
            onPick = { symbol ->
                pickingIcon = false
                editor.addIcon(symbol.char, symbol.name)
            },
        )
    }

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
        "Tap + in the corner to add notes, text, shapes and photos.\nUse two fingers to move around and pinch to zoom.",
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

/** Where the board screen keeps its own settings. */
private const val PREFS = "cudo_prefs"
private const val PREF_ARC_LEFT = "arc_left"
private const val PREF_MAP_WIDE = "mini_map_open_screen"
private const val PREF_MAP_COVER = "mini_map_cover_screen"

/** Back, the board's name on the open screen, then undo and redo, in one small bar at the top left. */
@Composable
private fun TopPill(
    name: String,
    showName: Boolean,
    editor: BoardEditor,
    onBack: () -> Unit,
    onRename: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Chrome(modifier, shape = RoundedCornerShape(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to boards")
            }
            if (showName) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = "Rename board", role = Role.Button, onClick = onRename)
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                )
            }
            Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(22.dp).background(LocalCanvasColors.current.chromeBorder))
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
}

/** A thin tab on the left edge that opens the frames and layers list. */
@Composable
private fun LayersTab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalCanvasColors.current
    Box(
        modifier
            .width(28.dp)
            .height(76.dp)
            .clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp))
            .background(colors.chrome)
            .border(1.dp, colors.chromeBorder, RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Frames and layers" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(ToolIcons.Layers, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.chromeContent)
    }
}

/** The look of a shape or a line, shown at the top of Style: which shape, outline or filled, arrowheads, line type. */
@Composable
private fun LookButtons(editor: BoardEditor, item: Item) {
    when (item.kind) {
        ItemKind.Box -> Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeButton(editor, item)
            LabeledButton(ToolIcons.Outline, "Outline", { editor.setFilled(false) }, on = !item.hasFill, description = "Outline ${item.shape.label.lowercase()}", toggle = true)
            LabeledButton(ToolIcons.Filled, "Filled", { editor.setFilled(true) }, on = item.hasFill, description = "Filled ${item.shape.label.lowercase()}", toggle = true)
        }
        ItemKind.Icon -> Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            LabeledButton(ToolIcons.Outline, "Outline", { editor.setIconFilled(false) }, on = !item.filled, description = "Outline icon", toggle = true)
            LabeledButton(ToolIcons.Filled, "Filled", { editor.setIconFilled(true) }, on = item.filled, description = "Filled icon", toggle = true)
        }
        ItemKind.Line -> Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            EndsButton(editor, item)
            RouteButton(editor, item)
        }
        else -> Unit
    }
}

fun shapeIcon(shape: Shape): ImageVector = when (shape) {
    Shape.Box, Shape.Rounded -> ToolIcons.Box
    Shape.Circle -> ToolIcons.Circle
    Shape.Diamond -> ToolIcons.Diamond
    Shape.Triangle -> ToolIcons.Triangle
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

/** The most photos one pick can add. */
private const val MAX_PHOTOS = 20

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
    val painter = remember(measurer, Fonts.generation) { ItemPainter(measurer) }
    val exportFonts = androidx.compose.ui.platform.LocalFontFamilyResolver.current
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
            // Make sure any downloaded fonts are on the phone before drawing the export.
            Fonts.loadAll(editor.items.mapNotNull { it.fontName.ifEmpty { null } }.toSet(), exportFonts)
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
