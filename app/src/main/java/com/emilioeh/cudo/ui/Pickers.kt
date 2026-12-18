package com.emilioeh.cudo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

/** A full-screen page with a title, a close button and a search box over [content]. */
@Composable
private fun PickerPage(
    title: String,
    query: String,
    onQuery: (String) -> Unit,
    searchHint: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(ToolIcons.Close, contentDescription = "Close $title".lowercase().replaceFirstChar { it.uppercase() }) }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = onQuery,
                    placeholder = { Text(searchHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                        .semantics { contentDescription = searchHint },
                )
                content()
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
    )
}

/**
 * Every Google font, each shown in itself, with search and kinds to narrow it. Picking one that
 * isn't on the phone yet downloads it first, so the text never jumps to it later.
 */
@Composable
fun FontPickerDialog(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit, onFailed: (String) -> Unit) {
    val context = LocalContext.current
    val resolver = LocalFontFamilyResolver.current
    val scope = rememberCoroutineScope()
    val all = remember { Fonts.all(context) }
    val recent = remember { Fonts.recent(context).filter { it !in Fonts.builtIn } }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf<String?>(null) }
    val shown = remember(query, category) { Fonts.search(all, query, category) }
    val categoryOf = remember(all) { all.associate { it.name to it.category } }

    fun choose(name: String) {
        if (loading != null) return
        loading = name
        scope.launch {
            val ok = Fonts.load(name, resolver)
            loading = null
            if (ok) {
                Fonts.remember(context, name)
                onPick(name)
            } else {
                onFailed(name)
            }
        }
    }

    PickerPage("Fonts", query, { query = it }, "Search fonts", onDismiss) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
            for (c in Fonts.categories) {
                FilterChip(selected = category == c, onClick = { category = if (category == c) null else c }, label = { Text(c) })
            }
        }
        val plain = query.isBlank() && category == null
        LazyColumn(Modifier.fillMaxSize()) {
            if (plain) {
                item(key = "h-built") { SectionHeader("Built in, work without a connection") }
                items(Fonts.builtIn, key = { "b-$it" }) { name ->
                    FontRow(name, categoryOf[name].orEmpty(), name == current, loading == name) { choose(name) }
                }
                if (recent.isNotEmpty()) {
                    item(key = "h-recent") { SectionHeader("Used lately") }
                    items(recent, key = { "r-$it" }) { name ->
                        FontRow(name, categoryOf[name].orEmpty(), name == current, loading == name) { choose(name) }
                    }
                }
                item(key = "h-all") { SectionHeader("All Google fonts (${all.size})") }
            } else if (shown.isEmpty()) {
                item(key = "none") {
                    Text(
                        "No fonts match.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(shown, key = { "a-${it.name}" }) { f ->
                FontRow(f.name, f.category, f.name == current, loading == f.name) { choose(f.name) }
            }
        }
    }
}

@Composable
private fun FontRow(name: String, category: String, on: Boolean, loading: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = name
                selected = on
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = TextStyle(fontFamily = Fonts.family(name), fontSize = 22.sp),
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
            if (category.isNotEmpty()) {
                Text(
                    if (Fonts.isBuiltIn(name)) "$category · built in" else category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        }
        when {
            loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            on -> Icon(ToolIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

/** The whole rounded icon set, common ones first, with search. Tapping one adds it to the board. */
@Composable
fun IconPickerDialog(onDismiss: () -> Unit, onPick: (Symbol) -> Unit) {
    val context = LocalContext.current
    val all = remember { Symbols.all(context) }
    val common = remember(all) { Symbols.commonOf(all) }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(query) { Symbols.search(all, query) }
    val plain = query.isBlank()
    PickerPage("Icons", query, { query = it }, "Search icons", onDismiss) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(76.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
        ) {
            if (plain) {
                item(key = "h-common", span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Common") }
                items(common, key = { "c-${it.char}" }) { s -> IconCell(s) { onPick(s) } }
                item(key = "h-all", span = { GridItemSpan(maxLineSpan) }) { SectionHeader("All icons (${all.size})") }
            } else if (shown.isEmpty()) {
                item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                    Text("No icons match.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                }
            }
            items(shown, key = { "a-${it.char}" }) { s -> IconCell(s) { onPick(s) } }
        }
    }
}

@Composable
private fun IconCell(symbol: Symbol, onClick: () -> Unit) {
    Column(
        Modifier
            .padding(2.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Icon: ${symbol.label}" }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Text(
                symbol.char,
                style = TextStyle(fontFamily = Symbols.outlined, fontSize = 30.sp, lineHeight = 30.sp, textAlign = TextAlign.Center),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            symbol.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(72.dp).clearAndSetSemantics { },
        )
    }
}
