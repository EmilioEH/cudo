package com.emilioeh.cudo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.Camera
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Width where the inner screen layout (side panel, tools down the side) takes over. */
val WIDE_LAYOUT = 600.dp

enum class Tool(val label: String, val icon: ImageVector, val coming: String) {
    Select("Select", ToolIcons.Select, ""),
    Frame("Frame", ToolIcons.Frame, "Frames come in the next test build."),
    Sticky("Sticky note", ToolIcons.Sticky, "Sticky notes come in the next test build."),
    Text("Text", ToolIcons.Text, "Text comes in the next test build."),
    Box("Box", ToolIcons.Box, "Highlight and hide boxes come in the next test build."),
    Arrow("Arrow", ToolIcons.Arrow, "Arrows come in the next test build."),
    Photo("Photo", ToolIcons.Photo, "Photos come in the next test build."),
    More("More", ToolIcons.More, "Stitching and collages come in a later test build."),
}

/** Remembers the last view that was saved, so moving around saves only when something changed. */
private class CameraSaver(var last: Camera) {
    fun flush(current: Camera, save: (Camera) -> Unit) {
        if (current != last) {
            last = current
            save(current)
        }
    }
}

@Composable
fun BoardScreen(
    board: Board,
    onSaveCamera: (Camera) -> Unit,
    onRename: (String) -> Unit,
    onBack: () -> Unit,
) {
    val camera = remember(board.id) { mutableStateOf(board.camera) }
    val saver = remember(board.id) { CameraSaver(board.camera) }
    val save by rememberUpdatedState(onSaveCamera)
    var renaming by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Autosave the view shortly after it stops moving, when the app goes to the background,
    // and when the board closes.
    LaunchedEffect(board.id) {
        snapshotFlow { camera.value }.collectLatest {
            delay(700)
            saver.flush(it, save)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, board.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) saver.flush(camera.value, save)
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            saver.flush(camera.value, save)
        }
    }

    BackHandler(onBack = onBack)

    val onTool: (Tool) -> Unit = { tool ->
        if (tool != Tool.Select) {
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(tool.coming)
            }
        }
    }
    val onUndoRedo: () -> Unit = {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar("Undo and redo come with the drawing tools.")
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(LocalCanvasColors.current.background)) {
        val wide = maxWidth >= WIDE_LAYOUT
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    BoardCanvas(camera, Modifier.fillMaxSize())
                    EmptyHint(Modifier.align(Alignment.Center))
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
                            camera = camera,
                            onBack = onBack,
                            onRename = { renaming = true },
                            onUndoRedo = onUndoRedo,
                            modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(12.dp),
                        )
                        ToolBar(
                            vertical = true,
                            onTool = onTool,
                            modifier = Modifier.align(Alignment.CenterStart).padding(12.dp),
                        )
                        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
                    }
                }
                SidePanel(
                    name = board.name,
                    camera = camera,
                    onRename = { renaming = true },
                    modifier = Modifier.width(300.dp).fillMaxHeight(),
                )
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                BoardCanvas(camera, Modifier.fillMaxSize())
                EmptyHint(Modifier.align(Alignment.Center).padding(horizontal = 32.dp))
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    TopBar(
                        name = board.name,
                        camera = camera,
                        onBack = onBack,
                        onRename = { renaming = true },
                        onUndoRedo = onUndoRedo,
                        modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(12.dp),
                    )
                    ToolBar(
                        vertical = false,
                        onTool = onTool,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                    )
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
                }
            }
        }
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

@Composable
private fun EmptyHint(modifier: Modifier = Modifier) {
    Text(
        "Drag to move around, pinch to zoom.\nThe drawing tools come in the next test build.",
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun TopBar(
    name: String,
    camera: MutableState<Camera>,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onUndoRedo: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                IconButton(onClick = onUndoRedo, modifier = Modifier.alpha(0.4f)) {
                    Icon(ToolIcons.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = onUndoRedo, modifier = Modifier.alpha(0.4f)) {
                    Icon(ToolIcons.Redo, contentDescription = "Redo")
                }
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
private fun ToolBar(vertical: Boolean, onTool: (Tool) -> Unit, modifier: Modifier = Modifier) {
    Chrome(modifier, shape = RoundedCornerShape(22.dp)) {
        if (vertical) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Tool.entries.forEach { ToolButton(it, it == Tool.Select) { onTool(it) } }
            }
        } else {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Tool.entries.forEach { ToolButton(it, it == Tool.Select) { onTool(it) } }
            }
        }
    }
}

@Composable
private fun ToolButton(tool: Tool, selected: Boolean, onClick: () -> Unit) {
    val ready = tool == Tool.Select
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = tool.label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            tool.icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp).alpha(if (ready) 1f else 0.4f),
            tint = if (selected) MaterialTheme.colorScheme.primary else LocalCanvasColors.current.chromeContent,
        )
    }
}

@Composable
private fun SidePanel(
    name: String,
    camera: MutableState<Camera>,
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
                PanelLabel("Selection")
                Text(
                    "Nothing selected. Colors, layers and other settings for the item you pick will show here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PanelLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}
