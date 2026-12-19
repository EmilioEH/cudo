package com.emilioeh.cudo

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.ui.BoardScreen
import com.emilioeh.cudo.ui.CudoTheme
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val OUT = "build/outputs/roborazzi"

// The Fold 8 at its own density (420 dpi): cover screen 1248 x 1972 px, inner screen 2448 x 1848 px.
private const val REAL_COVER = "w475dp-h751dp-420dpi"
private const val REAL_INNER = "w933dp-h704dp-420dpi"

/** The new layout at the phone's real size, for review before any test build. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ReviewShots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = 1_765_800_000_000L

    private val items = com.emilioeh.cudo.model.routeLines(listOf(
        Item("f1", ItemKind.Frame, -120f, 60f, 170f, 320f, title = "Home"),
        Item("f2", ItemKind.Frame, 110f, 60f, 170f, 320f, title = "Player"),
        Item("p1", ItemKind.Box, -120f, 10f, 130f, 90f, filled = true, color = Palette.BLUE),
        Item("b1", ItemKind.Box, -120f, 150f, 120f, 44f, filled = true, color = Palette.RED),
        Item("p2", ItemKind.Box, 110f, 20f, 130f, 130f, filled = true, color = Palette.PURPLE),
        Item("s1", ItemKind.Sticky, 110f, 170f, 130f, 110f, text = "Tap plays the song"),
        Item("a1", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "b1", toId = "p2", endHead = true),
        Item("t", ItemKind.Text, 0f, -190f, 320f, 40f, fontSize = 30f, bold = true, text = "Play flow"),
        Item("s2", ItemKind.Sticky, -10f, 330f, 150f, 150f, color = Palette.BLUE, text = "Bigger play button?"),
    ))

    private fun board(selected: String? = null, arcLeft: Boolean = false) {
        if (arcLeft) {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
            app.getSharedPreferences("cudo_prefs", Context.MODE_PRIVATE).edit().putBoolean("arc_left", true).commit()
        }
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent {
            CudoTheme(dark = true) {
                BoardScreen(
                    Board("a", "Vox Motif player", now, now, colorIndex = 0, camera = Camera(60f, 70f, 1f), items = items),
                    onSaveCamera = {},
                    onSaveItems = {},
                    onRename = {},
                    onBack = {},
                    startSelected = selected,
                )
            }
        }
        // The phone's status bar and gesture bar, so the screens show the room they take.
        compose.runOnUiThread {
            val d = compose.activity.resources.displayMetrics.density
            val bars = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (40 * d).toInt(), 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (16 * d).toInt()))
                .build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, bars)
        }
        compose.waitForIdle()
    }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        captureScreenRoboImage("$OUT/$name.png")
    }

    private fun all(screen: String) {
        board()
        shot("r1-nothing-picked-$screen")
        tap("Open menu")
        shot("r2-menu-open-$screen")
        tap("Add items")
        shot("r3-add-ring-$screen")
        tap("Shapes")
        shot("r3b-shape-ring-$screen")
        tap("Back")
        tap("Back")
        tap("Sticky notes")
        shot("r4-sticky-ring-$screen")
        tap("Sticky note color")
        shot("r4b-sticky-colors-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun menuCover() = all("cover")
    @Config(qualifiers = REAL_INNER) @Test fun menuInner() = all("inner")

    private fun picked(screen: String) {
        board(selected = "s1")
        shot("r5-item-picked-$screen")
        tap("Style, arrange and align")
        shot("r6-right-panel-$screen")
        compose.onNodeWithContentDescription("Bigger").assertExists()
        compose.onNode(androidx.compose.ui.test.hasScrollAction()).performScrollToNode(androidx.compose.ui.test.hasContentDescription("Bigger"))
        compose.waitForIdle()
        shot("r6a-text-size-$screen")
        tap("Arrange")
        shot("r6b-arrange-$screen")
        tap("Style")
        tap("Font")
        shot("r6c-fonts-wide-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun pickedCover() = picked("cover")
    @Config(qualifiers = REAL_INNER) @Test fun pickedInner() = picked("inner")

    private fun sides(screen: String) {
        board()
        tap("Frames and layers")
        shot("r7-left-panel-$screen")
        tap("Hide frames and layers")
        tap("Board menu")
        shot("r8-burger-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun sidesCover() = sides("cover")
    @Config(qualifiers = REAL_INNER) @Test fun sidesInner() = sides("inner")

    private fun flipped(screen: String) {
        board(arcLeft = true)
        tap("Open menu")
        shot("r9-flipped-left-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun flippedCover() = flipped("cover")
    @Config(qualifiers = REAL_INNER) @Test fun flippedInner() = flipped("inner")

    private fun folded(screen: String) {
        board()
        tap("Hide map")
        shot("r1b-map-folded-$screen")
        compose.onNodeWithContentDescription("Show map, zoom 100%").assertExists()
        tap("Show map, zoom 100%")
        compose.onNodeWithContentDescription("Hide map").assertExists()
    }

    @Config(qualifiers = REAL_COVER) @Test fun foldedCover() = folded("cover")
    @Config(qualifiers = REAL_INNER) @Test fun foldedInner() = folded("inner")

    private fun foldedLeft(screen: String) {
        board(arcLeft = true)
        tap("Hide map")
        tap("Open menu")
        shot("r9b-map-folded-flipped-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun foldedLeftCover() = foldedLeft("cover")
    @Config(qualifiers = REAL_INNER) @Test fun foldedLeftInner() = foldedLeft("inner")
}
