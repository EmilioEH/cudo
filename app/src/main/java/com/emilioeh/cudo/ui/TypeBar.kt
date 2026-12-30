package com.emilioeh.cudo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilioeh.cudo.edit.BoardEditor.KindCount
import com.emilioeh.cudo.model.PickKind

private fun kindIcon(kind: PickKind): ImageVector = when (kind) {
    PickKind.Sticky -> ToolIcons.Sticky
    PickKind.Photo -> ToolIcons.Photo
    PickKind.Shape -> ToolIcons.Box
    PickKind.Text -> ToolIcons.Text
    PickKind.Line -> ToolIcons.Arrow
    PickKind.Draw -> ToolIcons.Draw
    PickKind.Icon -> ToolIcons.Icon
    PickKind.Frame -> ToolIcons.Frame
    PickKind.Group -> ToolIcons.Group
}

/**
 * What a mixed pick is made of: a part for each kind, with its count. With everything picked, a
 * tap keeps only that kind; after that, taps add kinds or take them away. Shows only while there
 * are two kinds or more.
 */
@Composable
internal fun TypeBar(kinds: List<KindCount>, onTap: (PickKind) -> Unit, modifier: Modifier = Modifier) {
    // What it last showed stays on it while it leaves.
    val last = remember { arrayOf(kinds) }
    if (kinds.isNotEmpty()) last[0] = kinds
    val calm = rememberReduceMotion()
    val ms = if (calm) 0 else 180
    AnimatedVisibility(
        visible = kinds.isNotEmpty(),
        modifier = modifier,
        enter = fadeIn(tween(ms)) + slideInVertically(tween(ms)) { -it / 5 },
        exit = fadeOut(tween(ms * 2 / 3)) + slideOutVertically(tween(ms * 2 / 3)) { -it / 5 },
    ) {
        val shown = last[0]
        val scheme = MaterialTheme.colorScheme
        val colors = LocalCanvasColors.current
        val all = shown.all { it.on }
        Chrome(Modifier.semantics { contentDescription = "Picked, by type" }, shape = RoundedCornerShape(24.dp)) {
            Row(
                Modifier.height(48.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                shown.forEachIndexed { i, k ->
                    val lit = k.on && !all
                    if (i > 0) {
                        val line = !lit && !(shown[i - 1].on && !all)
                        Box(Modifier.width(1.dp).height(20.dp).background(if (line) colors.chromeBorder else Color.Transparent))
                    }
                    val tint = if (lit) scheme.onSecondaryContainer else colors.chromeContent
                    Row(
                        Modifier
                            .height(48.dp)
                            .widthIn(min = 53.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(enabled = kinds.isNotEmpty(), role = Role.Button) { onTap(k.kind) }
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${k.count} ${if (k.count == 1) k.kind.one else k.kind.many}"
                                selected = k.on
                            }
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (lit) scheme.secondaryContainer else Color.Transparent)
                            .padding(horizontal = 9.dp)
                            .alpha(if (k.on) 1f else 0.5f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(kindIcon(k.kind), contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
                        Text("${k.count}", color = tint, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}
