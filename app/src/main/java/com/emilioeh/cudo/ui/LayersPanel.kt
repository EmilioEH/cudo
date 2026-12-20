package com.emilioeh.cudo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind

/** What a row in the layers list shows for [item]. */
private fun layerName(item: Item): String {
    val words = when (item.kind) {
        ItemKind.Frame -> item.frameTitle()
        ItemKind.Sticky, ItemKind.Text -> item.text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        ItemKind.Icon -> item.glyph.replace('_', ' ')
        else -> ""
    }
    val kind = kindName(item)
    return when {
        words.isEmpty() -> kind
        item.kind == ItemKind.Frame -> words
        else -> "$kind: ${words.take(40)}"
    }
}

fun layerIcon(item: Item): ImageVector = when (item.kind) {
    ItemKind.Sticky -> ToolIcons.Sticky
    ItemKind.Text -> ToolIcons.Text
    ItemKind.Box -> shapeIcon(item.shape)
    ItemKind.Photo -> when {
        item.isStitch -> ToolIcons.Stitch
        item.isCollage -> ToolIcons.Collage
        else -> ToolIcons.Photo
    }
    ItemKind.Frame -> ToolIcons.Frame
    ItemKind.Line -> if (item.endHead || item.startHead) ToolIcons.Arrow else ToolIcons.Line
    ItemKind.Icon -> ToolIcons.Icon
    ItemKind.Draw -> ToolIcons.Scribble
}

/**
 * The frames on the board and every item, top to bottom. Tapping a row moves the view to it and
 * picks it.
 */
@Composable
fun LayersPanel(editor: BoardEditor, onClose: () -> Unit, onPicked: () -> Unit, modifier: Modifier = Modifier) {
    var tab by remember { mutableIntStateOf(0) }
    val items = editor.items
    val frames = items.filter { it.kind == ItemKind.Frame }
    // What sits on top comes first, the way layers read in other apps.
    val layers = items.asReversed()
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Frames and layers", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(ToolIcons.Close, contentDescription = "Close frames and layers") }
        }
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Frames (${frames.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Layers (${items.size})") })
        }
        val shown = if (tab == 0) frames else layers
        if (shown.isEmpty()) {
            Text(
                if (tab == 0) "No frames yet. Add one from Add, then Frame." else "Nothing on this board yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        } else {
            LazyColumn(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                items(shown, key = { it.id }) { item ->
                    val picked = item.id in editor.selectedIds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (picked) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier,
                            )
                            .clickable(role = Role.Button, onClickLabel = "Go to") {
                                editor.showItem(item.id)
                                onPicked()
                            }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(layerIcon(item), contentDescription = null, modifier = Modifier.size(22.dp))
                        Text(
                            layerName(item),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (item.locked) Icon(ToolIcons.Lock, contentDescription = "Locked", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Spacer(Modifier.width(1.dp))
    }
}
