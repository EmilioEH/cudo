package com.emilioeh.cudo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.helper.FillKind
import com.emilioeh.cudo.helper.HelperState
import java.util.Locale

/** Icons from the bundled icon font, by code point. */
object HelperGlyphs {
    const val SPARKLE = 0xE65F
    const val SORT = 0xE574
    const val SUMMARY = 0xF071
    const val LABEL = 0xE892
    const val FILL = 0xE262
    const val REFRESH = 0xE5D5
    const val CHECK = 0xE5CA
    const val BACK = 0xE5C4
    const val FRAME = 0xE3C2
    const val TITLE = 0xE264
    const val PHOTOS = 0xE413
}

/** The helper's sparkle in the bottom bar: a Set up pill before the download, a filling ring during it, then the plain sparkle. */
@Composable
fun HelperSparkle(state: com.emilioeh.cudo.helper.HelperState, open: Boolean, onClick: () -> Unit) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    when (state) {
        is com.emilioeh.cudo.helper.HelperState.Downloading -> Box(
            Modifier
                .size(width = 48.dp, height = 40.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "Cudo helper, downloading" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.CircularProgressIndicator(
                progress = { state.fraction },
                modifier = Modifier.size(32.dp),
                color = scheme.primary,
                trackColor = colors.chromeBorder,
                strokeWidth = 2.5.dp,
            )
            Glyph(HelperGlyphs.SPARKLE, 17.dp, scheme.primary)
        }
        com.emilioeh.cudo.helper.HelperState.Ready -> Box(
            Modifier
                .size(width = 48.dp, height = 40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (open) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(20.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = "Cudo helper"
                    selected = open
                },
            contentAlignment = Alignment.Center,
        ) { JumpingSparkle(if (open) scheme.onSecondaryContainer else scheme.primary) }
        else -> Row(
            Modifier
                .padding(horizontal = 2.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.secondaryContainer, RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = "Set up Cudo helper" }
                .padding(start = 12.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(HelperGlyphs.SPARKLE, 19.dp, scheme.onSecondaryContainer)
            Text("Set up", style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/**
 * The ready sparkle, drawn as the motion lab draws it: it jumps again and again while the helper
 * works and lands when the work is done or fails. It rests still for now; idle moves come later.
 */
@Composable
private fun JumpingSparkle(rest: androidx.compose.ui.graphics.Color) {
    val beat = remember { SparkleBeat() }
    var pose by remember { mutableStateOf(StarPose.STILL) }
    val working = com.emilioeh.cudo.helper.Helper.working > 0
    val workingNow = androidx.compose.runtime.rememberUpdatedState(working)
    LaunchedEffect(working) {
        beat.work(working)
        var last = 0L
        while (!beat.resting) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) beat.step((now - last) / 1e9f)
                last = now
            }
        }
    }
    // Idle moves from the motion lab, now and then while it rests; timers only in between.
    val reduce = rememberReduceMotion()
    if (!reduce && Idles.allowed) {
        LaunchedEffect(Unit) {
            val calm = { beat.resting && !workingNow.value }
            while (true) {
                val name = Idles.awaitTurn(Idles.SPARKLE, on = { true }, ready = calm, pool = { StarIdle.POOL })
                val run = StarIdle(name)
                try {
                    var last = 0L
                    while (!run.done) {
                        androidx.compose.runtime.withFrameNanos { now ->
                            // The helper starting, or a touch on the board, melts the move into what comes next.
                            if (!calm() || Idles.touching) run.melt()
                            run.step(if (last == 0L) 0f else (now - last) / 1e9f)
                            last = now
                            pose = run.pose
                        }
                    }
                } finally {
                    pose = StarPose.STILL
                    Idles.end(Idles.SPARKLE)
                }
            }
        }
    }
    androidx.compose.foundation.Canvas(Modifier.size(width = 48.dp, height = 40.dp)) {
        with(SparkleMotion) { drawSparkle(center, 1.dp.toPx(), beat.t, beat.lap, rest, pose) }
    }
}

/** What to pick for each kind of help, when nothing picked fits. */
@Composable
fun HelperPickCard(modifier: Modifier = Modifier) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    val rows = listOf(
        Triple(HelperGlyphs.SORT, "Two or more stickies", "Sort into groups, sum up"),
        Triple(HelperGlyphs.FRAME, "A frame", "Sum up, sort inside, name ideas"),
        Triple(HelperGlyphs.TITLE, "Text boxes", "Fill with names, places, copy"),
        Triple(HelperGlyphs.PHOTOS, "Photos in a collage", "Suggest a layout"),
    )
    Chrome(modifier.width(280.dp), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(vertical = 8.dp).semantics(mergeDescendants = false) { contentDescription = "What the helper works on" }) {
            Row(Modifier.padding(start = 16.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(HelperGlyphs.SPARKLE, 18.dp, scheme.primary)
                Text("Pick one of these to start", style = MaterialTheme.typography.labelLarge, color = colors.chromeContent, modifier = Modifier.padding(start = 8.dp))
            }
            for ((g, t, sub) in rows) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph(g, 22.dp, colors.chromeContent.copy(alpha = 0.7f))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(t, style = MaterialTheme.typography.labelLarge, color = colors.chromeContent)
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = colors.chromeContent.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** One icon from the bundled icon font. */
@Composable
fun Glyph(code: Int, size: Dp = 22.dp, tint: Color = LocalCanvasColors.current.chromeContent, modifier: Modifier = Modifier) {
    Text(
        String(Character.toChars(code)),
        fontFamily = Symbols.outlined,
        fontSize = (size.value).sp,
        color = tint,
        modifier = modifier,
    )
}

/** One thing the helper can do with what's picked. */
data class HelperAction(val id: String, val glyph: Int, val title: String, val sub: String)

/**
 * The helper's card, opened from the sparkle: what it can do with what's picked, and the Fill
 * with page. It grows up out of the bottom bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelperCard(
    actions: List<HelperAction>,
    textCount: Int,
    onAction: (String) -> Unit,
    onFill: (FillKind?, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCanvasColors.current
    val scheme = MaterialTheme.colorScheme
    var filling by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf<FillKind?>(null) }
    var describe by remember { mutableStateOf("") }
    Chrome(modifier.width(if (filling) 296.dp else 264.dp), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            if (!filling) {
                Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph(HelperGlyphs.SPARKLE, 18.dp, scheme.primary)
                    Text("Cudo helper", style = MaterialTheme.typography.labelMedium, color = colors.chromeContent.copy(alpha = 0.7f), modifier = Modifier.padding(start = 8.dp))
                }
                for (a in actions) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(role = Role.Button) { if (a.id == ACTION_FILL) filling = true else onAction(a.id) }
                            .semantics(mergeDescendants = true) { contentDescription = a.title }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(a.glyph, 24.dp)
                        Column(Modifier.padding(start = 14.dp)) {
                            Text(a.title, style = MaterialTheme.typography.labelLarge, color = colors.chromeContent)
                            Text(a.sub, style = MaterialTheme.typography.bodySmall, color = colors.chromeContent.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().height(44.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button) { filling = false }.semantics { contentDescription = "Back" },
                        contentAlignment = Alignment.Center,
                    ) { Glyph(HelperGlyphs.BACK, 22.dp) }
                    Text("Fill with", style = MaterialTheme.typography.titleSmall, color = colors.chromeContent)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.chromeBorder))
                val best = kind == null && describe.isBlank()
                Row(
                    Modifier
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (best) scheme.secondaryContainer else Color.Transparent)
                        .clickable(role = Role.RadioButton) {
                            kind = null
                            describe = ""
                        }
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Best guess for each"
                            selected = best
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(HelperGlyphs.SPARKLE, 22.dp, scheme.primary)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("Best guess for each", style = MaterialTheme.typography.labelLarge, color = if (best) scheme.onSecondaryContainer else colors.chromeContent)
                        Text("Reads what each item says now", style = MaterialTheme.typography.bodySmall, color = (if (best) scheme.onSecondaryContainer else colors.chromeContent).copy(alpha = 0.7f))
                    }
                    if (best) Glyph(HelperGlyphs.CHECK, 20.dp, scheme.primary)
                }
                Text("Or the same kind for all", style = MaterialTheme.typography.bodySmall, color = colors.chromeContent.copy(alpha = 0.65f), modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 6.dp))
                FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (k in FillKind.entries) {
                        val on = kind == k
                        Box(
                            Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (on) scheme.secondaryContainer else Color.Transparent)
                                .border(1.dp, if (on) scheme.primary else colors.chromeBorder, RoundedCornerShape(16.dp))
                                .clickable(role = Role.RadioButton) {
                                    kind = if (on) null else k
                                    describe = ""
                                }
                                .semantics { selected = on }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(k.label, style = MaterialTheme.typography.labelMedium, color = if (on) scheme.onSecondaryContainer else colors.chromeContent) }
                    }
                }
                Box(
                    Modifier
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp)
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.surfaceContainerHigh)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (describe.isEmpty()) Text("Or describe it, like “Italian dishes”", style = MaterialTheme.typography.bodyMedium, color = colors.chromeContent.copy(alpha = 0.5f))
                    BasicTextField(
                        describe,
                        onValueChange = {
                            describe = it.take(80)
                            if (it.isNotBlank()) kind = null
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.chromeContent),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onFill(kind, describe.ifBlank { null }) }),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Describe what to fill" },
                    )
                }
                Button(
                    onClick = { onFill(kind, describe.ifBlank { null }) },
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp).fillMaxWidth(),
                ) { Text(if (textCount == 1) "Fill 1 item" else "Fill $textCount items") }
            }
        }
    }
}

const val ACTION_SORT = "sort"
const val ACTION_SUMMARY = "summary"
const val ACTION_NAMES = "names"
const val ACTION_FILL = "fill"

/** The first-time question before the helper downloads. */
@Composable
fun HelperDownloadDialog(wifiOnly: Boolean, onDownload: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.windowEnter(),
        onDismissRequest = onDismiss,
        icon = { Glyph(HelperGlyphs.SPARKLE, 30.dp, MaterialTheme.colorScheme.primary) },
        title = { Text("Download Cudo’s helper?") },
        text = {
            Text(
                "Sorting, summaries, name ideas, Fill with and collage Suggest run right on your phone with Gemma, an open model from Google. " +
                    "It is a one-time 2.4 GB download${if (wifiOnly) " over Wi-Fi" else ""}, and nothing you make leaves your phone.",
            )
        },
        confirmButton = { Button(onClick = onDownload) { Text("Download") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

/** Gigabytes with one decimal, like 0.9. */
fun gigabytes(bytes: Long): String = String.format(Locale.US, "%.1f", bytes / 1_000_000_000.0)

/** The download's progress under the top bar, with Stop. */
@Composable
fun HelperProgress(state: HelperState.Downloading, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalCanvasColors.current
    Chrome(modifier, shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(HelperGlyphs.SPARKLE, 18.dp, MaterialTheme.colorScheme.primary)
                Text(
                    state.waiting?.let { "Getting the helper · $it" } ?: "Getting the helper · ${gigabytes(state.done)} of ${gigabytes(state.total)} GB",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.chromeContent,
                    modifier = Modifier.padding(start = 8.dp),
                )
                TextButton(onClick = onStop) { Text("Stop") }
            }
            LinearProgressIndicator(
                progress = { state.fraction },
                modifier = Modifier.padding(end = 12.dp).fillMaxWidth().height(3.dp).semantics { contentDescription = "Helper download" },
            )
        }
    }
}

/** What the helper is busy with, like "Sorting 9 notes…", with Stop. */
@Composable
fun HelperBusy(text: String, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalCanvasColors.current
    Chrome(modifier, shape = RoundedCornerShape(24.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(HelperGlyphs.SPARKLE, 18.dp, MaterialTheme.colorScheme.primary)
            Text(text, style = MaterialTheme.typography.labelLarge, color = colors.chromeContent, modifier = Modifier.padding(start = 8.dp))
            TextButton(onClick = onStop) { Text("Stop") }
        }
    }
}

/** Where name ideas come from: the board screen gives a frame's ideas, or asks to download the helper. */
/** What name ideas came back: the names, or why there are none. */
sealed interface NameResult {
    data class Ideas(val names: List<String>) : NameResult
    data class Problem(val why: String) : NameResult
}

class NameIdeasSource(
    val ready: Boolean,
    val load: suspend (String) -> NameResult,
    val askDownload: () -> Unit,
)

val LocalNameIdeas = compositionLocalOf<NameIdeasSource?> { null }

/** A row of name ideas under a frame's name while you rename it; a tap uses one. */
@Composable
fun NameIdeas(frameId: String, onPick: (String) -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val source = LocalNameIdeas.current ?: return
    val scheme = MaterialTheme.colorScheme
    var round by remember { mutableIntStateOf(0) }
    var ideas by remember(frameId) { mutableStateOf<NameResult?>(null) }
    var loading by remember { mutableStateOf(false) }
    var warm by remember { mutableStateOf(true) }
    LaunchedEffect(frameId, round, source.ready) {
        if (!source.ready) return@LaunchedEffect
        warm = com.emilioeh.cudo.helper.Helper.warm
        loading = true
        ideas = try {
            source.load(frameId)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            NameResult.Problem("The helper couldn't run just now. Tap refresh to try again.")
        }
        loading = false
    }
    // The ideas wrap onto more lines rather than running off the edge; refresh stays at the end of the first.
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.Top) {
        if (!compact) {
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) { Glyph(HelperGlyphs.SPARKLE, 18.dp, scheme.primary) }
            Spacer(Modifier.width(8.dp))
        }
        val problem = (ideas as? NameResult.Problem)?.takeIf { source.ready && !loading }
        @Composable
        fun Note(words: String) = Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) {
            Text(words, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2)
        }
        if (problem != null) Box(Modifier.weight(1f)) { Note(problem.why) }
        else FlowRow(
            Modifier.weight(1f).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            @Composable
            fun Chip(label: String, onClick: () -> Unit) {
                Box(
                    Modifier
                        .heightIn(min = 32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, scheme.outlineVariant, RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainerHigh)
                        .clickable(role = Role.Button, onClick = onClick)
                        .semantics { contentDescription = "Name idea: $label" }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface) }
            }
            when {
                !source.ready -> Chip("Get name ideas", source.askDownload)
                loading -> Box(Modifier.height(32.dp), contentAlignment = Alignment.CenterStart) {
                    Text(if (warm) "Thinking of names…" else "Starting the helper…", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                else -> when (val r = ideas) {
                    is NameResult.Ideas -> r.names.forEach { idea -> Chip(idea) { onPick(idea) } }
                    is NameResult.Problem -> {}
                    null -> Box(Modifier.height(32.dp), contentAlignment = Alignment.CenterStart) {
                        Text("Thinking of names…", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (source.ready && !loading) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button) { round++ }.semantics { contentDescription = "More name ideas" },
                contentAlignment = Alignment.Center,
            ) { Glyph(HelperGlyphs.REFRESH, 20.dp, scheme.onSurfaceVariant) }
        }
    }
}

/** Text style kept for callers that size words to match the card. */
internal val HelperCaption = TextStyle(fontSize = 12.sp)
