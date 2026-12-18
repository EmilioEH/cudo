package com.emilioeh.cudo.ui

import androidx.compose.ui.geometry.Offset
import com.emilioeh.cudo.model.itemsBounds
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import com.emilioeh.cudo.data.BoardStore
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
    // What a corner menu choice opened at the top of the screen, if anything.
    var panel by remember(board.id) { mutableStateOf<Panel?>(null) }
    var exportRequest by remember(board.id) { mutableStateOf<ExportRequest?>(null) }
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
    fun closePanel() {
        if (panel is Panel.AnyColor) editor.restyleDone()
        panel = null
    }
    // A panel about the picked item goes when the pick changes.
    LaunchedEffect(editor.selectedId) {
        if (panel is Panel.AnyColor || panel == Panel.Fonts || panel == Panel.NameFrame) closePanel()
    }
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
    val hasPick = editor.selectedIds.isNotEmpty()
    // Picking something opens the menu by itself to what you can do with it; letting go of
    // everything, like tapping empty board, folds it back.
    LaunchedEffect(editor.selectedIds) {
        if (editor.selectedIds.isNotEmpty()) arc.openAt(Ring.Act) else if (arc.open) arc.close()
    }
    BackHandler(enabled = layersOpen) { layersOpen = false }
    BackHandler(enabled = arc.open) { arc.back() }
    BackHandler(enabled = panel != null) { closePanel() }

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
            icons = { panel = Panel.Icons },
            rename = { panel = Panel.RenameBoard },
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
            nameFrame = { panel = Panel.NameFrame },
            flip = {
                arcLeft = !arcLeft
                prefs.edit().putBoolean(PREF_ARC_LEFT, arcLeft).apply()
            },
            anyColor = { title, initial, apply -> panel = Panel.AnyColor(title, initial, apply) },
            fonts = { panel = Panel.Fonts },
            stickyFont = { painter.stickyFont(it) },
            export = { exportRequest = it },
            frameCount = editor.items.count { it.kind == ItemKind.Frame },
        )
        // The corner button only opens and closes the menu. Opening it while drawing stops drawing.
        val onHub = {
            if (arc.open) {
                arc.close()
            } else {
                if (editor.placing != null) editor.back()
                if (hasPick) {
                    arc.openAt(Ring.Act)
                } else {
                    editor.addMode = false
                    arc.openAt(Ring.Make)
                }
            }
        }
        val arcSize = if (wide) ArcSize.Large else ArcSize.Small
        val density = LocalDensity.current
        var panelBottom by remember { mutableStateOf(0f) }
        val panelShown = panel != null && !typing && !cropping
        // When the picked item sits under the menu or the panel, the board moves so it shows.
        val arcPx = with(density) { (arcSize.outer + 8.dp).toPx() }
        val insetBottom = WindowInsets.safeDrawing.getBottom(density).toFloat()
        LaunchedEffect(arc.open, editor.selectedIds, panelShown, panelBottom, arcLeft, wide) {
            if (!hasPick) return@LaunchedEffect
            val bounds = itemsBounds(editor.picked) ?: return@LaunchedEffect
            val shift = keepClear(
                camera = editor.camera.value,
                bounds = bounds,
                width = constraints.maxWidth.toFloat(),
                height = constraints.maxHeight.toFloat(),
                density = density.density,
                arcRadius = if (arc.open) arcPx else 0f,
                arcLeft = arcLeft,
                insetBottom = insetBottom,
                topLimit = if (panelShown) panelBottom else 0f,
                margin = with(density) { 12.dp.toPx() },
            ) ?: return@LaunchedEffect
            var done = Offset.Zero
            animate(0f, 1f, animationSpec = tween(240)) { t, _ ->
                val now = shift * t
                val step = now - done
                done = now
                editor.camera.value = editor.camera.value.panBy(step.x, step.y, density.density)
            }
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
                    onRename = { panel = Panel.RenameBoard },
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                )
                if (mapShown && !typing && !cropping) {
                    MiniMap(editor, Modifier.align(Alignment.TopEnd).padding(12.dp))
                }
                PlaceHint(editor, Modifier.align(Alignment.TopCenter).padding(top = topRoom))
                if (exportRequest != null) {
                    Chrome(Modifier.align(Alignment.TopCenter).padding(top = topRoom)) {
                        Text("Exporting…", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                    }
                }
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
                        name = ringName(arc, editor),
                        onHub = onHub,
                        left = arcLeft,
                        size = arcSize,
                        modifier = Modifier.align(if (arcLeft) Alignment.BottomStart else Alignment.BottomEnd),
                    )
                }
                val shownPanel = panel
                if (shownPanel != null && panelShown) {
                    ArcPanel(
                        title = shownPanel.title,
                        onDone = { closePanel() },
                        modifier = Modifier
                            .align(if (wide) (if (arcLeft) Alignment.TopStart else Alignment.TopEnd) else Alignment.TopCenter)
                            .padding(top = 68.dp, start = 12.dp, end = 12.dp)
                            .widthIn(max = 420.dp)
                            .fillMaxWidth()
                            .heightIn(max = this@BoxWithConstraints.maxHeight * (if (wide) 0.6f else 0.46f))
                            .onGloballyPositioned { panelBottom = it.boundsInRoot().bottom },
                    ) {
                        PanelContent(shownPanel, editor, board.name, onRename, close = { closePanel() })
                    }
                }
                SnackbarHost(
                    snackbar,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (cropping) 84.dp else 16.dp,
                            start = if (arcLeft) arcSize.hub + 16.dp else 16.dp,
                            end = if (arcLeft) 16.dp else arcSize.hub + 16.dp,
                        ),
                )
            }
            DoneTyping(editor, Modifier.align(Alignment.BottomCenter))
            run {
                AnimatedVisibility(
                    visible = layersOpen && !typing && !cropping,
                    enter = slideInHorizontally { -it },
                    exit = slideOutHorizontally { -it },
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        modifier = Modifier.width(if (wide) 300.dp else minOf(300.dp, this@BoxWithConstraints.maxWidth * 0.82f)).fillMaxHeight(),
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

    ExportRunner(editor, board.name, photosDir, photoSource ?: library, exportRequest, ::tell) { exportRequest = null }
}

/** What's in the panel at the top of the screen. */
@Composable
private fun PanelContent(panel: Panel, editor: BoardEditor, boardName: String, onRename: (String) -> Unit, close: () -> Unit) {
    when (panel) {
        Panel.Fonts -> FontChooser(
            current = editor.selected?.fontName.orEmpty(),
            onPick = { name -> editor.restyle { it.copy(fontName = name) } },
            onFailed = { name -> editor.note = "Couldn't download $name. Check your connection and try again." },
        )
        Panel.Icons -> IconChooser(onPick = { symbol ->
            close()
            editor.addIcon(symbol.char, symbol.name)
        })
        Panel.RenameBoard -> NameField(boardName, BoardStore.MAX_NAME, { BoardStore.cleanName(it) }) {
            close()
            onRename(it)
        }
        Panel.NameFrame -> {
            val frame = editor.selected?.takeIf { it.kind == ItemKind.Frame }
            if (frame == null) {
                LaunchedEffect(Unit) { close() }
            } else {
                NameField(frame.frameTitle(), BoardStore.MAX_NAME, { BoardStore.cleanName(it) }) {
                    close()
                    editor.setTitle(it)
                }
            }
        }
        is Panel.AnyColor -> ColorChooser(
            initial = if (panel.initial == Look.NONE || panel.initial == Look.AUTO) Palette.argb[Palette.RED] else panel.initial,
            onChange = { c -> editor.restyleLive { panel.apply(it, c) } },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f, fill = false).padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            )
            TextButton(onClick = { editor.back() }, modifier = Modifier.semantics { contentDescription = "Stop drawing" }) {
                Text("Stop")
            }
        }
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

fun shapeIcon(shape: Shape): ImageVector = when (shape) {
    Shape.Box, Shape.Rounded -> ToolIcons.Box
    Shape.Circle -> ToolIcons.Circle
    Shape.Diamond -> ToolIcons.Diamond
    Shape.Triangle -> ToolIcons.Triangle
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

/** Exports what the menu asked for, then saves it to the phone or shares it. */
@Composable
private fun ExportRunner(
    editor: BoardEditor,
    boardName: String,
    photosDir: File?,
    photos: PhotoSource?,
    request: ExportRequest?,
    tell: (String) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val measurer = rememberTextMeasurer(cacheSize = 16)
    val painter = remember(measurer, Fonts.generation) { ItemPainter(measurer) }
    val exportFonts = androidx.compose.ui.platform.LocalFontFamilyResolver.current
    LaunchedEffect(request) {
        val ask = request ?: return@LaunchedEffect
        val target = ask.target
        val isBoard = target == BoardEditor.EXPORT_BOARD
        val isPicked = target == BoardEditor.EXPORT_PICKED
        val picked = if (isBoard || isPicked) null else editor.items.firstOrNull { it.id == target }
        val photo = picked?.takeIf { it.kind == ItemKind.Photo }
        val frame = picked?.takeIf { it.kind == ItemKind.Frame }
        val baseJob = when {
            isPicked -> Exporter.pickedJob(editor.items, editor.picked.map { it.id }.toSet())
            photo != null -> Exporter.photoJob(photo, photosDir)
            frame != null -> Exporter.frameJob(editor.items, frame)
            else -> Exporter.boardJob(editor.items, boardName)
        }
        if (baseJob == null) {
            onDone()
            tell(if (isPicked) "Pick some items to export first." else "There's nothing on the board to export yet.")
            return@LaunchedEffect
        }
        val frames = if (isBoard) editor.items.count { it.kind == ItemKind.Frame } else 0
        val format = ask.format
        val job = if (format == ExportFormat.PDF && frames > 0 && ask.perFrame) Exporter.framePagesJob(baseJob) else baseJob
        // Make sure any downloaded fonts are on the phone before drawing the export.
        Fonts.loadAll(editor.items.mapNotNull { it.fontName.ifEmpty { null } }.toSet(), exportFonts)
        val source = ExportPhotos(photosDir, photos)
        painter.photos = source
        val (saved, shareIntent) = withContext(Dispatchers.IO) {
            if (!Exporter.fromFile(job, format)) {
                source.load(job, if (format == ExportFormat.PDF) 2f else Exporter.scaleFor(job.area))
            }
            if (ask.share) {
                val intent = Exporter.share(context, painter, job, format)
                (intent != null) to intent
            } else {
                Exporter.saveToPhone(context, painter, job, format) to null
            }
        }
        onDone()
        when {
            !saved -> tell("The export didn't work. Try again, or try a smaller part of the board.")
            shareIntent != null -> context.startActivity(shareIntent)
            format == ExportFormat.PDF -> tell("Saved to Downloads, in the Cudo folder.")
            else -> tell("Saved to your photos, in the Cudo album.")
        }
    }
}

/**
 * How far to move the board, in screen pixels, so the picked item isn't under the open menu in the
 * bottom corner or under the panel at the top. Null when it's clear already or off screen.
 */
internal fun keepClear(
    camera: Camera,
    bounds: FloatArray,
    width: Float,
    height: Float,
    density: Float,
    arcRadius: Float,
    arcLeft: Boolean,
    insetBottom: Float,
    topLimit: Float,
    margin: Float,
): Offset? {
    if (width <= 0f || height <= 0f) return null
    val l = camera.toScreenX(bounds[0], width, density)
    val t = camera.toScreenY(bounds[1], height, density)
    val r = camera.toScreenX(bounds[2], width, density)
    val b = camera.toScreenY(bounds[3], height, density)
    if (r < 0f || l > width || b < 0f || t > height) return null
    val top = topLimit + margin
    var dy = 0f
    var dx = 0f
    if (topLimit > 0f && t < top) dy = top - t
    if (arcRadius > 0f) {
        val cx = if (arcLeft) 0f else width
        val cy = height - insetBottom
        val nx = cx.coerceIn(l, r) - cx
        val ny = cy.coerceIn(t + dy, b + dy) - cy
        val reach = arcRadius + margin
        if (nx * nx + ny * ny < reach * reach) {
            val up = (cy - reach) - (b + dy)
            val side = if (arcLeft) reach - l else (width - reach) - r
            val upFits = t + dy + up >= maxOf(top, margin)
            val sideFits = if (arcLeft) r + side <= width - margin else l + side >= margin
            when {
                upFits && (!sideFits || -up <= kotlin.math.abs(side)) -> dy += up
                sideFits -> dx = side
                else -> dy += up
            }
        }
    }
    return if (dx == 0f && dy == 0f) null else Offset(dx, dy)
}
