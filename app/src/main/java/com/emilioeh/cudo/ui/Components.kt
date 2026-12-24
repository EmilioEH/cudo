package com.emilioeh.cudo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.emilioeh.cudo.data.BoardStore

/** A floating white card over the board, for the top bar, the tool bar and the zoom buttons. */
@Composable
fun Chrome(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable () -> Unit,
) {
    val colors = LocalCanvasColors.current
    Surface(
        modifier = modifier,
        shape = shape,
        color = colors.chrome,
        contentColor = colors.chromeContent,
        border = BorderStroke(1.dp, colors.chromeBorder),
        shadowElevation = 3.dp,
    ) { Box { content() } }
}

@Composable
fun RenameDialog(
    current: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    title: String = "Rename board",
    ideas: (@Composable ((String) -> Unit) -> Unit)? = null,
    /** Shown in an empty box; with it, saving a blank name is allowed and sends "". */
    blankHint: String? = null,
) {
    var value by remember { mutableStateOf(TextFieldValue(current, TextRange(0, current.length))) }
    val focus = remember { FocusRequester() }
    val clean = BoardStore.cleanName(value.text) ?: if (blankHint != null && value.text.isBlank()) "" else null
    val save = { if (clean != null) onRename(clean) }
    AlertDialog(
        modifier = Modifier.windowEnter(),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
          androidx.compose.foundation.layout.Column {
            OutlinedTextField(
                value = value,
                onValueChange = { if (it.text.length <= BoardStore.MAX_NAME) value = it },
                singleLine = true,
                label = { Text("Name") },
                placeholder = blankHint?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            if (ideas != null) {
                androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 8.dp))
                ideas { picked -> value = TextFieldValue(picked, TextRange(picked.length)) }
            }
          }
        },
        confirmButton = { TextButton(onClick = save, enabled = clean != null) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/**
 * Cudo's own message pill, in the dark board style, for short notes like "Saved to your photos".
 * Wide enough for one or two lines on the cover screen, with its action (like Undo) beside it.
 */
@Composable
fun CudoMessage(data: androidx.compose.material3.SnackbarData, modifier: Modifier = Modifier) {
    Chrome(modifier.widthIn(max = 440.dp), shape = RoundedCornerShape(24.dp)) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(
                data.visuals.message,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 3,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = 18.dp, end = if (data.visuals.actionLabel == null) 18.dp else 4.dp, top = 12.dp, bottom = 12.dp),
            )
            val action = data.visuals.actionLabel
            if (action != null) {
                TextButton(onClick = { data.performAction() }) { Text(action) }
            }
        }
    }
}

