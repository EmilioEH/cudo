package com.emilioeh.cudo.ui

import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.CubicBezierEasing
import kotlin.math.max
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.geometry.Offset
import com.emilioeh.cudo.model.itemsBounds
import androidx.compose.animation.core.VisibilityThreshold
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
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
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
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.layout.positionInRoot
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
import com.emilioeh.cudo.data.CutOut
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
import androidx.compose.ui.graphics.asAndroidBitmap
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

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun BoardScreen(
    board: Board,
    onSaveCamera: (Camera) -> Unit,
    onSaveItems: (List<Item>) -> Unit,
    onRename: (String) -> Unit,
    onBack: () -> Unit,
    onDuplicate: () -> Unit = {},
    onDelete: () -> Unit = {},
    startSelected: String? = null,
    startPicked: List<String> = emptyList(),
    photosDir: File? = null,
    photoSource: PhotoSource? = null,
    /** Hands over the board's editor once it's made, for the review pictures. */
    onEditor: (BoardEditor) -> Unit = {},
) {
    val camera = remember(board.id) { mutableStateOf(board.camera) }
    val painter = rememberItemPainter()
    val photoScope = rememberCoroutineScope()
    val library = remember(board.id, photosDir) { photosDir?.let { PhotoLibrary(it, photoScope) } }
    painter.photos = photoSource ?: library
    val editor = remember(board.id) { BoardEditor(board.items, camera, painter).apply {
            select(startSelected)
            if (startPicked.isNotEmpty()) pickAll(startPicked)
            onEditor(this)
        } }
    val cameraSaver = remember(board.id) { Saver(board.camera) }
    val itemsSaver = remember(board.id) { Saver(board.items) }
    val saveCamera by rememberUpdatedState(onSaveCamera)
    val saveItems by rememberUpdatedState(onSaveItems)
    // The right-hand panel for what's picked, the page it's on, and what it widens for.
    var rightOpen by remember(board.id) { mutableStateOf(false) }
    // The one section opened from the style rail, by its title.
    var railFocus by remember(board.id) { mutableStateOf<String?>(null) }
    var wide by remember(board.id) { mutableStateOf<WidePanel?>(null) }
    // What's asking how to export, and which names are being changed.
    var exportAsk by remember(board.id) { mutableStateOf<String?>(null) }
    var renamingBoard by remember(board.id) { mutableStateOf(false) }
    var namingFrame by remember(board.id) { mutableStateOf<String?>(null) }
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
    fun closeWide() {
        if (wide is WidePanel.AnyColor) editor.restyleDone()
        wide = null
    }
    // The font list and color picker are about the picked item, so they go when the pick changes.
    LaunchedEffect(editor.selectedId) {
        if (wide is WidePanel.AnyColor || wide == WidePanel.Fonts) closeWide()
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun tell(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    // A glide from the layers list or the frame strip: the view moves there on the style rail's spring.
    LaunchedEffect(editor.glide) {
        val to = editor.glide ?: return@LaunchedEffect
        val from = editor.camera.value
        val zf = kotlin.math.ln(from.zoom)
        val zt = kotlin.math.ln(to.zoom)
        androidx.compose.animation.core.Animatable(0f).animateTo(1f, androidx.compose.animation.core.spring(PANEL_DAMPING, PANEL_STIFFNESS)) {
            val p = value
            editor.moveView(
                com.emilioeh.cudo.model.Camera(
                    from.centerX + (to.centerX - from.centerX) * p,
                    from.centerY + (to.centerY - from.centerY) * p,
                    kotlin.math.exp(zf + (zt - zf) * p),
                ),
            )
        }
        editor.glide = null
    }

    LaunchedEffect(editor.blip) {
        editor.blip?.let { word ->
            editor.blip = null
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                // Gone again after a moment: it only confirms what the fingers did.
                kotlinx.coroutines.withTimeoutOrNull(1_200L) { snackbar.showSnackbar(word) }
            }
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
    val settings = appSettings()
    var settingsOpen by remember { mutableStateOf(false) }
    // The settings reach the board: new items' colors, photo sharpness, JPG quality.
    androidx.compose.runtime.SideEffect {
        editor.newColors = settings.newColors
        editor.gridStep = settings.gridSpacing.step
        editor.snapping = settings.snapping
        // Points on the rail shows a dot on each corner of the picked shape.
        editor.pointsOn = railFocus == "Points"
        importer.maxEdge = settings.photoSharpness.edge
        Exporter.jpgQuality = settings.jpgQuality.value
    }
    fun tellAction(message: String, action: String?, onAction: (() -> Unit)?) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(
                message,
                actionLabel = action,
                duration = if (action != null) androidx.compose.material3.SnackbarDuration.Long else androidx.compose.material3.SnackbarDuration.Short,
            )
            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }
    // A picture of a whole frame, drawn like an export, so the helper sees notes, photos and marks together.
    val helperMeasurer = rememberTextMeasurer(cacheSize = 8)
    val helperPainter = remember(helperMeasurer) { ItemPainter(helperMeasurer) }
    val helperPhotos = androidx.compose.runtime.rememberUpdatedState(photoSource ?: library)
    val framePictures: suspend (com.emilioeh.cudo.model.Item) -> List<ByteArray> = { frame ->
        withContext(Dispatchers.IO) {
            runCatching {
                val job = Exporter.frameJob(editor.items, frame)
                val longest = maxOf(job.area.width, job.area.height).coerceAtLeast(1f)
                val scale = (if (frame.kind == com.emilioeh.cudo.model.ItemKind.Photo) 1024f else 2048f) / longest
                val source = ExportPhotos(photosDir, helperPhotos.value)
                source.load(job, scale)
                helperPainter.photos = source
                val full = Exporter.render(helperPainter, job, scale).asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, true)
                // Screenshots taken on this phone get their status bar painted over: the time and
                // the weather there would otherwise end up in the name.
                val screens = com.emilioeh.cudo.helper.PhoneScreens.known(context)
                val dir = photosDir
                if (screens.isNotEmpty() && dir != null) {
                    val canvas = android.graphics.Canvas(full)
                    val paint = android.graphics.Paint().apply { color = 0xFF1B1B1F.toInt() }
                    val shots = if (frame.kind == com.emilioeh.cudo.model.ItemKind.Photo) listOf(frame)
                        else com.emilioeh.cudo.model.insideFrame(frame, editor.items).filter { it.kind == com.emilioeh.cudo.model.ItemKind.Photo }
                    for (p in shots) {
                        if (p.isStitch || p.isCollage || p.rotation != 0f || p.src.isEmpty()) continue
                        val file = com.emilioeh.cudo.data.Stitcher.sourceFile(dir, p.src)
                        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeFile(file.path, o)
                        val share = com.emilioeh.cudo.helper.PhoneScreens.barShare(o.outWidth, o.outHeight, screens) ?: continue
                        val hidden = statusBarStrip(share, p.crop.t, p.crop.height) ?: continue
                        val b = p.bounds()
                        val l = (b[0] - job.area.left) * scale
                        val t = (b[1] - job.area.top) * scale
                        val r = (b[2] - job.area.left) * scale
                        canvas.drawRect(l, t, r, t + (b[3] - b[1]) * scale * hidden, paint)
                    }
                }
                fun jpeg(b: android.graphics.Bitmap, edge: Int): ByteArray {
                    val s = edge / maxOf(b.width, b.height).toFloat()
                    val small = if (s < 1f) android.graphics.Bitmap.createScaledBitmap(b, (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true) else b
                    return java.io.ByteArrayOutputStream().use { out -> small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out); out.toByteArray() }
                }
                val out = mutableListOf(jpeg(full, 1024))
                // A photo is one picture: itself, with any marks drawn over it.
                if (frame.kind != com.emilioeh.cudo.model.ItemKind.Frame) return@runCatching out.toList()
                // Each photo up close, with any marks drawn over it, the biggest first.
                val photos = com.emilioeh.cudo.model.insideFrame(frame, editor.items).filter { it.kind == com.emilioeh.cudo.model.ItemKind.Photo }
                    .sortedByDescending { it.w * it.h }.take(3)
                if (photos.size >= 1 && !(photos.size == 1 && photos[0].w * photos[0].h > job.area.width * job.area.height * 0.6f)) for (p in photos) {
                    val b = p.bounds()
                    val l = ((b[0] - job.area.left) * scale).toInt().coerceIn(0, full.width - 1)
                    val t = ((b[1] - job.area.top) * scale).toInt().coerceIn(0, full.height - 1)
                    val r = ((b[2] - job.area.left) * scale).toInt().coerceIn(l + 1, full.width)
                    val bt = ((b[3] - job.area.top) * scale).toInt().coerceIn(t + 1, full.height)
                    out += jpeg(android.graphics.Bitmap.createBitmap(full, l, t, r - l, bt - t), 1024)
                }
                out.toList()
            }.getOrDefault(emptyList())
        }
    }
    val helper = remember(editor) { BoardHelper(context, editor, scope, { photosDir }, ::tellAction, framePictures) }
    // Remembers this screen's size and status bar, so screenshots from it can be told apart.
    val rootView = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(rootView) {
        val bar = androidx.core.view.ViewCompat.getRootWindowInsets(rootView)
            ?.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars())?.top ?: 0
        val dm = context.resources.displayMetrics
        val (w, h) = if (android.os.Build.VERSION.SDK_INT >= 30) {
            (context as? android.app.Activity)?.windowManager?.maximumWindowMetrics?.bounds?.let { it.width() to it.height() } ?: (dm.widthPixels to dm.heightPixels)
        } else dm.widthPixels to dm.heightPixels
        com.emilioeh.cudo.helper.PhoneScreens.record(context, w, h, bar)
    }
    var helperOpen by remember { mutableStateOf(false) }
    LaunchedEffect(editor.selectedIds) { helperOpen = false }
    // Keeps up with the helper's download, and carries on with what was asked once it lands.
    LaunchedEffect(com.emilioeh.cudo.helper.Helper.state is com.emilioeh.cudo.helper.HelperState.Downloading) {
        com.emilioeh.cudo.helper.Helper.refresh(context)
        // Only a download under way needs watching.
        while (com.emilioeh.cudo.helper.Helper.state is com.emilioeh.cudo.helper.HelperState.Downloading) {
            kotlinx.coroutines.delay(700L)
            com.emilioeh.cudo.helper.Helper.refresh(context)
        }
    }
    LaunchedEffect(com.emilioeh.cudo.helper.Helper.state) {
        if (com.emilioeh.cudo.helper.Helper.state == com.emilioeh.cudo.helper.HelperState.Ready) helper.onReady()
    }
    val nameIdeas = NameIdeasSource(helper.ready, helper::nameIdeas) { helper.whenReady { } }
    // Frames and photos still called something like "Frame 5" or "Photo" get the helper's name,
    // one at a time, once the board has been still for a few seconds. Names you typed stay.
    var autoNaming by remember { mutableStateOf(false) }
    LaunchedEffect(editor.items, settings.helperAutoName, helper.ready, autoNaming, helper.busy) {
        if (autoNaming || !settings.helperAutoName || !helper.ready || helper.busy != null) return@LaunchedEffect
        if (helper.autoNameNext() == null) return@LaunchedEffect
        kotlinx.coroutines.delay(AUTO_NAME_WAIT_MS)
        autoNaming = true
        scope.launch {
            try {
                helper.autoName()
            } finally {
                autoNaming = false
            }
        }
    }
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

    // Pictures dragged in from another app, like the screenshot preview, land where they're dropped.
    val activity = context as? android.app.Activity
    val dropTarget = remember(editor, photosDir) {
        object : androidx.compose.ui.draganddrop.DragAndDropTarget {
            override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
                val drag = event.toAndroidDragEvent()
                val dir = photosDir ?: return false
                val clip = drag.clipData ?: return false
                val uris = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                if (uris.isEmpty()) return false
                // The other app lends its pictures only while these permissions are held.
                val lent = activity?.requestDragAndDropPermissions(drag)
                val at = editor.worldX(drag.x) to editor.worldY(drag.y)
                importing = uris.size
                scope.launch {
                    val added = try {
                        withContext(Dispatchers.IO) { uris.mapNotNull { importer.import(it, dir) } }
                    } finally {
                        lent?.release()
                    }
                    importing = 0
                    editor.addPhotos(added, at)
                    when (val failed = uris.size - added.size) {
                        0 -> Unit
                        1 -> tell(if (uris.size == 1) "That picture couldn't be added." else "One picture couldn't be added.")
                        else -> tell("$failed pictures couldn't be added.")
                    }
                }
                return true
            }
        }
    }

    // Cut out: the photo opens with nothing removed; Done brings what's left in as a new photo,
    // beside the photo it came from.
    var cuttingOut by remember { mutableStateOf(false) }
    var cutSession by remember { mutableStateOf<Pair<Item?, CutOut.Prepared>?>(null) }
    var cutSaving by remember { mutableStateOf(false) }
    fun cutOut(from: Item?, src: String, crop: com.emilioeh.cudo.model.Crop) {
        val dir = photosDir
        if (dir == null) {
            tell("Backgrounds can't be removed here.")
            return
        }
        if (cuttingOut) return
        cuttingOut = true
        scope.launch {
            val prepared = CutOut.prepare(context, dir, src, crop)
            cuttingOut = false
            if (prepared == null) tell("That photo couldn't be opened for Cut out.") else cutSession = from to prepared
        }
    }
    fun finishCutOut() {
        val (from, prepared) = cutSession ?: return
        val dir = photosDir ?: return
        if (cutSaving) return
        if (!prepared.mask.anythingRemoved) {
            // Nothing taken out: the photo stays as it was.
            cutSession = null
            return
        }
        cutSaving = true
        scope.launch {
            val result = CutOut.finish(dir, prepared, settings.photoSharpness.edge)
            cutSaving = false
            when (result) {
                is CutOut.Result.Done -> {
                    cutSession = null
                    editor.addCutOut(from, result.photo, result.trim)
                }
                CutOut.Result.NoSubject -> tell("Everything was removed, so there's nothing to add.")
                else -> tell("The cutout couldn't be saved.")
            }
        }
    }
    val cutOutPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val dir = photosDir
        if (dir != null && uri != null) {
            importing = 1
            scope.launch {
                val added = withContext(Dispatchers.IO) { importer.import(uri, dir) }
                importing = 0
                if (added == null) tell("That photo couldn't be added.") else cutOut(null, added.src, com.emilioeh.cudo.model.Crop.FULL)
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
    val arcLeft = settings.arcLeft
    var mapFolded by remember { mutableStateOf(prefs.getBoolean(PREF_MAP_FOLDED, false)) }
    val arc = remember(board.id) { ArcState() }
    var layersOpen by remember { mutableStateOf(false) }
    var stripOpen by remember { mutableStateOf(false) }
    val hasPick = editor.selectedIds.isNotEmpty()
    // Picking something opens the menu by itself to what you can do with it; letting go of
    // everything, like tapping empty board, folds it back.
    LaunchedEffect(editor.selectedIds) {
        if (editor.selectedIds.isNotEmpty()) {
            arc.openAt(Ring.Item)
        } else {
            if (arc.open && arc.ring == Ring.Item) arc.close()
            if (wide != WidePanel.Icons && !editor.drawing) rightOpen = false
            railFocus = null
        }
    }
    // The pencil's tool, color and line width show on the style rail while it's out, with Stop on top.
    LaunchedEffect(editor.drawing) {
        if (editor.drawing) {
            closeWide()
            rightOpen = false
            railFocus = null
        } else if (editor.selectedIds.isEmpty() && wide == null) {
            rightOpen = false
            railFocus = null
        }
    }
    BackHandler(enabled = layersOpen) { layersOpen = false }
    BackHandler(enabled = railFocus != null && !rightOpen) { railFocus = null }
    BackHandler(enabled = rightOpen) { if (wide != null) closeWide() else rightOpen = false }
    BackHandler(enabled = arc.open) { arc.back() }
    // The add ring that a long press on empty board opens under the finger.
    val quickArc = remember(board.id) { ArcState() }
    fun closeQuick(forget: Boolean) {
        quickArc.close()
        editor.quickAdd = null
        if (forget) editor.addAt = null
    }
    LaunchedEffect(editor.quickAdd) {
        if (editor.quickAdd != null) {
            arc.close()
            quickArc.openAt(Ring.Add)
        }
    }
    BackHandler(enabled = editor.quickAdd != null) {
        quickArc.back()
        if (!quickArc.open) closeQuick(forget = true)
    }

    TypingRoom(editor)
    androidx.compose.runtime.CompositionLocalProvider(LocalNameIdeas provides nameIdeas) {
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalCanvasColors.current.background)) {
        val openScreen = maxWidth >= WIDE_LAYOUT
        val showHint = editor.items.isEmpty() && editor.editingId == null && editor.placing == null && importing == 0
        val cropping = editor.croppingId != null
        val typing = editor.editingId != null
        val addPhotos = {
            if (photosDir == null) {
                tell("Photos can't be added here.")
            } else {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        val hooks = ArcHooks(
            addPhotos = addPhotos,
            cutOut = {
                if (photosDir == null) tell("Photos can't be added here.") else cutOutPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            icons = {
                wide = WidePanel.Icons
                rightOpen = true
            },
            export = { exportAsk = if (editor.selected?.let { it.kind == ItemKind.Photo || it.kind == ItemKind.Frame } == true) editor.selectedId else BoardEditor.EXPORT_PICKED },
        )
        val panelHooks = PanelHooks(
            style = StyleHooks(
                anyColor = { title, initial, apply -> wide = WidePanel.AnyColor(title, initial, apply) },
                fonts = { wide = WidePanel.Fonts },
                stickyFont = { painter.stickyFont(it) },
            ),
            nameFrame = { namingFrame = editor.selectedId },
            cutOut = { item -> cutOut(item, item.src, item.crop) },
        )
        // The corner button steps back out: one ring up, or closed at the top. Opening it while
        // drawing stops drawing.
        val onHub: () -> Unit = {
            if (arc.open) {
                arc.back()
            } else if (editor.drawing) {
                // The corner is back: with the pencil out, it puts the pencil away and nothing more.
                editor.stopDrawing()
            } else {
                if (editor.placing != null) editor.back()
                if (hasPick) {
                    arc.openAt(Ring.Item)
                } else {
                    editor.addMode = false
                    arc.openAt(Ring.Top)
                }
            }
        }
        val arcSize = if (openScreen) ArcSize.Large else ArcSize.Small
        val density = LocalDensity.current
        // When the picked item sits under the menu or the panel, the board moves so it shows.
        val arcPx = with(density) { (arcSize.outer + 8.dp).toPx() }
        val insetBottom = WindowInsets.safeDrawing.getBottom(density).toFloat()
        val insetTop = WindowInsets.safeDrawing.getTop(density).toFloat()
        LaunchedEffect(arc.open, editor.selectedIds, arcLeft, openScreen) {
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
                topLimit = 0f,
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
        // The side panels push the board over, so what's picked stays in view beside them.
        // The style rail stands in for the panel's handle while what's picked has a style.
        val railShown = (hasPick || editor.drawing) && !rightOpen && !typing && !cropping
        val rightWidth = when {
            typing || cropping -> 0.dp
            rightOpen -> if (wide != null) (if (openScreen) 400.dp else minOf(300.dp, maxWidth * 0.64f)) else panelWidth(openScreen)
            railShown -> railRoom(openScreen, railFocus != null)
            else -> 0.dp
        }
        val sideOpen = rightWidth > 0.dp && (rightOpen || railFocus != null)
        // The full panel slides the board over by its width; the rail only moves it when it would cover what's picked.
        val narrowRight = if (rightOpen && rightWidth > 0.dp) panelWidth(openScreen) else 0.dp
        val leftPanelWidth = if (openScreen) 300.dp else minOf(248.dp, maxWidth * 0.62f)
        val stripWidth = if (openScreen) minOf(560.dp, maxWidth - 24.dp) else maxWidth - 24.dp
        val leftWidth = if (layersOpen && !typing && !cropping) leftPanelWidth else 0.dp
        val pushPx = with(density) { (leftWidth - narrowRight).toPx() }
        editor.insetLeft = with(density) { leftWidth.toPx() }
        editor.insetRight = with(density) { rightWidth.toPx() }
        var pushed by remember { mutableStateOf(0f) }
        // The keyboard, while a number in the panel is typed.
        val imeBottom = WindowInsets.ime.getBottom(density).toFloat()
        val keyboardUp = imeBottom > 0f
        LaunchedEffect(pushPx, rightWidth, leftWidth, keyboardUp) {
            suspend fun slide(dx: Float) {
                var done = 0f
                animate(0f, 1f, animationSpec = androidx.compose.animation.core.spring(PANEL_DAMPING, PANEL_STIFFNESS)) { t, _ ->
                    val now = dx * t
                    editor.camera.value = editor.camera.value.panBy(now - done, 0f, density.density)
                    done = now
                }
            }
            val from = pushed
            pushed = pushPx
            if (pushPx != from) slide(pushPx - from)
            // Whatever is picked stays in view between the open panels.
            val bounds = itemsBounds(editor.picked) ?: return@LaunchedEffect
            val cam = editor.camera.value
            val w = constraints.maxWidth.toFloat()
            val margin = with(density) { 16.dp.toPx() }
            val l = cam.toScreenX(bounds[0], w, density.density)
            val r = cam.toScreenX(bounds[2], w, density.density)
            val lo = with(density) { leftWidth.toPx() } + margin
            val hi = w - with(density) { rightWidth.toPx() } - margin
            val dx = when {
                r - l > hi - lo -> lo - l
                r > hi -> hi - r
                l < lo -> lo - l
                else -> 0f
            }
            // And below the buttons in the top corner, when a panel is open.
            val t = cam.toScreenY(bounds[1], constraints.maxHeight.toFloat(), density.density)
            val topClear = insetTop + with(density) { 76.dp.toPx() }
            val h = constraints.maxHeight.toFloat()
            val b = cam.toScreenY(bounds[3], h, density.density)
            val bottomLimit = h - imeBottom - margin
            val dy = when {
                sideOpen && t < topClear -> topClear - t
                // Above the keyboard, but never up under the top buttons.
                keyboardUp && b > bottomLimit -> max(bottomLimit - b, topClear - t)
                else -> 0f
            }
            if (dx != 0f || dy != 0f) {
                var done = Offset.Zero
                animate(0f, 1f, animationSpec = androidx.compose.animation.core.spring(PANEL_DAMPING, PANEL_STIFFNESS)) { f, _ ->
                    val now = Offset(dx, dy) * f
                    val step = now - done
                    editor.camera.value = editor.camera.value.panBy(step.x, step.y, density.density)
                    done = now
                }
            }
        }
        val topRoom = 76.dp
        // Idle moves wait while the board is touched (drawing, dragging), and for a moment after.
        Box(Modifier.fillMaxSize().pointerInput(Unit) { with(Idles) { watchTouches() } }) {
            // A tap on the board closes what's open over it first: a side panel, or a menu ring.
            val closeOnTap: () -> Boolean = {
                when {
                    editor.drawing || typing || cropping -> false
                    editor.quickAdd != null -> { closeQuick(forget = true); true }
                    layersOpen -> { layersOpen = false; true }
                    rightOpen -> { closeWide(); rightOpen = false; true }
                    // With Points on, taps go to the corner dots.
                    railFocus == "Points" -> false
                    railFocus != null -> { railFocus = null; true }
                    arc.open && (arc.ring != Ring.Item || arc.depth > 1) -> { arc.close(); true }
                    else -> false
                }
            }
            BoardCanvas(
                editor,
                painter,
                Modifier
                    .fillMaxSize()
                    .dragAndDropTarget(
                        shouldStartDragAndDrop = { ev -> ev.mimeTypes().any { it.startsWith("image/") } },
                        target = dropTarget,
                    ),
                onTap = closeOnTap,
            )
            EditOverlay(editor, painter)
            if (showHint) EmptyHint(Modifier.align(Alignment.Center).padding(horizontal = if (openScreen) 96.dp else 32.dp))
            if (editor.colorPick != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 12.dp, top = 76.dp)
                        .widthIn(max = 240.dp),
                ) {
                    Text(
                        "Drag on the board to pick a color",
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
            val chromeShown = !typing && !cropping
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                TopPill(
                    name = board.name,
                    editor = editor,
                    onBack = leave,
                    onRename = { renamingBoard = true },
                    onExport = { exportAsk = BoardEditor.EXPORT_BOARD },
                    onDuplicate = {
                        onDuplicate()
                        tell("Made a copy of ${board.name} in your boards.")
                    },
                    onDelete = onDelete,
                    onSettings = { settingsOpen = true },
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                )
                // Beside it, how many of each kind are picked, to keep only some of them.
                val kinds = if (chromeShown && !editor.drawing) editor.pickKinds else emptyList()
                TypeBar(kinds, editor::tapKind, Modifier.align(Alignment.TopStart).padding(start = 116.dp, top = 12.dp, end = 12.dp))
                ZoomReadout(editor, Modifier.align(Alignment.TopCenter).padding(top = if (kinds.isEmpty()) 16.dp else topRoom))
                // Hints, progress and messages stack under the top bar, clear of the menu, the map and the panels.
                Column(
                    Modifier.align(Alignment.TopCenter).padding(top = topRoom, end = rightWidth, start = leftWidth),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlaceHint(editor)
                    if (exportRequest != null) {
                        Chrome {
                            Text("Exporting…", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                        }
                    }
                    TopNotes(editor, importing, cuttingOut)
                    (com.emilioeh.cudo.helper.Helper.state as? com.emilioeh.cudo.helper.HelperState.Downloading)?.let {
                        HelperProgress(it, onStop = { com.emilioeh.cudo.helper.Helper.stop(context) })
                    }
                    helper.busy?.let { HelperBusy(it, onStop = helper::stop) }
                    CudoMessageHost(snackbar, Modifier.padding(horizontal = 16.dp))
                }
                if (chromeShown && !keyboardUp) {
                    // The mini map sits in the bottom corner away from the menu, over Select, Pan,
                    // undo and redo, which stay under the thumb.
                    Column(
                        Modifier.align(if (arcLeft) Alignment.BottomEnd else Alignment.BottomStart).padding(12.dp),
                        horizontalAlignment = if (arcLeft) Alignment.End else Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                    // The frame strip grows out of the mini map, for getting around frame by frame.
                    FrameStrip(
                        editor,
                        painter,
                        modifier = Modifier.onGloballyPositioned { c ->
                            editor.insetBottom = if (stripOpen) (editor.height - c.positionInRoot().y).coerceAtLeast(0f) else 0f
                        },
                        open = stripOpen,
                        width = stripWidth,
                        mapWidth = if (mapFolded) 150.dp else if (openScreen) 168.dp else 132.dp,
                    )
                    MiniMap(
                        editor,
                        mapW = if (openScreen) 168.dp else 132.dp,
                        mapH = if (openScreen) 112.dp else 84.dp,
                        collapsed = mapFolded,
                        alignEnd = arcLeft,
                        framesOpen = stripOpen,
                        onFrames = { stripOpen = !stripOpen },
                        onCollapse = {
                            mapFolded = it
                            prefs.edit().putBoolean(PREF_MAP_FOLDED, it).apply()
                        },
                    )
                    val helperState = com.emilioeh.cudo.helper.Helper.state
                    ToolDock(
                        editor,
                        helperOpen = helperOpen,
                        helperState = helperState,
                        onHelper = if (settings.helperSparkle) ({
                            when (helperState) {
                                com.emilioeh.cudo.helper.HelperState.Ready -> helperOpen = !helperOpen
                                is com.emilioeh.cudo.helper.HelperState.Downloading -> tellAction("The helper is still downloading", "Stop") { com.emilioeh.cudo.helper.Helper.stop(context) }
                                else -> helper.whenReady { helperOpen = true }
                            }
                        }) else null,
                    )
                    }
                }
                if (cropping) CropBar(editor, Modifier.align(Alignment.BottomCenter).padding(12.dp))
                if (helperOpen && chromeShown) {
                    val actions = helper.actions()
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                            ) { helperOpen = false },
                    )
                    if (actions.isEmpty()) HelperPickCard(
                        Modifier
                            .align(if (arcLeft) Alignment.BottomEnd else Alignment.BottomStart)
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp + 48.dp + 10.dp),
                    ) else HelperCard(
                        actions,
                        textCount = helper.fillCount(),
                        onAction = { id ->
                            helperOpen = false
                            helper.run(id) { frameId -> namingFrame = frameId }
                        },
                        onFill = { kind, words ->
                            helperOpen = false
                            helper.fill(kind, words)
                        },
                        modifier = Modifier
                            .align(if (arcLeft) Alignment.BottomEnd else Alignment.BottomStart)
                            .imePadding()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp + 48.dp + 10.dp),
                    )
                }
            }
            editor.quickAdd?.let { spot ->
                if (quickArc.open) {
                    val choices = arcItems(quickArc, editor, hooks).map { item ->
                        ArcItem(item.label, item.icon, item.description, item.on, item.enabled, item.danger, item.swatch, item.rainbow, item.glyph, item.weight, item.labeled) {
                            item.onClick()
                            // A shape, arrow or line goes straight under the finger instead of waiting for a drag.
                            val kind = editor.placing
                            val where = editor.addAt
                            if (kind != null && where != null) editor.place(kind, where.first, where.second)
                            if (!quickArc.open) closeQuick(forget = false)
                        }
                    }
                    QuickRing(spot, choices, canGoBack = quickArc.depth > 1, onHub = {
                        quickArc.back()
                        if (!quickArc.open) closeQuick(forget = true)
                    })
                }
            }
            // The menu pivots on the very corner of the screen. It hides behind the keyboard.
            if (chromeShown && !keyboardUp) {
                ArcMenu(
                    open = arc.open,
                    items = if (arc.open) arcItems(arc, editor, hooks) else emptyList(),
                    name = arc.ring.name,
                    onHub = onHub,
                    left = arcLeft,
                    size = arcSize,
                    canGoBack = arc.depth > 1,
                    closedBack = if (editor.drawing) "Put the pencil away" else null,
                    level = arc.depth,
                    // A ring deeper in shows the one it came from as a thin band; a tap there
                    // steps back and opens that choice at once.
                    backItems = arc.parent?.takeIf { arc.open }?.let { p ->
                        arcItems(arc, editor, hooks, p).map { item ->
                            ArcItem(item.label, item.icon, item.description, item.on, item.enabled, item.danger, item.swatch, item.rainbow, item.glyph, item.weight, item.labeled) {
                                arc.back()
                                item.onClick()
                            }
                        }
                    } ?: emptyList(),
                    backPicked = if (arc.open) pickedInParent(arc.ring) else -1,
                    modifier = Modifier.align(if (arcLeft) Alignment.BottomStart else Alignment.BottomEnd),
                )
            }
            DoneTyping(editor, Modifier.align(Alignment.BottomCenter))
            // Frames and layers, from a handle on the left edge.
            if (chromeShown) {
                // A side panel stops above the menu when the menu is on its side.
                val clearArc = if (keyboardUp) 0.dp else arcSize.outer + 8.dp
                Row(
                    Modifier.align(Alignment.TopStart).fillMaxHeight().padding(bottom = if (arcLeft) clearArc else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The panel grows out of the handle and shrinks back into it, with the style rail's motion.
                    LeftDrawer(open = layersOpen, width = leftPanelWidth) { fades ->
                        LayersPanel(
                            editor,
                            painter,
                            onClose = { layersOpen = false },
                            // On the cover screen the panel gets out of the way as the board glides to the item.
                            onGo = { id ->
                                if (!openScreen) {
                                    layersOpen = false
                                    editor.insetLeft = 0f
                                }
                                editor.glideTo(id)
                            },
                            fades = fades,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Top + WindowInsetsSides.Bottom))
                                .padding(top = 12.dp),
                        )
                    }
                    EdgeHandle(
                        icon = ToolIcons.Layers,
                        description = if (layersOpen) "Hide frames and layers" else "Frames and layers",
                        left = true,
                        onClick = { layersOpen = !layersOpen },
                    )
                }
                // The style rail: an icon for each section; a tap opens that one section beside it.
                if (railShown) {
                    val sections = (if (editor.drawing) listOf(PropSection(STOP_DRAWING, emptyList())) else emptyList()) +
                        propSections(editor, panelHooks, compact = !openScreen)
                    // Arrange stands in for Position while several things are picked, so an open panel goes from one to the other.
                    val focused = sections.firstOrNull { it.title == railFocus }
                        ?: sections.firstOrNull { (it.title == ARRANGE && railFocus == "Position") || (it.title == "Position" && railFocus == ARRANGE) }
                    // On the open screen the rail stays beside the small panel. On the cover screen the small
                    // panel slides out from the edge over the rail, and its back arrow slides it away again.
                    val place = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(bottom = if (arcLeft) 0.dp else clearArc)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Top + WindowInsetsSides.Bottom))
                        .padding(top = topRoom)
                    RailStage(
                        editor = editor,
                        sections = sections,
                        focusedTitle = focused?.title,
                        openScreen = openScreen,
                        onOpen = { if (it == STOP_DRAWING) editor.back() else railFocus = it },
                        onFull = {
                            railFocus = null
                            rightOpen = true
                        },
                        modifier = if (openScreen) place.padding(end = RAIL_GAP) else place,
                    )
                }
                // Style, Arrange and Align, from a handle on the right edge. Kept while it shrinks away.
                val rightState = remember { androidx.compose.animation.core.MutableTransitionState(false) }
                rightState.targetState = rightOpen
                if (rightOpen || rightState.currentState || !rightState.isIdle) {
                    Row(
                        Modifier.align(Alignment.TopEnd).fillMaxHeight().padding(bottom = if (arcLeft) 0.dp else clearArc),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EdgeHandle(
                            icon = ToolIcons.Style,
                            description = if (rightOpen) "Hide style panel" else "Style, arrange and align",
                            left = false,
                            onClick = {
                                if (rightOpen) {
                                    closeWide()
                                    rightOpen = false
                                } else {
                                    rightOpen = true
                                }
                            },
                        )
                        AnimatedVisibility(
                            visibleState = rightState,
                            // The full panel grows out of the rail on the rail's spring and shrinks back without a bounce.
                            enter = expandHorizontally(androidx.compose.animation.core.spring(PANEL_DAMPING, PANEL_STIFFNESS, androidx.compose.ui.unit.IntSize.VisibilityThreshold), expandFrom = Alignment.End) +
                                androidx.compose.animation.fadeIn(tween(150, delayMillis = 80)),
                            exit = androidx.compose.animation.fadeOut(tween(100)) +
                                shrinkHorizontally(tween(200, delayMillis = 50, easing = androidx.compose.animation.core.FastOutSlowInEasing), shrinkTowards = Alignment.End),
                        ) {
                            ItemPanel(
                                editor = editor,
                                hooks = panelHooks,
                                wide = wide,
                                onWideDone = {
                                    val wasIcons = wide == WidePanel.Icons
                                    closeWide()
                                    if (wasIcons && !hasPick) rightOpen = false
                                },
                                openScreen = openScreen,
                                modifier = Modifier
                                    .width(rightWidth.coerceAtLeast(1.dp))
                                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Top + WindowInsetsSides.Bottom)),
                            )
                        }
                    }
                }
            }
        }
        val ask = editor.stitchAsk
        val parts = stitchParts
        if (ask != null && parts != null) Box(Modifier.fillMaxSize().screenEnter()) {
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
        cutSession?.let { (_, prepared) ->
            BackHandler(enabled = !cutSaving) { cutSession = null }
            Box(Modifier.fillMaxSize().screenEnter()) {
                CutOutScreen(prepared.work, prepared.mask, saving = cutSaving, onClose = { cutSession = null }, onDone = { finishCutOut() })
            }
        }
        val collageAsk = editor.collageAsk
        val shown = collage
        if (collageAsk != null && shown != null) Box(Modifier.fillMaxSize().screenEnter()) {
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
                suggest = if (settings.helperSparkle) helper::suggestCollage else null,
            )
        }
        val slideIn = with(androidx.compose.ui.platform.LocalDensity.current) { 30.dp.roundToPx() }
        AnimatedVisibility(
            visible = settingsOpen,
            enter = androidx.compose.animation.fadeIn(tween(180, delayMillis = 60)) + androidx.compose.animation.slideInHorizontally(tween(300, easing = EmphasizedDecelerate)) { slideIn },
            exit = androidx.compose.animation.fadeOut(tween(90)) + androidx.compose.animation.slideOutHorizontally(tween(300, easing = EmphasizedDecelerate)) { slideIn },
        ) { SettingsScreen(settings, onClose = { settingsOpen = false }) }
    }

    }
    ExportRunner(editor, board.name, photosDir, photoSource ?: library, exportRequest, ::tell) { exportRequest = null }
    exportAsk?.let { target ->
        ExportDialog(
            target = target,
            editor = editor,
            onDismiss = { exportAsk = null },
            onGo = {
                exportAsk = null
                exportRequest = it
            },
        )
    }
    if (renamingBoard) {
        RenameDialog(board.name, onDismiss = { renamingBoard = false }, onRename = {
            renamingBoard = false
            onRename(it)
        })
    }
    namingFrame?.let { id ->
        val frame = editor.items.firstOrNull { it.id == id }
        if (frame == null) {
            namingFrame = null
        } else {
            androidx.compose.runtime.CompositionLocalProvider(LocalNameIdeas provides nameIdeas) {
                RenameDialog(frame.frameTitle(), title = "Name frame", onDismiss = { namingFrame = null }, onRename = {
                    namingFrame = null
                    editor.renameFrame(id, it)
                }, ideas = { pick -> NameIdeas(id, pick) }, blankHint = "Leave blank for a helper name")
            }
        }
    }
    if (helper.asking) {
        HelperDownloadDialog(settings.helperWifiOnly, onDownload = { helper.download(settings.helperWifiOnly) }, onDismiss = helper::dismissAsk)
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
private fun TopNotes(editor: BoardEditor, importing: Int, cuttingOut: Boolean, modifier: Modifier = Modifier) {
    val text = when {
        cuttingOut -> "Finding the parts of the photo…"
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
        ItemKind.Frame -> editor.frameDevice?.let { "Drag to draw a frame, or tap for one at ${it.label} size" } ?: "Drag to draw a frame any size"
        ItemKind.Line -> if (editor.lineHeads) {
            "Drag from one item to another to connect them with an arrow"
        } else {
            "Drag from one item to another to connect them with a line"
        }
        // Drawing needs no note: the rail shows the pencil and its Stop button.
        ItemKind.Draw -> return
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
private const val PREF_MAP_FOLDED = "mini_map_folded"

/** Back, the board's name on the open screen, then undo and redo, in one small bar at the top left. */
/** Back and the board's menu, in the top corner. Undo and redo sit by the map, under the thumb. */
@Composable
private fun TopPill(
    name: String,
    editor: BoardEditor,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Chrome(modifier, shape = RoundedCornerShape(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to boards")
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(ToolIcons.Burger, contentDescription = "Board menu")
                }
                GrowMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(16.dp)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 260.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    HorizontalDivider()
                    fun pick(action: () -> Unit) {
                        menu = false
                        action()
                    }
                    DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(ToolIcons.Pencil, null) }, onClick = { pick(onRename) })
                    DropdownMenuItem(text = { Text("Export") }, leadingIcon = { Icon(ToolIcons.Export, null) }, onClick = { pick(onExport) })
                    DropdownMenuItem(text = { Text("Duplicate board") }, leadingIcon = { Icon(ToolIcons.Copy, null) }, onClick = { pick(onDuplicate) })
                    DropdownMenuItem(text = { Text("Settings") }, leadingIcon = { Icon(Icons.Filled.Settings, null) }, onClick = { pick(onSettings) })
                    DropdownMenuItem(
                        text = { Text("Delete board", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(ToolIcons.Trash, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { pick(onDelete) },
                    )
                }
            }
        }
    }
}

/** A thin tab on the left edge that opens the frames and layers list. */
/** A tab on the side of the screen that opens and closes a side panel. */
@Composable
private fun EdgeHandle(icon: ImageVector, description: String, left: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalCanvasColors.current
    val shape = if (left) RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp) else RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
    Box(
        modifier
            .width(32.dp)
            .height(84.dp)
            .clip(shape)
            .background(colors.chrome)
            .border(1.dp, colors.chromeBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.chromeContent)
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

/** Asks which format to export in, then saves to the phone or shares. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportDialog(target: String, editor: BoardEditor, onDismiss: () -> Unit, onGo: (ExportRequest) -> Unit) {
    val isBoard = target == BoardEditor.EXPORT_BOARD
    val isPicked = target == BoardEditor.EXPORT_PICKED
    val picked = if (isBoard || isPicked) null else editor.items.firstOrNull { it.id == target }
    val photo = picked?.takeIf { it.kind == ItemKind.Photo }
    val frame = picked?.takeIf { it.kind == ItemKind.Frame }
    val frameCount = if (isBoard) editor.items.count { it.kind == ItemKind.Frame } else 0
    var format by remember { mutableStateOf(ExportFormat.PNG) }
    var perFrame by remember { mutableStateOf(true) }
    val pages = format == ExportFormat.PDF && frameCount > 0 && perFrame
    fun go(share: Boolean) = onGo(ExportRequest(target, format, pages, share))
    AlertDialog(
        modifier = Modifier.windowEnter(),
        onDismissRequest = onDismiss,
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
                        FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f.label) })
                    }
                }
                if (format == ExportFormat.PDF && frameCount > 0) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = perFrame, onClick = { perFrame = true }, label = { Text(if (frameCount == 1) "Frame as a page" else "Page per frame") })
                        FilterChip(selected = !perFrame, onClick = { perFrame = false }, label = { Text("Whole board") })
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
            }
        },
        confirmButton = { TextButton(onClick = { go(share = false) }) { Text("Save to phone") } },
        dismissButton = { TextButton(onClick = { go(share = true) }) { Text("Share") } },
    )
}


/**
 * The zoom, shown only while pinching and for a moment after, then fading. Tapping it before it
 * fades goes back to 100%. The pinch catches at 100% with a small buzz as it passes.
 */
@Composable
private fun ZoomReadout(editor: BoardEditor, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(false) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(editor.zoomCatches) {
        if (editor.zoomCatches > 0) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
    }
    LaunchedEffect(editor.pinching, editor.pinchesEnded) {
        if (editor.pinching) {
            shown = true
        } else if (shown) {
            kotlinx.coroutines.delay(1500)
            shown = false
        }
    }
    AnimatedVisibility(
        visible = shown,
        modifier = modifier,
        enter = androidx.compose.animation.fadeIn(tween(150)),
        exit = androidx.compose.animation.fadeOut(tween(300)),
    ) {
        val pct = editor.camera.value.zoomPercent
        Chrome(
            Modifier
                .clickable(role = Role.Button) {
                    editor.zoomToActual()
                    shown = false
                }
                .semantics { contentDescription = "Zoom $pct%, tap for 100%" },
            shape = RoundedCornerShape(20.dp),
        ) {
            Row(Modifier.height(40.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$pct%", style = MaterialTheme.typography.labelLarge)
                if (pct == 100) Icon(ToolIcons.Check, contentDescription = null, modifier = Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** The rail's first icon while the pencil is out: it puts the pencil away. */
internal const val STOP_DRAWING = "Stop drawing"

/** How long the board stays still before the helper names a frame or photo. */
const val AUTO_NAME_WAIT_MS = 5_000L

/**
 * How much of a photo's shown height, from its top, is the status bar of a screenshot: [share]
 * of the whole picture is the bar, and the crop shows from [cropTop] for [cropHeight] of it.
 * Null when the crop already hides the bar.
 */
internal fun statusBarStrip(share: Float, cropTop: Float, cropHeight: Float): Float? {
    if (cropHeight <= 0f || share <= cropTop) return null
    return ((share - cropTop) / cropHeight).coerceAtMost(1f)
}
