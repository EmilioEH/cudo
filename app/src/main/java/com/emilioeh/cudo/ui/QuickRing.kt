package com.emilioeh.cudo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The round button at the middle of the ring, under the finger. */
private val QUICK_HUB = 44.dp

/** Each choice around it. */
private val QUICK_CHOICE = 52.dp

/** How far the choices sit from the middle. */
private val QUICK_RADIUS = 74.dp

/**
 * The add ring that a long press on empty board opens under the finger: the same choices as the
 * corner menu's Add ring, in a full circle. The middle button steps back a ring, then closes.
 * [at] is the finger's spot on screen, in pixels.
 */
@Composable
fun QuickRing(at: Pair<Float, Float>, items: List<ArcItem>, canGoBack: Boolean, onHub: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalCanvasColors.current
    // The back button appears under the finger, then each choice springs out of it, 30 ms apart.
    val reduce = rememberReduceMotion()
    val hubIn = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { hubIn.animateTo(1f, androidx.compose.animation.core.spring(PANEL_DAMPING, PANEL_STIFFNESS)) }
    val ringKey = items.map { it.description }
    val outs = androidx.compose.runtime.remember(ringKey) { List(items.size) { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) } }
    androidx.compose.runtime.LaunchedEffect(ringKey) {
        outs.forEachIndexed { i, a ->
            launch {
                kotlinx.coroutines.delay(40L + 30L * i)
                a.animateTo(1f, androidx.compose.animation.core.spring(PANEL_DAMPING, PANEL_STIFFNESS))
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val d = LocalDensity.current
        val reach = QUICK_RADIUS + QUICK_CHOICE / 2 + 8.dp
        // Kept whole on screen near the edges.
        val cx: Dp = with(d) { at.first.toDp() }.coerceIn(reach, (maxWidth - reach).coerceAtLeast(reach))
        val cy: Dp = with(d) { at.second.toDp() }.coerceIn(reach, (maxHeight - reach).coerceAtLeast(reach))
        val n = items.size
        items.forEachIndexed { i, item ->
            // Evenly round the circle, starting straight up.
            val a = -PI / 2 + 2 * PI * i / n
            val x = cx + QUICK_RADIUS * cos(a).toFloat() - QUICK_CHOICE / 2
            val y = cy + QUICK_RADIUS * sin(a).toFloat() - QUICK_CHOICE / 2
            val tint = when {
                item.danger -> scheme.error
                item.on -> scheme.primary
                else -> colors.chromeContent
            }
            val reachPx = with(d) { QUICK_RADIUS.toPx() }
            Box(
                Modifier
                    .offset(x, y)
                    .size(QUICK_CHOICE)
                    .graphicsLayer {
                        val p = outs.getOrNull(i)?.value ?: 1f
                        translationX = -reachPx * cos(a).toFloat() * (1f - p)
                        translationY = -reachPx * sin(a).toFloat() * (1f - p)
                        scaleX = 0.4f + 0.6f * p
                        scaleY = 0.4f + 0.6f * p
                        alpha = (p * 2.5f).coerceIn(0f, 1f)
                    }
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(colors.chrome)
                    .border(1.dp, if (item.on) scheme.primary else colors.chromeBorder, CircleShape)
                    .clickable(enabled = item.enabled, role = Role.Button) { item.onClick() }
                    .semantics {
                        contentDescription = item.description
                        selected = item.on
                    }
                    .alpha(if (item.enabled) 1f else 0.35f),
                contentAlignment = Alignment.Center,
            ) {
                val icon = item.icon
                if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
            }
        }
        Box(
            Modifier
                .offset(cx - QUICK_HUB / 2, cy - QUICK_HUB / 2)
                .size(QUICK_HUB)
                .graphicsLayer {
                    scaleX = 0.6f + 0.4f * hubIn.value
                    scaleY = 0.6f + 0.4f * hubIn.value
                    alpha = (hubIn.value * 2f).coerceIn(0f, 1f)
                }
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(scheme.primary)
                .clickable(role = Role.Button, onClick = onHub)
                .semantics { contentDescription = if (canGoBack) "Back" else "Close the add ring" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(ToolIcons.BackArrow, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.padding(10.dp))
        }
    }
}
