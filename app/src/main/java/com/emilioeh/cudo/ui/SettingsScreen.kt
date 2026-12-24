package com.emilioeh.cudo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.data.AppSettings
import kotlinx.coroutines.launch
import com.emilioeh.cudo.data.JpgQuality
import com.emilioeh.cudo.data.NewColors
import com.emilioeh.cudo.data.PhotoSharpness
import com.emilioeh.cudo.data.GridSpacing
import com.emilioeh.cudo.model.Palette

/** The settings the whole app shares. The app provides one; screens shown alone make their own. */
val LocalSettings = compositionLocalOf<AppSettings?> { null }

/** The app's settings, from the app or read straight from the phone. */
@Composable
fun appSettings(): AppSettings {
    val context = LocalContext.current
    return LocalSettings.current ?: remember(context) { AppSettings.from(context) }
}

/** Settings: the colors new items start in, and photo sharpness on the board and in JPG exports. */
@Composable
fun SettingsScreen(settings: AppSettings, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(ToolIcons.BackArrow, contentDescription = "Close settings") }
                Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Heading("Colors for new items")
                Text(
                    "A new note takes the color you last gave a note on that board, and this color when the board has none.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                val c = settings.newColors
                ColorChoice("Sticky notes", c.note) { settings.newColors = c.copy(note = it) }
                ColorChoice("Shapes", c.shape) { settings.newColors = c.copy(shape = it) }
                ColorChoice("Text", c.text) { settings.newColors = c.copy(text = it) }
                ColorChoice("Lines and arrows", c.line) { settings.newColors = c.copy(line = it) }
                ColorChoice("Pencil", c.pen) { settings.newColors = c.copy(pen = it) }

                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = scheme.outlineVariant)
                Heading("Board")
                Toggle("Snap to grid and items", "Lines up what you move with the grid and with other items.", settings.snapping) { settings.snapping = it }
                Choice(
                    "Grid spacing",
                    "How far apart the dots are, in points at 100%. Moved items snap to them while snapping is on.",
                    GridSpacing.entries.map { it.label },
                    settings.gridSpacing.ordinal,
                ) { settings.gridSpacing = GridSpacing.entries[it] }
                Toggle("Menu on the left side", "Puts the corner menu at the bottom left, for your left hand.", settings.arcLeft) { settings.arcLeft = it }

                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = scheme.outlineVariant)
                HelperSection(settings)

                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = scheme.outlineVariant)
                Heading("Opening")
                Text(
                    "Cudo opens by making its logo: the long one after an update, the short one after that. A tap skips it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.OutlinedButton(onClick = { LogoOpening.replay = "full" }) { Text("Play the long one") }
                    androidx.compose.material3.OutlinedButton(onClick = { LogoOpening.replay = "quick" }) { Text("Play the short one") }
                }

                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = scheme.outlineVariant)
                Heading("Photos")
                Choice(
                    "Photos on the board",
                    "Sharp keeps new photos with twice the detail when you zoom in, and uses more space. The photo as taken is always kept for exports.",
                    PhotoSharpness.entries.map { it.label },
                    settings.photoSharpness.ordinal,
                ) { settings.photoSharpness = PhotoSharpness.entries[it] }
                Choice(
                    "JPG exports",
                    "Smaller files, or more detail. PNG and PDF exports always keep full detail.",
                    JpgQuality.entries.map { it.label },
                    settings.jpgQuality.ordinal,
                ) { settings.jpgQuality = JpgQuality.entries[it] }
            }
        }
    }
}

/** An on/off setting: its name and what it does, with a switch at the end. */
@Composable
private fun Toggle(name: String, help: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .clickable(enabled = enabled, role = Role.Switch) { onChange(!on) }
            .semantics(mergeDescendants = true) {
                contentDescription = name
                stateDescription = if (on) "On" else "Off"
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(name, style = MaterialTheme.typography.labelLarge)
            Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.Switch(checked = on, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

/** A row of the one-tap colors; the one in use is ringed. */
@Composable
private fun ColorChoice(name: String, current: Long, onPick: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Palette.argb.forEachIndexed { i, argb ->
                val on = argb == current
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onPick(argb) }
                        .semantics {
                            contentDescription = "${Palette.names[i]} $name"
                            selected = on
                        },
                    contentAlignment = Alignment.Center,
                ) { Dot(argb, false, on, 40.dp) }
            }
        }
    }
}

/** A choice of a few named options, side by side. */
@Composable
private fun Choice(name: String, help: String, options: List<String>, picked: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
            options.forEachIndexed { i, label ->
                SegmentedButton(
                    selected = i == picked,
                    onClick = { onPick(i) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    modifier = Modifier.semantics { contentDescription = "$name: $label" },
                ) { Text(label) }
            }
        }
        Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The helper: what it does, whether it's on the phone, and how it downloads. */
@Composable
private fun HelperSection(settings: AppSettings) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val state = com.emilioeh.cudo.helper.Helper.state
    androidx.compose.runtime.LaunchedEffect(com.emilioeh.cudo.helper.Helper.state is com.emilioeh.cudo.helper.HelperState.Downloading) {
        com.emilioeh.cudo.helper.Helper.refresh(context)
        // Only a download under way needs watching.
        while (com.emilioeh.cudo.helper.Helper.state is com.emilioeh.cudo.helper.HelperState.Downloading) {
            kotlinx.coroutines.delay(700L)
            com.emilioeh.cudo.helper.Helper.refresh(context)
        }
    }
    Heading("Helper")
    Text(
        "Sorting, summaries, name ideas, Fill with and collage Suggest all run on this phone. Nothing you make is sent anywhere.",
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("On-device helper", style = MaterialTheme.typography.labelLarge)
            Text(
                when (state) {
                    com.emilioeh.cudo.helper.HelperState.Ready -> "${com.emilioeh.cudo.helper.HelperModel.NAME} · ${gigabytes(com.emilioeh.cudo.helper.Helper.size(context).takeIf { it > 0 } ?: com.emilioeh.cudo.helper.HelperModel.BYTES)} GB on your phone"
                    is com.emilioeh.cudo.helper.HelperState.Downloading -> state.waiting ?: "Downloading · ${gigabytes(state.done)} of ${gigabytes(state.total)} GB"
                    is com.emilioeh.cudo.helper.HelperState.Failed -> state.why
                    com.emilioeh.cudo.helper.HelperState.Missing -> "${com.emilioeh.cudo.helper.HelperModel.NAME} · 2.4 GB download"
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        when (state) {
            com.emilioeh.cudo.helper.HelperState.Ready -> androidx.compose.material3.OutlinedButton(onClick = {
                scope.launch { com.emilioeh.cudo.helper.Helper.remove(context) }
            }) { Text("Remove", color = scheme.error) }
            is com.emilioeh.cudo.helper.HelperState.Downloading -> androidx.compose.material3.OutlinedButton(onClick = {
                com.emilioeh.cudo.helper.Helper.stop(context)
            }) { Text("Stop") }
            else -> androidx.compose.material3.OutlinedButton(onClick = {
                com.emilioeh.cudo.helper.Helper.download(context, settings.helperWifiOnly)
            }) { Text("Download") }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { com.emilioeh.cudo.helper.Helper.loadProblem(context) }
    com.emilioeh.cudo.helper.Helper.lastProblem?.let {
        Text("Last problem · $it", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }
    Toggle("Download only on Wi-Fi", "Waits for Wi-Fi to fetch the helper.", settings.helperWifiOnly) { settings.helperWifiOnly = it }
    Toggle("Show the sparkle button", "In the bottom bar of every board.", settings.helperSparkle) { settings.helperSparkle = it }
    val helperReady = state == com.emilioeh.cudo.helper.HelperState.Ready
    Toggle(
        "Name frames and photos for me",
        if (helperReady) "For ones still called Frame or Photo. Names you type stay." else "Starts once the helper is downloaded.",
        settings.helperAutoName,
        enabled = helperReady,
    ) { settings.helperAutoName = it }
}
