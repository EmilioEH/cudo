package com.emilioeh.cudo.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.model.Item

/**
 * The one place a choice from the corner menu opens when the band has no room for it: a list of
 * fonts, every icon, any color, or a name to type. It sits at the top of the screen, and the
 * board moves so the picked item stays in view below it.
 */
sealed interface Panel {
    val title: String

    data object Fonts : Panel { override val title = "Fonts" }
    data object Icons : Panel { override val title = "Icons" }
    data object RenameBoard : Panel { override val title = "Rename board" }
    data object NameFrame : Panel { override val title = "Name frame" }
    data class AnyColor(override val title: String, val initial: Long, val apply: (Item, Long) -> Item) : Panel
}

/** The panel's frame: its name, Done, and what's in it. */
@Composable
fun ArcPanel(title: String, onDone: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier.semantics { paneTitle = title },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp,
    ) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onDone, modifier = Modifier.semantics { contentDescription = "Done with ${title.lowercase()}" }) {
                    Text("Done")
                }
            }
            content()
        }
    }
}

/** A name to type, saved with the keyboard's Done or the Save button. */
@Composable
fun NameField(current: String, maxLength: Int, clean: (String) -> String?, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(TextFieldValue(current, TextRange(0, current.length))) }
    val focus = remember { FocusRequester() }
    val cleaned = clean(value.text)
    val save = { if (cleaned != null) onSave(cleaned) }
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = { if (it.text.length <= maxLength) value = it },
            singleLine = true,
            label = { Text("Name") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        TextButton(onClick = save, enabled = cleaned != null) { Text("Save") }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
