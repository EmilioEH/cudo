package com.emilioeh.cudo

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.performTouchInput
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performImeAction
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
        Item("ph", ItemKind.Photo, 230f, 360f, 160f, 112f, src = "land.jpg", corner = 12f),
        com.emilioeh.cudo.model.strokeItem("d1", (0..24).map { i -> (-175f + i * 4f) to (250f + 14f * kotlin.math.sin(i / 3f)) }, Palette.argb[Palette.RED], 4f),
    ))

    private val photos = object : com.emilioeh.cudo.ui.PhotoSource {
        override val version = 0
        private val made by lazy {
            val bmp = android.graphics.Bitmap.createBitmap(800, 560, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.shader = android.graphics.LinearGradient(0f, 0f, 0f, 560f, 0xFF7EC8F2.toInt(), 0xFFFCE3B0.toInt(), android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, 800f, 560f, p)
            p.shader = null
            p.color = 0xFFFFD43B.toInt(); c.drawCircle(620f, 150f, 70f, p)
            p.color = 0xFF2F7D4E.toInt()
            val hill = android.graphics.Path().apply { moveTo(0f, 560f); lineTo(0f, 380f); quadTo(260f, 240f, 520f, 400f); quadTo(680f, 330f, 800f, 360f); lineTo(800f, 560f); close() }
            c.drawPath(hill, p)
            bmp.asImageBitmap()
        }
        override fun bitmap(src: String, need: Int) = made
    }

    private fun board(selected: String? = null, arcLeft: Boolean = false, list: List<Item> = items) {
        if (arcLeft) {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
            app.getSharedPreferences("cudo_prefs", Context.MODE_PRIVATE).edit().putBoolean("arc_left", true).commit()
        }
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent {
            CudoTheme(dark = true) {
                BoardScreen(
                    Board("a", "Vox Motif player", now, now, colorIndex = 0, camera = Camera(60f, 70f, 1f), items = list),
                    onSaveCamera = {},
                    onSaveItems = {},
                    onRename = {},
                    onBack = {},
                    startSelected = selected,
                    photoSource = photos,
                )
            }
        }
        bars(keyboard = 0)
    }

    /** The phone's status bar and gesture bar, and the keyboard when [keyboard] dp tall. */
    private fun bars(keyboard: Int) {
        compose.runOnUiThread {
            val d = compose.activity.resources.displayMetrics.density
            val b = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (40 * d).toInt(), 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (16 * d).toInt()))
            if (keyboard > 0) {
                b.setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (keyboard * d).toInt()))
                b.setVisible(WindowInsetsCompat.Type.ime(), true)
            }
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, b.build())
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
        tap("Draw with the pencil")
        shot("r4-pencil-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun menuCover() = all("cover")
    @Config(qualifiers = REAL_INNER) @Test fun menuInner() = all("inner")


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
        compose.onNodeWithContentDescription("Show map").assertExists()
        tap("Show map")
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

    // ---- the right-hand panel, laid out like Figma's right sidebar (props-panel-v2)

    private fun openPanel(id: String) {
        board(selected = id)
        compose.onNodeWithContentDescription("Style rail").performTouchInput { longClick() }
        compose.waitForIdle()
    }

    private fun kinds(screen: String) {
        openPanel("s1"); shot("v1-sticky-$screen")
        compose.onNodeWithContentDescription("Text color").performScrollTo(); shot("v1b-sticky-text-$screen")
    }
    private fun shape(screen: String) {
        openPanel("p2"); shot("v2-shape-$screen")
        compose.onNodeWithContentDescription("Add border").performScrollTo(); shot("v2b-shape-border-$screen")
        compose.onNode(hasContentDescription("Change kind", substring = true)).performClick(); shot("v2c-shape-kind-$screen")
    }
    private fun text(screen: String) {
        openPanel("t"); shot("v3-text-$screen")
        compose.onNodeWithContentDescription("Bold").performScrollTo(); shot("v3b-text-type-$screen")
    }
    private fun photo(screen: String) {
        openPanel("ph"); shot("v4-photo-$screen")
        compose.onNodeWithContentDescription("Crop photo").performScrollTo(); shot("v4b-photo-tools-$screen")
    }
    private fun arrow(screen: String) {
        openPanel("a1"); shot("v5-arrow-$screen")
        compose.onNodeWithContentDescription("Curved").performScrollTo(); shot("v5b-arrow-ends-$screen")
    }
    private fun frame(screen: String) {
        openPanel("f2"); shot("v6-frame-$screen")
        compose.onNodeWithContentDescription("Name color").performScrollTo(); shot("v6b-frame-name-$screen")
    }
    private fun color(screen: String) {
        openPanel("s1")
        compose.onNodeWithContentDescription("Color").performScrollTo().performClick()
        shot("v7-color-popup-$screen")
    }
    private fun font(screen: String) {
        openPanel("t")
        compose.onNodeWithContentDescription("Font").performScrollTo().performClick()
        shot("v8-font-drill-$screen")
    }
    private fun keyboard(screen: String, keyboard: Int) {
        openPanel("p2")
        compose.onNode(hasContentDescription("Corners", substring = true)).performScrollTo().performClick()
        compose.waitForIdle()
        bars(keyboard)
        compose.mainClock.advanceTimeBy(1_000)
        shot("v9-keyboard-$screen")
    }
    private fun scrolled(screen: String) {
        openPanel("s1")
        compose.onNodeWithContentDescription("Bold").performScrollTo()
        shot("v10-scrolled-$screen")
    }

    private fun eyedropper(screen: String, xDp: Float, yDp: Float) {
        openPanel("s1")
        compose.onNodeWithContentDescription("Color").performScrollTo().performClick()
        shot("v11-eyedropper-popup-$screen")
        tap("Pick a color from the board")
        val d = compose.activity.resources.displayMetrics.density
        val board = compose.onNodeWithContentDescription("Board")
        board.performTouchInput { down(androidx.compose.ui.geometry.Offset(xDp * d, yDp * d)) }
        board.performTouchInput { moveTo(androidx.compose.ui.geometry.Offset((xDp + 6) * d, (yDp + 4) * d)) }
        shot("v11b-eyedropper-picking-$screen")
        board.performTouchInput { up() }
        compose.waitForIdle()
        shot("v11c-eyedropper-picked-$screen")
    }

    // ---- props-panel-v3: sections fold

    private val foldedMatcher = androidx.compose.ui.test.SemanticsMatcher("folded section") { node ->
        node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }
            ?.any { it.startsWith("Open ") && it.endsWith(" section") } == true
    }
    private val openMatcher = androidx.compose.ui.test.SemanticsMatcher("open section") { node ->
        node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }
            ?.any { it.startsWith("Fold ") && it.endsWith(" section") } == true
    }

    private fun foldAll() {
        repeat(12) {
            if (compose.onAllNodes(openMatcher).fetchSemanticsNodes().isEmpty()) return
            compose.onAllNodes(openMatcher)[0].performScrollTo().performClick()
            compose.waitForIdle()
        }
    }

    private fun folds(screen: String) {
        openPanel("s1"); shot("f1-sticky-default-$screen")
        compose.onNodeWithContentDescription("Fold Typography section").performScrollTo()
        shot("f5-sticky-scrolled-$screen")
        foldAll(); shot("f3-sticky-all-folded-$screen")
        tap("Open Fill section"); shot("f4-sticky-fill-open-$screen")
    }
    private fun foldsShape(screen: String) {
        openPanel("p2"); shot("f2-shape-default-$screen")
        foldAll(); shot("f3b-shape-all-folded-$screen")
        tap("Open Position section"); shot("f4b-shape-position-open-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun f1Cover() = folds("cover")
    @Config(qualifiers = REAL_INNER) @Test fun f1Inner() = folds("inner")
    @Config(qualifiers = REAL_COVER) @Test fun f2Cover() = foldsShape("cover")
    @Config(qualifiers = REAL_INNER) @Test fun f2Inner() = foldsShape("inner")

    // ---- the pencil

    private fun pencil(screen: String, xDp: Float, yDp: Float) {
        board()
        tap("Open menu")
        shot("p0-top-ring-$screen")
        tap("Draw with the pencil")
        shot("p1-pencil-panel-$screen")
        val d = compose.activity.resources.displayMetrics.density
        val board = compose.onNodeWithContentDescription("Board")
        board.performTouchInput {
            down(androidx.compose.ui.geometry.Offset(xDp * d, yDp * d))
            for (i in 1..30) moveTo(androidx.compose.ui.geometry.Offset((xDp + i * 4f) * d, (yDp + 18f * kotlin.math.sin(i / 4f)) * d))
            up()
        }
        compose.waitForIdle()
        shot("p2-pencil-drew-$screen")
        tap("Tool")
        tap("Eraser")
        shot("p3-eraser-$screen")
        tap("Put the pencil away")
        shot("p4-pencil-away-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun p1Cover() = pencil("cover", 30f, 440f)
    @Config(qualifiers = REAL_INNER) @Test fun p1Inner() = pencil("inner", 280f, 560f)
    @Config(qualifiers = REAL_COVER) @Test fun p5Cover() { openPanel("d1"); shot("p5-stroke-picked-cover") }
    @Config(qualifiers = REAL_INNER) @Test fun p5Inner() { openPanel("d1"); shot("p5-stroke-picked-inner") }
    @Config(qualifiers = REAL_COVER) @Test fun p6Cover() { openPanel("s1"); tap("Change kind, now Sticky note"); shot("p6-sticky-kind-cover") }

    // ---- round 6: the new menu order, Select / Pan and undo by the map, group, frame sizes, messages

    private fun round6(screen: String, wDp: Float, hDp: Float) {
        board()
        shot("n1-board-$screen")
        tap("Open menu")
        shot("n2-top-ring-$screen")
        tap("Close menu")
        tap("Mode: Cudo, tap to change")
        tap("Pan: Move the board only")
        shot("n3-pan-$screen")
        tap("Mode: Pan, tap to change")
        tap("Cudo: Move and tap to pick")
        tap("Hide map")
        shot("n4-map-folded-$screen")
        // Two items picked: the menu offers Group.
        compose.onNodeWithContentDescription("Board").performTouchInput {
            val d = compose.activity.resources.displayMetrics.density
            click(androidx.compose.ui.geometry.Offset((wDp / 2 + 50f) * d, (hDp / 2 + 100f) * d))
        }
        compose.waitForIdle()
        tap("Select more")
        compose.onNodeWithContentDescription("Board").performTouchInput {
            val d = compose.activity.resources.displayMetrics.density
            click(androidx.compose.ui.geometry.Offset((wDp / 2 + 50f) * d, (hDp / 2 - 50f) * d))
        }
        compose.waitForIdle()
        shot("n5-two-picked-group-$screen")
        tap("Group")
        shot("n6-grouped-$screen")
        // A message, in Cudo's own pill.
        tap("Board menu")
        compose.onNodeWithText("Duplicate board").performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(300)
        shot("n7-message-$screen")
    }

    private fun frameSizes(screen: String) {
        openPanel("f1")
        tap("Change kind, now Frame")
        shot("n8-frame-sizes-$screen")
    }

    // ---- snapping and red-line gaps, for review before building

    private var snapEditor: com.emilioeh.cudo.edit.BoardEditor? = null

    /** A settings screen laid out in a frame: a header, two notes in a row, and a button. */
    private val snapItems = listOf(
        Item("f", ItemKind.Frame, 60f, 70f, 300f, 420f, title = "Settings"),
        Item("hd", ItemKind.Box, 60f, -80f, 260f, 60f, filled = true, color = Palette.BLUE),
        Item("s1", ItemKind.Sticky, -20f, 40f, 100f, 100f, color = Palette.YELLOW, text = "Account"),
        Item("s2", ItemKind.Sticky, 130f, 40f, 100f, 100f, color = Palette.PURPLE, text = "Privacy"),
        Item("bt", ItemKind.Box, 60f, 190f, 260f, 48f, filled = true, color = Palette.RED, corner = 12f),
    )

    /** Three notes in a row with matching gaps. */
    private val equalItems = listOf(
        Item("f", ItemKind.Frame, 60f, 70f, 300f, 420f, title = "Settings"),
        Item("hd", ItemKind.Box, 60f, -80f, 260f, 60f, filled = true, color = Palette.BLUE),
        Item("e1", ItemKind.Sticky, -35f, 40f, 70f, 70f, color = Palette.YELLOW, text = "A"),
        Item("e2", ItemKind.Sticky, 60f, 40f, 70f, 70f, color = Palette.PURPLE, text = "B"),
        Item("e3", ItemKind.Sticky, 155f, 40f, 70f, 70f, color = Palette.YELLOW, text = "C"),
    )

    private fun snapBoard(list: List<Item>, selected: String? = null, arcLeft: Boolean = false) {
        if (arcLeft) {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
            app.getSharedPreferences("cudo_prefs", Context.MODE_PRIVATE).edit().putBoolean("arc_left", true).commit()
        }
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent {
            CudoTheme(dark = true) {
                BoardScreen(
                    Board("g", "Settings screen", now, now, colorIndex = 0, camera = Camera(60f, 70f, 1f), items = list),
                    onSaveCamera = {},
                    onSaveItems = {},
                    onRename = {},
                    onBack = {},
                    startSelected = selected,
                    photoSource = photos,
                    onEditor = { snapEditor = it },
                )
            }
        }
        bars(keyboard = 0)
    }

    private fun g1(screen: String) {
        snapBoard(snapItems)
        shot("g1-dots-$screen")
    }

    /** Dragging the purple note: its top and middle line up with the other note's, with gaps all round. */
    private fun g2(screen: String) {
        snapBoard(snapItems, selected = "s2")
        compose.runOnUiThread { snapEditor!!.showSnap("s2") }
        shot("g2-drag-gaps-$screen")
    }

    /** Three notes evenly spaced: the matching gaps show pink. */
    private fun g3(screen: String) {
        snapBoard(equalItems, selected = "e2")
        compose.runOnUiThread { snapEditor!!.showSnap("e2") }
        shot("g3-equal-gaps-$screen")
    }

    /** Resizing the button narrower: its right edge snaps to the header's right edge. */
    private fun g4(screen: String) {
        val narrower = snapItems.map { if (it.id == "bt") it.copy(x = 25f, w = 190f) else it }
        snapBoard(narrower, selected = "bt")
        compose.runOnUiThread {
            val e = snapEditor!!
            e.showSnap("bt")
            e.snapView = e.snapView?.copy(guides = listOf(com.emilioeh.cudo.model.Guide(190f, -110f, 190f, 214f)))
        }
        shot("g4-resize-snap-$screen")
    }

    /** Header picked, long press on the purple note: the distances between the two. */
    private fun g5(screen: String) {
        snapBoard(snapItems, selected = "hd")
        compose.runOnUiThread { snapEditor!!.measureBetween("hd", "s2") }
        shot("g5-measure-$screen")
    }

    /** The magnet off: nothing snaps, the dots and red lines stay. */
    private fun g6(screen: String) {
        snapBoard(snapItems)
        compose.runOnUiThread { snapEditor!!.switchSnapping(false) }
        compose.mainClock.advanceTimeBy(200)
        shot("g6-magnet-off-$screen")
        compose.runOnUiThread { snapEditor!!.switchSnapping(true) }
    }

    private fun g7(screen: String) {
        snapBoard(snapItems)
        tap("Board menu")
        compose.onNodeWithText("Settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("JPG exports").performScrollTo()
        compose.waitForIdle()
        shot("g7-settings-grid-$screen")
    }

    // ---- three modes in one button: Cudo, Select and Pan

    private fun modes(screen: String) {
        snapBoard(snapItems)
        shot("m1-bar-cudo-$screen")
        tap("Mode: Cudo, tap to change")
        shot("m2-stack-open-$screen")
        tap("Pan: Move the board only")
        shot("m4-pan-$screen")
    }

    /** Select: a box drawn inside the frame, starting on the frame itself, picks the two notes. */
    private fun selectBox(screen: String) {
        snapBoard(snapItems)
        tap("Mode: Cudo, tap to change")
        tap("Select: Drag a box to pick")
        val e = snapEditor!!
        compose.onNodeWithContentDescription("Board").performTouchInput {
            down(androidx.compose.ui.geometry.Offset(e.screenX(-80f), e.screenY(-25f)))
            moveTo(androidx.compose.ui.geometry.Offset(e.screenX(0f), e.screenY(30f)))
            moveTo(androidx.compose.ui.geometry.Offset(e.screenX(195f), e.screenY(100f)))
        }
        shot("m3-select-box-$screen")
        compose.onNodeWithContentDescription("Board").performTouchInput { up() }
        compose.waitForIdle()
        shot("m3b-select-done-$screen")
    }

    // ---- the style rail: an icon per section, one small panel at a time, long press for all

    private fun rail(title: String) {
        compose.onNode(hasContentDescription(title) and androidx.compose.ui.test.hasParent(hasContentDescription("Style rail"))).performClick()
        compose.waitForIdle()
    }

    private fun railShape(screen: String) {
        board(selected = "p2")
        shot("s1-shape-rail-$screen")
        rail("Position")
        shot("s2-shape-position-$screen")
        rail("Fill")
        shot("s3-shape-fill-$screen")
        rail("Layout")
        shot("s4-shape-size-$screen")
    }

    private fun railSticky(screen: String) {
        board(selected = "s1")
        shot("s5-sticky-rail-$screen")
        rail("Typography")
        shot("s6-sticky-type-$screen")
    }

    private fun railPhoto(screen: String) {
        board(selected = "ph")
        shot("s7-photo-rail-$screen")
        rail("Photo")
        shot("s8-photo-tools-$screen")
    }

    private fun railFull(screen: String) {
        board(selected = "p2")
        compose.onNodeWithContentDescription("Style rail").performTouchInput { longClick() }
        compose.waitForIdle()
        shot("s9-long-press-full-$screen")
    }

    /** The cover screen: the small panel takes the rail's place, and its back arrow brings the rail back. */
    private fun railCover() {
        board(selected = "p2")
        shot("t1-shape-rail-cover")
        rail("Position")
        shot("t2-shape-position-cover")
        tap("Back to style rail")
        shot("t3-back-to-rail-cover")
        rail("Layout")
        shot("t4-shape-size-cover")
        tap("Back to style rail")
        rail("Fill")
        shot("t5-shape-fill-cover")
        tap("Back to style rail")
        // The small panel sliding out over the rail, then back, frame by frame.
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        fun frames(tag: String) {
            var at = 0L
            for (ms in listOf(16L, 80L, 140L, 200L, 260L, 340L, 500L)) {
                compose.mainClock.advanceTimeBy(ms - at)
                at = ms
                captureScreenRoboImage("$OUT/t7-$tag-${ms.toString().padStart(3, '0')}-cover.png")
            }
        }
        compose.onNode(hasContentDescription("Position") and androidx.compose.ui.test.hasParent(hasContentDescription("Style rail"))).performClick()
        frames("out")
        compose.onNodeWithContentDescription("Back to style rail").performClick()
        frames("back")
        compose.mainClock.autoAdvance = true
    }

    // ---- two layers only: every small panel from the rail holds its colors, font list and name itself

    private fun railTitles(): List<String> =
        compose.onAllNodes(androidx.compose.ui.test.hasParent(hasContentDescription("Style rail"))).fetchSemanticsNodes().mapNotNull {
            it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }?.firstOrNull()
        }

    /** Every small panel the item has, one after another. */
    private fun flatAll(id: String, screen: String) {
        board(selected = id)
        val cover = screen == "cover"
        for (title in railTitles()) {
            rail(title)
            // Nothing floats over the board: no pop-up windows at all.
            check(compose.onAllNodes(androidx.compose.ui.test.isPopup()).fetchSemanticsNodes().isEmpty()) { "$title opened a pop-up" }
            shot("u-$id-${title.lowercase()}-$screen")
            if (cover) tap("Back to style rail") else rail(title)
        }
    }

    /** The sticky's fill: any color's picker and the eyedropper open right in the panel. */
    private fun flatMore(screen: String) {
        board(selected = "s1")
        rail("Fill")
        compose.onNode(hasContentDescription("More", substring = true) and hasContentDescription("colors", substring = true)).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Shade").assertExists()
        shot("u-more-colors-$screen")
        compose.onNode(hasContentDescription("Close", substring = true) and hasContentDescription("colors", substring = true)).performScrollTo().performClick()
        tap("Pick a color from the board")
        shot("u-eyedropper-$screen")
        tap("Stop picking a color")
    }

    /** The text's font list opens right under the font row. */
    private fun flatFont(screen: String) {
        board(selected = "t")
        rail("Typography")
        compose.onNodeWithContentDescription("Font").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Built in, work without a connection").assertExists()
        shot("u-font-list-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun flatStickyCover() = flatAll("s1", "cover")
    @Config(qualifiers = REAL_INNER) @Test fun flatStickyInner() = flatAll("s1", "inner")
    @Config(qualifiers = REAL_COVER) @Test fun flatShapeCover() = flatAll("p2", "cover")
    @Config(qualifiers = REAL_INNER) @Test fun flatShapeInner() = flatAll("p2", "inner")
    @Config(qualifiers = REAL_COVER) @Test fun flatTextCover() = flatAll("t", "cover")
    @Config(qualifiers = REAL_INNER) @Test fun flatTextInner() = flatAll("t", "inner")
    @Config(qualifiers = REAL_COVER) @Test fun flatArrowCover() = flatAll("a1", "cover")
    @Config(qualifiers = REAL_INNER) @Test fun flatArrowInner() = flatAll("a1", "inner")
    @Config(qualifiers = REAL_COVER) @Test fun flatFrameCover() = flatAll("f2", "cover")
    @Config(qualifiers = REAL_INNER) @Test fun flatFrameInner() = flatAll("f2", "inner")
    @Config(qualifiers = REAL_COVER) @Test fun flatPhotoCover() = flatAll("ph", "cover")
    @Config(qualifiers = REAL_INNER) @Test fun flatPhotoInner() = flatAll("ph", "inner")
    @Config(qualifiers = REAL_COVER) @Test fun flatMoreCover() = flatMore("cover")
    @Config(qualifiers = REAL_INNER) @Test fun flatMoreInner() = flatMore("inner")
    @Config(qualifiers = REAL_COVER) @Test fun flatFontCover() = flatFont("cover")
    @Config(qualifiers = REAL_INNER) @Test fun flatFontInner() = flatFont("inner")

    // ---- the rail moving with the arc's feel: open, back, and (open screen) switch, frame by frame

    private fun railMotion(screen: String) {
        board(selected = "s1")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        fun frames(tag: String) {
            var at = 0L
            for (ms in listOf(16L, 40L, 80L, 120L, 160L, 200L, 240L, 300L, 360L, 440L, 560L, 800L, 1200L)) {
                compose.mainClock.advanceTimeBy(ms - at)
                at = ms
                captureScreenRoboImage("$OUT/w-$tag-${ms.toString().padStart(4, '0')}-$screen.png")
            }
            compose.mainClock.advanceTimeBy(1500)
        }
        fun railTap(title: String) =
            compose.onNode(hasContentDescription(title) and androidx.compose.ui.test.hasParent(hasContentDescription("Style rail"))).performClick()
        railTap("Fill")
        frames("open")
        if (screen == "inner") {
            railTap("Typography")
            frames("switch")
            compose.onNodeWithContentDescription("Close Typography").performClick()
        } else {
            compose.onNodeWithContentDescription("Back to style rail").performClick()
        }
        frames("back")
        compose.mainClock.autoAdvance = true
    }

    /** The rail coming on as an item is picked: its icons come in one after another. */
    private fun railEnter(screen: String) {
        com.emilioeh.cudo.ui.RailTesting.enter = true
        compose.mainClock.autoAdvance = false
        board(selected = "s1")
        var at = 0L
        for (ms in listOf(16L, 60L, 120L, 180L, 240L, 300L, 380L, 460L, 560L, 700L, 900L)) {
            compose.mainClock.advanceTimeBy(ms - at)
            at = ms
            captureScreenRoboImage("$OUT/w-enter-${ms.toString().padStart(4, '0')}-$screen.png")
        }
        compose.mainClock.autoAdvance = true
        com.emilioeh.cudo.ui.RailTesting.enter = false
    }

    @Config(qualifiers = REAL_COVER) @Test fun enterCover() = railEnter("cover")
    @Config(qualifiers = REAL_INNER) @Test fun enterInner() = railEnter("inner")
    @Config(qualifiers = REAL_COVER) @Test fun motionCover() = railMotion("cover")
    @Config(qualifiers = REAL_INNER) @Test fun motionInner() = railMotion("inner")

    @Config(qualifiers = REAL_COVER) @Test fun sr1Cover() = railCover()
    @Config(qualifiers = REAL_INNER) @Test fun sr1Inner() = railShape("inner")
    @Config(qualifiers = REAL_COVER) @Test fun sr5Cover() = railSticky("cover")
    @Config(qualifiers = REAL_INNER) @Test fun sr5Inner() = railSticky("inner")
    @Config(qualifiers = REAL_COVER) @Test fun sr7Cover() = railPhoto("cover")
    @Config(qualifiers = REAL_INNER) @Test fun sr7Inner() = railPhoto("inner")
    @Config(qualifiers = REAL_COVER) @Test fun sr9Cover() = railFull("cover")
    @Config(qualifiers = REAL_INNER) @Test fun sr9Inner() = railFull("inner")

    // ---- the palette arc: stacked-disc corner, purple-edged ring, thin band for the ring before

    private fun paletteArc(screen: String) {
        snapBoard(snapItems)
        shot("a1-closed-$screen")
        tap("Open menu")
        shot("a2-layer1-$screen")
        tap("Add items")
        shot("a3-layer2-add-$screen")
        tap("Shapes")
        shot("a4-layer3-shapes-$screen")
    }

    private fun paletteArcLeft(screen: String) {
        snapBoard(snapItems, arcLeft = true)
        tap("Open menu")
        shot("a5-left-layer1-$screen")
        tap("Add items")
        shot("a6-left-layer2-$screen")
    }

    /** The corner opening, a few frames apart. */
    private fun paletteMorph(screen: String) {
        snapBoard(snapItems)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Open menu").performClick()
        for ((k, ms) in listOf(0L, 50L, 50L, 50L, 120L).withIndex()) {
            compose.mainClock.advanceTimeBy(ms)
            captureScreenRoboImage("$OUT/a7-morph$k-$screen.png")
        }
        compose.mainClock.autoAdvance = true
    }

    /** The motion, frame by frame: opening, then going a ring deeper, then back. */
    private fun paletteMotion(screen: String) {
        snapBoard(snapItems)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        fun frames(tag: String, steps: List<Long>) {
            var at = 0L
            for (ms in steps) {
                compose.mainClock.advanceTimeBy(ms - at)
                at = ms
                captureScreenRoboImage("$OUT/m5-$tag-${ms.toString().padStart(4, '0')}-$screen.png")
            }
        }
        compose.onNodeWithContentDescription("Open menu").performClick()
        frames("1open", listOf(16L, 80L, 160L, 240L, 320L, 400L, 500L, 600L, 750L, 1000L))
        compose.onNodeWithContentDescription("Add items").performClick()
        frames("2deeper", listOf(16L, 100L, 200L, 300L, 400L, 500L, 600L, 700L, 850L, 1000L, 1150L, 1400L))
        compose.onNodeWithContentDescription("Back").performClick()
        frames("3back", listOf(16L, 100L, 200L, 300L, 400L, 550L, 700L, 850L, 1000L, 1200L, 1500L))
        compose.onNodeWithContentDescription("Close menu").performClick()
        frames("4close", listOf(16L, 80L, 160L, 240L, 320L, 400L, 500L, 650L, 900L))
        compose.mainClock.autoAdvance = true
    }

    /** Deeper rings: ring 2 to ring 3 and back, then picking a shape, which closes the menu. */
    private fun paletteMotionDeep(screen: String) {
        snapBoard(snapItems)
        tap("Open menu")
        tap("Add items")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        fun frames(tag: String, steps: List<Long>) {
            var at = 0L
            for (ms in steps) {
                compose.mainClock.advanceTimeBy(ms - at)
                at = ms
                captureScreenRoboImage("$OUT/m5-$tag-${ms.toString().padStart(4, '0')}-$screen.png")
            }
        }
        val steps = listOf(16L, 80L, 160L, 240L, 320L, 400L, 500L, 650L, 800L, 1000L, 1400L)
        compose.onNodeWithContentDescription("Shapes").performClick()
        frames("5deeper23", steps)
        compose.mainClock.advanceTimeBy(1500L)
        compose.onNodeWithContentDescription("Back").performClick()
        frames("6back32", steps)
        compose.mainClock.advanceTimeBy(1500L)
        compose.mainClock.autoAdvance = true
        tap("Shapes")
        captureScreenRoboImage("$OUT/m5-7pickclose-0000-$screen.png")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Circle").performClick()
        frames("7pickclose", listOf(16L, 80L, 160L, 240L, 320L, 400L, 480L, 560L, 650L, 750L, 900L, 1200L))
        compose.mainClock.autoAdvance = true
    }

    @Config(qualifiers = REAL_COVER) @Test fun mdCover() = paletteMotionDeep("cover")
    @Config(qualifiers = REAL_INNER) @Test fun mdInner() = paletteMotionDeep("inner")
    @Config(qualifiers = REAL_COVER) @Test fun moCover() = paletteMotion("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moInner() = paletteMotion("inner")
    @Config(qualifiers = REAL_COVER) @Test fun a1Cover() = paletteArc("cover")
    @Config(qualifiers = REAL_INNER) @Test fun a1Inner() = paletteArc("inner")
    @Config(qualifiers = REAL_COVER) @Test fun a5Cover() = paletteArcLeft("cover")
    @Config(qualifiers = REAL_INNER) @Test fun a5Inner() = paletteArcLeft("inner")
    @Config(qualifiers = REAL_COVER) @Test fun a7Cover() = paletteMorph("cover")

    @Config(qualifiers = REAL_COVER) @Test fun m1Cover() = modes("cover")
    @Config(qualifiers = REAL_INNER) @Test fun m1Inner() = modes("inner")
    @Config(qualifiers = REAL_COVER) @Test fun m3Cover() = selectBox("cover")
    @Config(qualifiers = REAL_INNER) @Test fun m3Inner() = selectBox("inner")

    @Config(qualifiers = REAL_COVER) @Test fun g1Cover() = g1("cover")
    @Config(qualifiers = REAL_INNER) @Test fun g1Inner() = g1("inner")
    @Config(qualifiers = REAL_COVER) @Test fun g2Cover() = g2("cover")
    @Config(qualifiers = REAL_INNER) @Test fun g2Inner() = g2("inner")
    @Config(qualifiers = REAL_COVER) @Test fun g3Cover() = g3("cover")
    @Config(qualifiers = REAL_INNER) @Test fun g3Inner() = g3("inner")
    @Config(qualifiers = REAL_COVER) @Test fun g4Cover() = g4("cover")
    @Config(qualifiers = REAL_INNER) @Test fun g4Inner() = g4("inner")
    @Config(qualifiers = REAL_COVER) @Test fun g5Cover() = g5("cover")
    @Config(qualifiers = REAL_INNER) @Test fun g5Inner() = g5("inner")
    @Config(qualifiers = REAL_COVER) @Test fun g6Cover() = g6("cover")
    @Config(qualifiers = REAL_INNER) @Test fun g6Inner() = g6("inner")
    @Config(qualifiers = REAL_COVER) @Test fun g7Cover() = g7("cover")
    @Config(qualifiers = REAL_INNER) @Test fun g7Inner() = g7("inner")

    @Config(qualifiers = REAL_COVER) @Test fun n1Cover() = round6("cover", 475f, 751f)
    @Config(qualifiers = REAL_INNER) @Test fun n1Inner() = round6("inner", 933f, 704f)
    @Config(qualifiers = REAL_COVER) @Test fun n8Cover() = frameSizes("cover")
    @Config(qualifiers = REAL_INNER) @Test fun n8Inner() = frameSizes("inner")

    // ---- Phase 5: settings

    private fun settings(screen: String) {
        board()
        tap("Board menu")
        shot("s0-menu-$screen")
        compose.onNodeWithText("Settings").performClick()
        compose.waitForIdle()
        shot("s1-settings-$screen")
        tap("Blue Sticky notes")
        compose.onNodeWithContentDescription("Photos on the board: Sharp").performScrollTo().performClick()
        compose.waitForIdle()
        shot("s2-settings-changed-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun s1Cover() = settings("cover")
    @Config(qualifiers = REAL_INNER) @Test fun s1Inner() = settings("inner")

    @Config(qualifiers = REAL_COVER) @Test fun v11Cover() = eyedropper("cover", 200f, 665f)
    @Config(qualifiers = REAL_INNER) @Test fun v11Inner() = eyedropper("inner", 300f, 640f)

    @Config(qualifiers = REAL_COVER) @Test fun v1Cover() = kinds("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v1Inner() = kinds("inner")
    @Config(qualifiers = REAL_COVER) @Test fun v2Cover() = shape("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v2Inner() = shape("inner")
    @Config(qualifiers = REAL_COVER) @Test fun v3Cover() = text("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v3Inner() = text("inner")
    @Config(qualifiers = REAL_COVER) @Test fun v4Cover() = photo("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v4Inner() = photo("inner")
    @Config(qualifiers = REAL_COVER) @Test fun v5Cover() = arrow("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v5Inner() = arrow("inner")
    @Config(qualifiers = REAL_COVER) @Test fun v6Cover() = frame("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v6Inner() = frame("inner")
    @Config(qualifiers = REAL_COVER) @Test fun v7Cover() = color("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v7Inner() = color("inner")
    @Config(qualifiers = REAL_COVER) @Test fun v8Cover() = font("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v8Inner() = font("inner")
    // The phone's keyboard is about 330dp tall on the cover screen and 300dp on the inner screen.
    @Config(qualifiers = REAL_COVER) @Test fun v9Cover() = keyboard("cover", 330)
    @Config(qualifiers = REAL_INNER) @Test fun v9Inner() = keyboard("inner", 300)
    @Config(qualifiers = REAL_COVER) @Test fun v10Cover() = scrolled("cover")
    @Config(qualifiers = REAL_INNER) @Test fun v10Inner() = scrolled("inner")

    // ---- frames and layers: the tree, the frame strip, clip, and their motion

    /** The review board with the two screens clipped, inside a "Play flow" area, and a photo spilling off Player. */
    private val framed: List<Item> by lazy {
        val area = Item("ar", ItemKind.Frame, -5f, 60f, 480f, 400f, title = "Play flow")
        val out = ArrayList<Item>()
        out += area
        for (it in items) {
            out += if (it.id == "f1" || it.id == "f2") it.copy(clip = true) else it
            if (it.id == "p2") out += Item("ph2", ItemKind.Photo, 175f, 120f, 110f, 80f, src = "land.jpg")
        }
        out
    }

    private fun frames(tag: String, screen: String, times: List<Long>) {
        var at = 0L
        for (ms in times) {
            compose.mainClock.advanceTimeBy(ms - at)
            at = ms
            captureScreenRoboImage("$OUT/fl-$tag-${ms.toString().padStart(4, '0')}-$screen.png")
        }
        compose.mainClock.advanceTimeBy(1200)
    }

    private fun layersFlow(screen: String) {
        board(list = framed)
        shot("fl-board-$screen")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Frames and layers").performClick()
        frames("open", screen, listOf(16L, 60L, 120L, 180L, 250L, 350L, 600L))
        compose.mainClock.autoAdvance = true
        shot("fl-tree-$screen")
        // Fold and unfold a frame.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Open Home").performClick()
        frames("unfold", screen, listOf(16L, 60L, 120L, 200L, 320L, 600L))
        compose.mainClock.autoAdvance = true
        // Find.
        compose.onNodeWithContentDescription("Find on board").performTextReplacement("tap")
        compose.mainClock.autoAdvance = false
        frames("find", screen, listOf(16L, 80L, 160L, 300L, 600L))
        compose.mainClock.autoAdvance = true
        compose.onNodeWithContentDescription("Clear find").performClick()
        compose.waitForIdle()
        // Pick a row: the board glides there (and on the cover screen the panel shrinks away).
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Note: Tap plays the song").performClick()
        frames("go", screen, listOf(16L, 80L, 160L, 240L, 360L, 500L, 800L))
        compose.mainClock.autoAdvance = true
        shot("fl-picked-$screen")
        if (screen == "inner") {
            // Hide from the picked row: the eye swaps and the row dims.
            compose.mainClock.autoAdvance = false
            compose.onNodeWithContentDescription("Hide").performClick()
            frames("hide", screen, listOf(16L, 40L, 80L, 150L, 300L))
            compose.mainClock.autoAdvance = true
            shot("fl-hidden-$screen")
            compose.onNodeWithContentDescription("Show").performClick()
            compose.waitForIdle()
            compose.mainClock.autoAdvance = false
            compose.onNodeWithContentDescription("Close frames and layers").performClick()
            frames("close", screen, listOf(16L, 50L, 100L, 150L, 200L, 250L, 400L))
            compose.mainClock.autoAdvance = true
        }
    }

    private fun stripFlow(screen: String) {
        board(list = framed)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Frame strip").performClick()
        frames("strip", screen, listOf(16L, 60L, 120L, 200L, 350L, 600L))
        compose.mainClock.autoAdvance = true
        shot("fl-strip-$screen")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Step into Play flow").performClick()
        frames("step", screen, listOf(16L, 45L, 90L, 150L, 240L, 350L, 600L))
        compose.mainClock.autoAdvance = true
        shot("fl-stepped-$screen")
    }

    private fun clipFlow(screen: String) {
        board(selected = "f2", list = framed)
        compose.onNode(hasContentDescription("Frame") and androidx.compose.ui.test.hasParent(hasContentDescription("Style rail"))).performClick()
        compose.waitForIdle()
        shot("fl-clip-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun layersCover() = layersFlow("cover")
    @Config(qualifiers = REAL_INNER) @Test fun layersInner() = layersFlow("inner")
    @Config(qualifiers = REAL_COVER) @Test fun stripCover() = stripFlow("cover")
    @Config(qualifiers = REAL_INNER) @Test fun stripInner() = stripFlow("inner")
    @Config(qualifiers = REAL_COVER) @Test fun clipCover() = clipFlow("cover")
    @Config(qualifiers = REAL_INNER) @Test fun clipInner() = clipFlow("inner")

    // ---- motion pass: the parts that still open the old way, open and shut, on the cover screen

    private fun menuLine(line: String) {
        tap("Board menu")
        compose.onNodeWithText(line).performClick()
        compose.waitForIdle()
    }

    private fun back() {
        compose.activity.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
    }

    @Config(qualifiers = REAL_COVER) @Test fun motionPassCover() {
        board()
        shot("mp-board-cover")
        tap("Board menu")
        shot("mp-burger-cover")
    }

    private fun still(name: String) { compose.mainClock.advanceTimeBy(700); captureScreenRoboImage("$OUT/$name.png") }

    private fun dialogShot(l: String, name: String) {
        board()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Board menu").performClick()
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithText(l).performClick()
        still(name)
    }

    @Config(qualifiers = REAL_COVER) @Test fun motionPassRenameCover() = dialogShot("Rename", "mp-rename-cover")
    @Config(qualifiers = REAL_COVER) @Test fun motionPassExportCover() = dialogShot("Export", "mp-export-cover")
    @Config(qualifiers = REAL_COVER) @Test fun motionPassSettingsCover() = dialogShot("Settings", "mp-settings-cover")

    @Config(qualifiers = REAL_COVER) @Test fun motionPassRingCover() {
        board()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Board").performTouchInput {
            longClick(androidx.compose.ui.geometry.Offset(400f * compose.activity.resources.displayMetrics.density, 200f * compose.activity.resources.displayMetrics.density))
        }
        still("mp-ring-cover")
    }

    @Config(qualifiers = REAL_COVER) @Test fun motionPassMessageCover() {
        board()
        menuLine("Duplicate board")
        compose.mainClock.advanceTimeBy(300)
        shot("mp-message-cover")
    }

    @Config(qualifiers = REAL_COVER) @Test fun motionPassFullPanelCover() {
        board(selected = "s1")
        shot("mp-picked-cover")
        compose.onNodeWithContentDescription("Style rail").performTouchInput { longClick() }
        compose.waitForIdle()
        shot("mp-full-panel-cover")
    }

    @Config(qualifiers = REAL_COVER) @Test fun motionPassBoardsCover() {
        compose.setContent {
            CudoTheme(dark = true) {
                com.emilioeh.cudo.ui.BoardsScreen(
                    listOf(
                        Board("a", "Vox Motif player", now, now, colorIndex = 0, camera = Camera(60f, 70f, 1f), items = items),
                        Board("b", "Kitchen ideas", now - 86_400_000L, now - 86_400_000L, colorIndex = 2),
                        Board("c", "Trip photos", now - 3 * 86_400_000L, now - 3 * 86_400_000L, colorIndex = 4),
                    ),
                    now, androidx.compose.material3.SnackbarHostState(), {}, {}, { _, _ -> }, {}, {},
                )
            }
        }
        bars(keyboard = 0)
        shot("mp-boards-cover")
    }

    @Config(qualifiers = REAL_COVER) @Test fun motionPassModeCover() {
        board()
        tap("Mode: Cudo, tap to change")
        shot("mp-mode-cover")
    }

    @Config(qualifiers = REAL_COVER) @Test fun motionPassPillCover() {
        board()
        tap("Hide map")
        shot("mp-pill-cover")
    }

    // ---- motion pass, built: picture sequences from the real app on both screens

    private fun mframes(tag: String, screen: String, times: List<Long>) {
        var at = 0L
        for (ms in times) {
            compose.mainClock.advanceTimeBy(ms - at)
            at = ms
            captureScreenRoboImage("$OUT/mo-$tag-${ms.toString().padStart(4, '0')}-$screen.png")
        }
        compose.mainClock.advanceTimeBy(1200)
    }

    private val openTimes = listOf(16L, 50L, 100L, 150L, 200L, 300L, 450L)

    private fun moMenu(screen: String) {
        board()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Board menu").performClick()
        mframes("menu", screen, openTimes)
        compose.onNodeWithText("Settings").performClick()
        mframes("settings", screen, listOf(16L, 50L, 100L, 150L, 220L, 300L, 450L))
    }

    private fun moMode(screen: String) {
        board()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Mode: Cudo, tap to change").performClick()
        mframes("mode", screen, openTimes)
        compose.onNodeWithContentDescription("Pan: Move the board only").performClick()
        mframes("mode-pick", screen, listOf(16L, 50L, 100L, 150L, 200L, 300L))
    }

    private fun moMap(screen: String) {
        board()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Hide map").performClick()
        mframes("fold", screen, openTimes)
        compose.onNodeWithContentDescription("Show map").performClick()
        mframes("unfold", screen, openTimes)
    }

    private fun moRing(screen: String) {
        board()
        compose.mainClock.autoAdvance = false
        val d = compose.activity.resources.displayMetrics.density
        compose.onNodeWithContentDescription("Board").performTouchInput {
            longClick(androidx.compose.ui.geometry.Offset(width * 0.88f, 160f * d))
        }
        mframes("ring", screen, listOf(0L, 30L, 60L, 100L, 150L, 220L, 350L))
    }

    private fun moWindow(screen: String) {
        board()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Board menu").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Rename").performClick()
        mframes("window", screen, listOf(16L, 50L, 100L, 150L, 250L, 400L))
    }

    private fun moMessage(screen: String) {
        board()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Board menu").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Duplicate board").performClick()
        mframes("message", screen, listOf(16L, 50L, 100L, 150L, 300L))
    }

    private fun moPanel(screen: String) {
        board(selected = "s1")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Style rail").performTouchInput { longClick() }
        mframes("panel", screen, openTimes)
    }

    private fun moOpenBoard(screen: String) {
        val dir = java.io.File(compose.activity.cacheDir, "mo-boards").apply { deleteRecursively() }
        val store = com.emilioeh.cudo.data.BoardStore(dir)
        val b = store.create()
        store.save(b.copy(name = "Vox Motif player", camera = Camera(60f, 70f, 1f), items = items))
        store.create()
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent { CudoTheme(dark = true) { com.emilioeh.cudo.ui.CudoApp(store) } }
        bars(keyboard = 0)
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Vox Motif player")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Vox Motif player").performClick()
        mframes("open-board", screen, listOf(16L, 50L, 100L, 150L, 220L, 300L, 450L))
        compose.onNodeWithContentDescription("Back to boards").performClick()
        mframes("close-board", screen, listOf(16L, 60L, 120L, 180L, 260L))
    }

    @Config(qualifiers = REAL_COVER) @Test fun moMenuCover() = moMenu("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moMenuInner() = moMenu("inner")
    @Config(qualifiers = REAL_COVER) @Test fun moModeCover() = moMode("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moModeInner() = moMode("inner")
    @Config(qualifiers = REAL_COVER) @Test fun moMapCover() = moMap("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moMapInner() = moMap("inner")
    @Config(qualifiers = REAL_COVER) @Test fun moRingCover() = moRing("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moRingInner() = moRing("inner")
    @Config(qualifiers = REAL_COVER) @Test fun moWindowCover() = moWindow("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moWindowInner() = moWindow("inner")
    @Config(qualifiers = REAL_COVER) @Test fun moMessageCover() = moMessage("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moMessageInner() = moMessage("inner")
    @Config(qualifiers = REAL_COVER) @Test fun moPanelCover() = moPanel("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moPanelInner() = moPanel("inner")
    @Config(qualifiers = REAL_COVER) @Test fun moOpenBoardCover() = moOpenBoard("cover")
    @Config(qualifiers = REAL_INNER) @Test fun moOpenBoardInner() = moOpenBoard("inner")

    // ---- bases for the drawings of round 8 (his eight changes on 0.1.77)

    private val withTriangle: List<Item> by lazy {
        items + Item("tr", ItemKind.Box, 380f, 120f, 150f, 130f, color = Palette.RED, shape = com.emilioeh.cudo.model.Shape.Triangle)
    }

    private fun base(screen: String, name: String, selected: String? = null, list: List<Item> = withTriangle, pencil: Boolean = false) {
        board(selected = selected, list = list)
        if (pencil) {
            tap("Open menu")
            tap("Draw with the pencil")
        }
        shot("dz-$name-$screen")
    }

    private fun settingsBase(screen: String) {
        board()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Board menu").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Settings").performClick()
        compose.mainClock.advanceTimeBy(800)
        captureScreenRoboImage("$OUT/dz-settings-$screen.png")
    }

    @Config(qualifiers = REAL_COVER) @Test fun dzBoardCover() = base("cover", "board")
    @Config(qualifiers = REAL_INNER) @Test fun dzBoardInner() = base("inner", "board")
    @Config(qualifiers = REAL_COVER) @Test fun dzTriCover() = base("cover", "tri", "tr")
    @Config(qualifiers = REAL_INNER) @Test fun dzTriInner() = base("inner", "tri", "tr")
    @Config(qualifiers = REAL_COVER) @Test fun dzStickyCover() = base("cover", "sticky", "s1")
    @Config(qualifiers = REAL_INNER) @Test fun dzStickyInner() = base("inner", "sticky", "s1")
    @Config(qualifiers = REAL_COVER) @Test fun dzFrameCover() = base("cover", "frame", "f2", framed)
    @Config(qualifiers = REAL_INNER) @Test fun dzFrameInner() = base("inner", "frame", "f2", framed)
    @Config(qualifiers = REAL_COVER) @Test fun dzPhotoCover() = base("cover", "photo", "ph")
    @Config(qualifiers = REAL_INNER) @Test fun dzPhotoInner() = base("inner", "photo", "ph")
    @Config(qualifiers = REAL_COVER) @Test fun dzPencilCover() = base("cover", "pencil", pencil = true)
    @Config(qualifiers = REAL_INNER) @Test fun dzPencilInner() = base("inner", "pencil", pencil = true)
    @Config(qualifiers = REAL_COVER) @Test fun dzSettingsCover() = settingsBase("cover")
    @Config(qualifiers = REAL_INNER) @Test fun dzSettingsInner() = settingsBase("inner")

    // ---- round 8 as built: renders to check against the drawings

    /** The board with a triangle where the blue note was, so it shows on both screens. */
    private val r8list: List<Item> by lazy {
        items.map { if (it.id == "p2") Item("tr", ItemKind.Box, 110f, 20f, 130f, 120f, color = Palette.RED, strokeWidth = 4f, shape = com.emilioeh.cudo.model.Shape.Triangle) else it }
            .map { if (it.isLine && it.toId == "p2") it.copy(toId = "tr") else it }
    }

    /** Drags on the board from one board point to another, slowly, as a finger would. */
    private fun boardDrag(ax: Float, ay: Float, bx: Float, by: Float, steps: Int = 20) {
        val d = compose.activity.resources.displayMetrics.density
        compose.onNodeWithContentDescription("Board").performTouchInput {
            fun at(x: Float, y: Float) = androidx.compose.ui.geometry.Offset((x - 60f) * d + width / 2f, (y - 70f) * d + height / 2f)
            down(at(ax, ay))
            for (k in 1..steps) {
                advanceEventTime(16L)
                moveTo(at(ax + (bx - ax) * k / steps, ay + (by - ay) * k / steps))
            }
            advanceEventTime(16L)
            up()
        }
        compose.waitForIdle()
    }

    private fun r8Draw(screen: String) {
        board()
        tap("Open menu")
        tap("Draw with the pencil")
        shot("r8-3-draw-rail-$screen")
        tap("Tool")
        shot("r8-3-draw-tool-$screen")
    }

    private fun r8Fill(screen: String) {
        board(selected = "f2", list = framed)
        tap("Fill")
        shot("r8-4-frame-fill-$screen")
        if (compose.onAllNodes(hasContentDescription("Light blue")).fetchSemanticsNodes().isNotEmpty()) {
            tap("Light blue")
            shot("r8-4-frame-fill-tint-$screen")
        }
    }

    /**
     * Where the corner dots are on screen, found by their color in a capture of the whole screen,
     * since the board may slide to keep the shape beside the panel.
     */
    private fun cornerDots(): List<androidx.compose.ui.geometry.Offset> {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        val file = "$OUT/tmp-corner-dots.png"
        captureScreenRoboImage(file)
        val bmp = android.graphics.BitmapFactory.decodeFile(java.io.File(file).absolutePath)
        val img = object { val width = bmp.width; val height = bmp.height }
        val px = IntArray(img.width * img.height)
        bmp.getPixels(px, 0, img.width, 0, 0, img.width, img.height)
        val hits = ArrayList<Pair<Int, Int>>()
        for (y in 0 until img.height) for (x in 0 until (img.width * 0.62f).toInt()) {
            val c = px[y * img.width + x]
            val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
            if (kotlin.math.abs(r - 0x5B) < 12 && kotlin.math.abs(g - 0x4B) < 12 && kotlin.math.abs(b - 0xFF) < 12) hits += x to y
        }
        val groups = ArrayList<MutableList<Pair<Int, Int>>>()
        for (h in hits) {
            val g = groups.firstOrNull { gr -> kotlin.math.abs(gr[0].first - h.first) < 40 && kotlin.math.abs(gr[0].second - h.second) < 40 }
            if (g != null) g += h else groups += mutableListOf(h)
        }
        return groups.filter { it.size > 30 }.map { g -> androidx.compose.ui.geometry.Offset(g.map { it.first }.average().toFloat(), g.map { it.second }.average().toFloat()) }
    }

    private fun r8Points(screen: String) {
        board(selected = "tr", list = r8list)
        tap("Points")
        shot("r8-5-points-on-$screen")
        // The top corner dragged over the bottom-left one: it catches at a right angle.
        val dots = cornerDots()
        val top = dots.minBy { it.y }
        val left = dots.minBy { it.x }
        val goal = androidx.compose.ui.geometry.Offset(left.x - 6f, top.y - 8f)
        compose.onRoot().performTouchInput {
            down(top)
            for (k in 1..20) {
                advanceEventTime(16L)
                moveTo(top + (goal - top) * (k / 20f))
            }
            advanceEventTime(16L)
            up()
        }
        shot("r8-5-points-moved-$screen")
        val right = cornerDots().maxBy { it.x }
        compose.onRoot().performTouchInput { click(right) }
        compose.waitForIdle()
        tap("Set this corner to 16")
        shot("r8-5-points-rounded-$screen")
    }

    private fun r8Connect(screen: String) {
        board(selected = "s1", list = r8list)
        shot("r8-6-connect-dots-$screen")
        boardDrag(29f, 170f, -120f, 150f)
        shot("r8-6-connect-joined-$screen")
    }

    private fun r8Press(screen: String, x: Float, y: Float) {
        board(list = r8list)
        val d = compose.activity.resources.displayMetrics.density
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Board").performTouchInput {
            longClick(androidx.compose.ui.geometry.Offset((x - 60f) * d + width / 2f, (y - 70f) * d + height / 2f))
        }
        for (t in listOf(16L, 80L, 160L, 240L, 400L)) {
            compose.mainClock.advanceTimeBy(if (t == 16L) 16L else t - listOf(16L, 80L, 160L, 240L, 400L)[listOf(16L, 80L, 160L, 240L, 400L).indexOf(t) - 1])
            captureScreenRoboImage("$OUT/r8-7-press-${t}ms-$screen.png")
        }
        compose.onNodeWithContentDescription("Shapes").performClick()
        compose.mainClock.advanceTimeBy(600)
        captureScreenRoboImage("$OUT/r8-7-press-shapes-$screen.png")
    }

    private fun r8Cut(screen: String) {
        val bmp = android.graphics.Bitmap.createBitmap(800, 560, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFF7EC0EE.toInt())
        p.color = 0xFFFFD43B.toInt(); c.drawCircle(620f, 150f, 70f, p)
        p.color = 0xFF3E8E4E.toInt()
        c.drawPath(android.graphics.Path().apply { moveTo(0f, 560f); lineTo(0f, 380f); quadTo(260f, 240f, 520f, 400f); quadTo(680f, 330f, 800f, 360f); lineTo(800f, 560f); close() }, p)
        val px = IntArray(800 * 560)
        bmp.getPixels(px, 0, 800, 0, 0, 800, 560)
        val mask = com.emilioeh.cudo.model.CutMask(800, 560, px)
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent { CudoTheme(dark = true) { com.emilioeh.cudo.ui.CutOutScreen(bmp, mask, saving = false, onClose = {}, onDone = {}) } }
        bars(keyboard = 0)
        shot("r8-8-cut-start-$screen")
        val photo = compose.onNodeWithContentDescription("Photo to cut out")
        // A spot on the photo, as shares of its width and height, in the area around it.
        fun androidx.compose.ui.test.TouchInjectionScope.on(u: Float, v: Float): androidx.compose.ui.geometry.Offset {
            val k = kotlin.math.min(width / 800f, height / 560f)
            return androidx.compose.ui.geometry.Offset((width - 800f * k) / 2f + u * 800f * k, (height - 560f * k) / 2f + v * 560f * k)
        }
        photo.performTouchInput { click(on(0.15f, 0.15f)) }
        shot("r8-8-cut-sky-gone-$screen")
        tap("Circle")
        photo.performTouchInput {
            val r = 0.12f
            down(on(0.775f + r, 0.268f))
            for (k in 1..36) {
                advanceEventTime(16L)
                val a = k * 10.0 * kotlin.math.PI / 180.0
                moveTo(on(0.775f + r * kotlin.math.cos(a).toFloat(), 0.268f + r * 1.43f * kotlin.math.sin(a).toFloat()))
            }
            up()
        }
        shot("r8-8-cut-sun-gone-$screen")
        tap("Brush")
        photo.performTouchInput {
            down(on(0.05f, 0.85f))
            for (k in 1..20) {
                advanceEventTime(16L)
                moveTo(on(0.05f + 0.015f * k, 0.85f + 0.04f * kotlin.math.sin(k / 3f)))
            }
            up()
        }
        shot("r8-8-cut-brushed-$screen")
        // Two fingers zoom in on the hill.
        photo.performTouchInput {
            val c = androidx.compose.ui.geometry.Offset(width * 0.3f, height * 0.7f)
            val a = androidx.compose.ui.geometry.Offset(40f, 0f)
            val b = androidx.compose.ui.geometry.Offset(160f, 0f)
            pinch(c - a, c - b, c + a, c + b, 400L)
        }
        shot("r8-8-cut-zoomed-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun r8BoardCover() { board(list = r8list); shot("r8-1-board-cover") }
    @Config(qualifiers = REAL_INNER) @Test fun r8BoardInner() { board(list = r8list); shot("r8-1-board-inner") }
    @Config(qualifiers = REAL_COVER) @Test fun r8SettingsCover() = settingsBase("cover")
    @Config(qualifiers = REAL_COVER) @Test fun r8DrawCover() = r8Draw("cover")
    @Config(qualifiers = REAL_INNER) @Test fun r8DrawInner() = r8Draw("inner")
    @Config(qualifiers = REAL_COVER) @Test fun r8FillCover() = r8Fill("cover")
    @Config(qualifiers = REAL_INNER) @Test fun r8FillInner() = r8Fill("inner")
    @Config(qualifiers = REAL_COVER) @Test fun r8PointsCover() = r8Points("cover")
    @Config(qualifiers = REAL_INNER) @Test fun r8PointsInner() = r8Points("inner")
    @Config(qualifiers = REAL_COVER) @Test fun r8ConnectCover() = r8Connect("cover")
    @Config(qualifiers = REAL_INNER) @Test fun r8ConnectInner() = r8Connect("inner")
    @Config(qualifiers = REAL_COVER) @Test fun r8PressCover() = r8Press("cover", 220f, -100f)
    @Config(qualifiers = REAL_INNER) @Test fun r8PressInner() = r8Press("inner", 300f, -60f)
    @Config(qualifiers = REAL_COVER) @Test fun r8CutCover() = r8Cut("cover")
    @Config(qualifiers = REAL_INNER) @Test fun r8CutInner() = r8Cut("inner")

    // ---- bases for drawing the color sliders

    private fun colorBase(screen: String) {
        board(selected = "p2")
        tap("Fill")
        shot("cs-fill-$screen")
        compose.onNodeWithContentDescription("Opacity slider")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(0.6f) }
        shot("cs-opacity-60-$screen")
        compose.onNodeWithContentDescription("Opacity slider")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(1f) }
        val sat = compose.onNodeWithContentDescription("Saturation number")
        sat.performClick()
        sat.performTextReplacement("40")
        sat.performImeAction()
        shot("cs-saturation-40-$screen")
        compose.onNodeWithContentDescription("Value slider")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(0.7f) }
        shot("cs-value-70-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun csCover() = colorBase("cover")
    @Config(qualifiers = REAL_INNER) @Test fun csInner() = colorBase("inner")

    // ---- bases for drawing the on-device helper

    private val pile: List<Item> by lazy {
        val notes = listOf(
            "Faster checkout", "Dark mode", "Offline maps", "Price too high", "Onboarding is long",
            "Widgets", "Share to friends", "Login fails", "Cheaper plan",
        )
        val spots = listOf(-120f to -110f, 30f to -130f, 170f to -90f, -90f to 30f, 70f to 10f, 200f to 60f, -140f to 170f, 10f to 160f, 160f to 200f)
        val colors = listOf(Palette.YELLOW, Palette.BLUE, Palette.YELLOW, Palette.RED, Palette.YELLOW, Palette.BLUE, Palette.PURPLE, Palette.RED, Palette.YELLOW)
        val stickies = notes.mapIndexed { k, t ->
            val (x, y) = spots[k]
            Item("n$k", ItemKind.Sticky, x, y, 110f, 110f, rotation = listOf(-3f, 2f, -1f, 3f, -2f, 1f, 2f, -3f, 1f)[k], color = colors[k], text = t, group = "pile")
        }
        listOf(
            Item("kick", ItemKind.Frame, 35f, 40f, 460f, 470f, title = "Kickoff brainstorm"),
            Item("t", ItemKind.Text, 35f, -250f, 360f, 40f, fontSize = 30f, bold = true, text = "App review"),
        ) + stickies
    }

    private val phone: List<Item> by lazy {
        listOf(
            Item("ph1", ItemKind.Frame, 60f, 60f, 260f, 520f, title = "Profile", clip = true),
            Item("av", ItemKind.Box, 60f, -110f, 90f, 90f, filled = true, color = Palette.PURPLE, shape = com.emilioeh.cudo.model.Shape.Circle),
            Item("tn", ItemKind.Text, 60f, -40f, 200f, 30f, fontSize = 22f, bold = true, text = "Name", group = "fill"),
            Item("tp", ItemKind.Text, 60f, -5f, 200f, 24f, fontSize = 16f, text = "Place", group = "fill"),
            Item("tb", ItemKind.Text, 60f, 70f, 220f, 90f, fontSize = 14f, text = "Bio goes here", group = "fill"),
            Item("bt", ItemKind.Box, 60f, 230f, 200f, 44f, filled = true, color = Palette.BLUE, text = ""),
        )
    }

    private fun aiBase(screen: String) {
        board(selected = "n0", list = pile)
        shot("ai-pile-$screen")
    }

    private fun aiFrame(screen: String) {
        board(selected = "kick", list = pile)
        shot("ai-frame-$screen")
        tap("Frame")
        shot("ai-frame-name-$screen")
    }

    private fun aiText(screen: String) {
        board(selected = "tn", list = phone)
        shot("ai-text-$screen")
    }

    private val collagePhotos = object : com.emilioeh.cudo.ui.PhotoSource {
        override val version = 0
        private fun make(kind: Int): androidx.compose.ui.graphics.ImageBitmap {
            val w = if (kind == 1) 560 else 800
            val h = if (kind == 1) 800 else 560
            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            when (kind) {
                0 -> { c.drawColor(0xFF7EC0EE.toInt()); p.color = 0xFF2F7D4E.toInt(); c.drawRect(0f, 380f, 800f, 560f, p); p.color = 0xFFFFD43B.toInt(); c.drawCircle(620f, 150f, 60f, p) }
                1 -> { c.drawColor(0xFFF2C6A0.toInt()); p.color = 0xFFD9534F.toInt(); c.drawRect(140f, 470f, 420f, 800f, p); p.color = 0xFF8D5A3B.toInt(); c.drawCircle(280f, 330f, 110f, p); p.color = 0xFF3B2A20.toInt(); c.drawArc(170f, 200f, 390f, 380f, 180f, 180f, true, p) }
                2 -> { c.drawColor(0xFFF6E3B4.toInt()); p.color = 0xFF3FA9D8.toInt(); c.drawRect(0f, 0f, 800f, 260f, p); p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 250f, 800f, 280f, p) }
                else -> { c.drawColor(0xFF2B2F45.toInt()); p.color = 0xFFFFC857.toInt(); for (k in 0 until 7) c.drawRect(60f + k * 100f, 560f - (120 + (k * 53) % 260), 130f + k * 100f, 560f, p) }
            }
            return bmp.asImageBitmap()
        }
        private val made = HashMap<String, androidx.compose.ui.graphics.ImageBitmap>()
        override fun bitmap(src: String, need: Int) = made.getOrPut(src) {
            make(when (src) { "land.jpg" -> 0; "kid.jpg" -> 1; "beach.jpg" -> 2; else -> 3 })
        }
    }

    private fun aiCollage(screen: String) {
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent {
            CudoTheme(dark = true) {
                val c = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.emilioeh.cudo.model.Collage.of(listOf("land.jpg", "kid.jpg", "beach.jpg", "city.jpg"))) }
                com.emilioeh.cudo.ui.CollageScreen(c.value, collagePhotos, { c.value = it }, {}, {}, onAdd = {}, onReplace = {}, working = false)
            }
        }
        bars(keyboard = 0)
        shot("ai-collage-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun aiEmptyCover() { board(selected = null, list = pile); shot("ai-empty-cover") }
    @Config(qualifiers = REAL_INNER) @Test fun aiEmptyInner() { board(selected = null, list = pile); shot("ai-empty-inner") }
    @Config(qualifiers = REAL_COVER) @Test fun aiPileCover() = aiBase("cover")
    @Config(qualifiers = REAL_INNER) @Test fun aiPileInner() = aiBase("inner")
    @Config(qualifiers = REAL_COVER) @Test fun aiFrameCover() = aiFrame("cover")
    @Config(qualifiers = REAL_INNER) @Test fun aiFrameInner() = aiFrame("inner")
    @Config(qualifiers = REAL_COVER) @Test fun aiTextCover() = aiText("cover")
    @Config(qualifiers = REAL_INNER) @Test fun aiTextInner() = aiText("inner")
    @Config(qualifiers = REAL_COVER) @Test fun aiCollageCover() = aiCollage("cover")
    @Config(qualifiers = REAL_INNER) @Test fun aiCollageInner() = aiCollage("inner")
    @Config(qualifiers = REAL_COVER) @Test fun aiSettingsCover() = settingsBase("cover")

    // ---- the on-device helper, with a stand-in model

    private object FakeEngine : com.emilioeh.cudo.helper.HelperEngine {
        override suspend fun ask(prompt: String, images: List<ByteArray>): String {
            val lines = prompt.lines().filter { Regex("^\\d+\\. ").containsMatchIn(it) }
            return when {
                prompt.startsWith("You sort sticky notes") -> {
                    val g = linkedMapOf("Features" to mutableListOf<Int>(), "Sign-in and checkout" to mutableListOf(), "Pricing" to mutableListOf())
                    lines.forEachIndexed { i, l ->
                        val t = l.lowercase()
                        val k = when {
                            "price" in t || "plan" in t -> "Pricing"
                            "login" in t || "checkout" in t || "onboarding" in t -> "Sign-in and checkout"
                            else -> "Features"
                        }
                        g.getValue(k) += i + 1
                    }
                    "{\"groups\":[" + g.entries.joinToString(",") { "{\"name\":\"${it.key}\",\"notes\":${it.value}}" } + "]}"
                }
                prompt.startsWith("Sum up") -> "{\"themes\":[\"People want dark mode, offline maps, widgets and sharing\",\"Sign-in and checkout feel slow\",\"The price feels high\"],\"decided\":[],\"next\":[\"Fix the login failures\",\"Shorten onboarding\",\"Try a cheaper plan\"]}"
                "Write 3 different names" in prompt || prompt.startsWith("Name a frame") -> "App feedback\nWish list\nUser pains"
                prompt.startsWith("Fill text boxes") -> "[" + lines.joinToString(",") { l ->
                    when {
                        "Name" in l -> "\"Maya Torres\""
                        "Place" in l -> "\"Lisbon, Portugal\""
                        else -> "\"Product designer who sketches on the train and collects old maps.\""
                    }
                } + "]"
                prompt.startsWith("Pick the best layout") -> "{\"layout\":\"FourBigTop\",\"order\":[1,2,3,4]}"
                else -> ""
            }
        }
    }

    /** Turns the helper's auto-naming on or off, so shots of other things keep their stock names. */
    private fun autoNames(on: Boolean) {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
        app.getSharedPreferences("cudo_prefs", Context.MODE_PRIVATE).edit().putBoolean("helper_auto_name", on).commit()
    }

    private fun withHelper(on: Boolean = true) {
        autoNames(false)
        com.emilioeh.cudo.helper.Helper.engineOverride = if (on) FakeEngine else null
        if (!on) com.emilioeh.cudo.helper.Helper.refresh(androidx.test.core.app.ApplicationProvider.getApplicationContext())
    }

    @org.junit.Before fun noAutoNames() = autoNames(false)

    @org.junit.After fun noHelper() {
        com.emilioeh.cudo.helper.Helper.hold = null
        com.emilioeh.cudo.helper.Helper.engineOverride = null
        com.emilioeh.cudo.helper.Helper.refresh(androidx.test.core.app.ApplicationProvider.getApplicationContext())
    }

    private fun hcard(screen: String) {
        withHelper()
        board(selected = "n0", list = pile)
        tap("Cudo helper")
        compose.onNodeWithContentDescription("Sort into groups").assertExists()
        shot("hp-card-$screen")
    }

    private fun hsort(screen: String) {
        withHelper()
        board(selected = "n0", list = pile)
        tap("Cudo helper")
        tap("Sort into groups")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Sorted 9 notes into 3 groups").fetchSemanticsNodes().isNotEmpty() }
        shot("hp-sorted-$screen")
    }

    private fun hsum(screen: String) {
        withHelper()
        board(selected = "kick", list = pile)
        tap("Cudo helper")
        tap("Sum up this frame")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Added a summary beside Kickoff brainstorm").fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.advanceTimeBy(1_000)
        shot("hp-summary-$screen")
    }

    private fun hfill(screen: String) {
        withHelper()
        board(selected = "tn", list = phone)
        tap("Cudo helper")
        compose.onNodeWithText("Fill with…").performClick()
        compose.waitForIdle()
        shot("hp-fillcard-$screen")
        compose.onNodeWithText("Fill 3 items").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Filled 3 text items").fetchSemanticsNodes().isNotEmpty() }
        shot("hp-filled-$screen")
    }

    private fun hnames(screen: String) {
        withHelper()
        board(selected = "kick", list = pile)
        tap("Cudo helper")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Name ideas").performClick()
        // The name box's blinking cursor keeps the test from ever settling, so time is stepped by hand.
        repeat(40) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(25)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        compose.mainClock.advanceTimeBy(400)
        captureScreenRoboImage("$OUT/hp-names-$screen.png")
    }

    private fun hnamesPhotos(screen: String, fail: Boolean) {
        autoNames(false)
        com.emilioeh.cudo.helper.Helper.engineOverride = if (fail) object : com.emilioeh.cudo.helper.HelperEngine {
            override suspend fun ask(prompt: String, images: List<ByteArray>): String = error("GPU vision failed")
        } else FakeEngine
        board(selected = "f5", list = photoFrame)
        tap("Cudo helper")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Name ideas").performClick()
        repeat(40) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(25)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        compose.mainClock.advanceTimeBy(400)
        captureScreenRoboImage("$OUT/hp-names-photos-${if (fail) "fail" else "ok"}-$screen.png")
        if (fail) compose.onNodeWithText("The helper couldn't run just now. Tap refresh to try again.").assertExists()
        else compose.onNodeWithContentDescription("Name idea: Wish list").assertExists()
    }

    private val photoFrame: List<Item> by lazy {
        listOf(
            Item("f5", ItemKind.Frame, 0f, 0f, 520f, 380f, title = "Frame 5"),
            Item("p1", ItemKind.Photo, -130f, 0f, 200f, 300f, src = "land.jpg"),
            Item("p2", ItemKind.Photo, 130f, 0f, 200f, 300f, src = "kid.jpg"),
            Item("d1", ItemKind.Draw, -100f, -40f, 120f, 140f),
        )
    }

    private val autoList: List<Item> by lazy {
        val h = com.emilioeh.cudo.model.NameBy.HELPER
        listOf(
            Item("fa", ItemKind.Frame, 0f, 0f, 520f, 380f, title = "Image import failure", nameBy = h),
            Item("pa1", ItemKind.Photo, -130f, 0f, 200f, 300f, src = "kid.jpg", title = "Undo button screen", nameBy = h),
            Item("pa2", ItemKind.Photo, 130f, 0f, 200f, 300f, src = "land.jpg", title = "Drop error screen", nameBy = h),
            Item("da", ItemKind.Draw, -100f, -40f, 120f, 140f),
            Item("fb", ItemKind.Frame, 640f, 0f, 520f, 380f, title = "User feature requests", nameBy = h),
            Item("sb1", ItemKind.Sticky, 530f, -80f, 140f, 140f, text = "Dark mode", color = Palette.BLUE),
            Item("sb2", ItemKind.Sticky, 700f, -80f, 140f, 140f, text = "Offline maps", color = Palette.YELLOW),
            Item("sb3", ItemKind.Sticky, 530f, 90f, 140f, 140f, text = "Widgets", color = Palette.BLUE),
            Item("fc", ItemKind.Frame, 0f, 560f, 300f, 300f, title = "Profile", nameBy = com.emilioeh.cudo.model.NameBy.YOU),
            Item("tc", ItemKind.Text, 0f, 560f, 200f, 30f, fontSize = 22f, text = "Name"),
            Item("pd", ItemKind.Photo, 640f, 560f, 300f, 220f, src = "beach.jpg", title = "Green hills and sun", nameBy = h),
        )
    }

    /** Steps the clock by hand: a blinking cursor keeps the test from ever settling. */
    private fun step(ms: Int) {
        repeat(ms / 100) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(20)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    /** Frames and layers with names the helper gave: a sparkle at the end of each, none on Profile; then renaming one. */
    private fun hauto(screen: String) {
        withHelper()
        board(list = autoList)
        compose.onNodeWithContentDescription("Frames and layers").performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1500)
        captureScreenRoboImage("$OUT/hp-auto-tree-$screen.png")
        // Five helper names: two frames and three photos. Profile was typed, so it has none.
        compose.onAllNodesWithContentDescription("Named by the helper").assertCountEquals(5)
        compose.onNodeWithText("Undo button screen").assertExists()
        compose.mainClock.autoAdvance = false
        compose.onAllNodesWithContentDescription("Named by the helper")[1].performClick()
        step(3000)
        captureScreenRoboImage("$OUT/hp-auto-rename-$screen.png")
        compose.onNodeWithContentDescription("Name idea: Wish list").assertExists()
        compose.onNodeWithContentDescription("Name idea: Wish list").performClick()
        step(1500)
        compose.onNodeWithText("Wish list").assertExists()
        // Your pick is your name: one sparkle fewer.
        compose.onAllNodesWithContentDescription("Named by the helper").assertCountEquals(4)
        captureScreenRoboImage("$OUT/hp-auto-picked-$screen.png")
    }

    /** The helper naming a stock frame and its photos on its own, a few seconds after the board goes still. */
    private fun hautoLive(screen: String) {
        com.emilioeh.cudo.helper.Helper.engineOverride = FakeEngine
        autoNames(true)
        board(list = photoFrame)
        compose.mainClock.autoAdvance = false
        step(4000)
        // Nothing yet: the board has been still for under 5 seconds.
        compose.onNodeWithText("App feedback").assertDoesNotExist()
        step(30_000)
        compose.onNodeWithContentDescription("Frames and layers").performClick()
        step(1500)
        captureScreenRoboImage("$OUT/hp-auto-live-$screen.png")
        // The frame and both photos are named, one at a time.
        compose.onAllNodesWithContentDescription("Named by the helper").assertCountEquals(3)
    }

    /** With auto-naming off, stock names stay. */
    private fun hautoOff() {
        com.emilioeh.cudo.helper.Helper.engineOverride = FakeEngine
        autoNames(false)
        board(list = photoFrame)
        compose.mainClock.autoAdvance = false
        step(20_000)
        compose.onNodeWithContentDescription("Frames and layers").performClick()
        step(1500)
        compose.onAllNodesWithContentDescription("Named by the helper").assertCountEquals(0)
        compose.onNodeWithText("Frame 5").assertExists()
    }

    /** Settings > Helper with the new switch: on and ready, or dimmed before the download. */
    private fun hautoSettings(screen: String, ready: Boolean) {
        com.emilioeh.cudo.helper.Helper.engineOverride = if (ready) FakeEngine else null
        com.emilioeh.cudo.helper.Helper.refresh(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        autoNames(true)
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent {
            CudoTheme(dark = true) {
                com.emilioeh.cudo.ui.SettingsScreen(com.emilioeh.cudo.data.AppSettings.from(compose.activity), onClose = {})
            }
        }
        bars(keyboard = 0)
        compose.onNodeWithText("Name frames and photos for me").performScrollTo()
        compose.waitForIdle()
        shot("hp-auto-settings-${if (ready) "ready" else "missing"}-$screen")
        compose.onNodeWithText(if (ready) "For ones still called Frame or Photo. Names you type stay." else "Starts once the helper is downloaded.").assertExists()
    }

    private fun hwrap(screen: String) {
        autoNames(false)
        com.emilioeh.cudo.helper.Helper.engineOverride = object : com.emilioeh.cudo.helper.HelperEngine {
            override suspend fun ask(prompt: String, images: List<ByteArray>): String =
                if ("Write 3 different names" in prompt || prompt.startsWith("Name a frame")) "Red doodle app layout\nHand drawn figure sketch\nMobile drawing interface" else "Two app screenshots with red marks."
        }
        board(selected = "f5", list = photoFrame)
        tap("Cudo helper")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Name ideas").performClick()
        repeat(40) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(25)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        compose.mainClock.advanceTimeBy(400)
        captureScreenRoboImage("$OUT/hp-wrap-$screen.png")
    }

    private fun hdownload(screen: String) {
        withHelper(false)
        board(selected = null, list = pile)
        compose.onNodeWithContentDescription("Set up Cudo helper").assertExists()
        shot("hp-setup-$screen")
        tap("Set up Cudo helper")
        compose.onNodeWithText("Download Cudo’s helper?").assertExists()
        shot("hp-download-$screen")
    }

    private fun hdownloading(screen: String) {
        com.emilioeh.cudo.helper.Helper.hold = com.emilioeh.cudo.helper.HelperState.Downloading(1_000_000_000L, 2_386_877_044L)
        board(selected = null, list = pile)
        compose.onNodeWithContentDescription("Cudo helper, downloading").assertExists()
        shot("hp-downloading-$screen")
    }

    private fun hpick(screen: String, picked: String?) {
        withHelper()
        board(selected = picked, list = pile + iconItem)
        shot("hp-ready-${picked ?: "none"}-$screen")
        tap("Cudo helper")
        compose.onNodeWithText("Pick one of these to start").assertExists()
        shot("hp-pick-${picked ?: "none"}-$screen")
    }

    private val iconItem = Item("ic", ItemKind.Icon, 30f, 330f, 64f, 64f, text = "\uE86C", glyph = "check_circle")

    private fun hcollage(screen: String) {
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        val infos = listOf(
            com.emilioeh.cudo.helper.PhotoInfo(800, 560, color = 0xFF6FA6C8),
            com.emilioeh.cudo.helper.PhotoInfo(560, 800, listOf(floatArrayOf(0.30f, 0.27f, 0.70f, 0.55f)), 0xFFD9A080),
            com.emilioeh.cudo.helper.PhotoInfo(800, 560, color = 0xFFD8D0A8),
            com.emilioeh.cudo.helper.PhotoInfo(800, 560, color = 0xFF505060),
        )
        val snack = androidx.compose.material3.SnackbarHostState()
        compose.setContent {
            CudoTheme(dark = true) {
                val c = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.emilioeh.cudo.model.Collage.of(listOf("land.jpg", "kid.jpg", "beach.jpg", "city.jpg"))) }
                androidx.compose.foundation.layout.Box {
                    com.emilioeh.cudo.ui.CollageScreen(
                        c.value, collagePhotos, { c.value = it }, {}, {}, onAdd = {}, onReplace = {}, working = false, snackbar = snack,
                        suggest = { col, _ ->
                            com.emilioeh.cudo.helper.CollageSuggest.apply(col, com.emilioeh.cudo.model.CollageLayout.FourBigTop, listOf(0, 1, 2, 3), infos, listOf(0xFFFFFFFF, 0xFFF3EEE6, 0xFFE6E8EB, 0xFF2B2F36, 0xFF000000, 0xFFF6D6DE, 0xFFD7E7F7)) to "Kept the face whole and matched the background"
                        },
                    )
                }
            }
        }
        bars(keyboard = 0)
        tap("Suggest a layout")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Kept the face whole and matched the background").fetchSemanticsNodes().isNotEmpty() }
        shot("hp-collage-$screen")
    }

    private fun hsettings(screen: String) {
        withHelper()
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent {
            CudoTheme(dark = true) {
                com.emilioeh.cudo.ui.SettingsScreen(com.emilioeh.cudo.data.AppSettings.from(compose.activity), onClose = {})
            }
        }
        bars(keyboard = 0)
        compose.onNodeWithText("Show the sparkle button").performScrollTo()
        compose.waitForIdle()
        shot("hp-settings-$screen")
    }

    @Config(qualifiers = REAL_COVER) @Test fun hpSettingsCover() = hsettings("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpSettingsInner() = hsettings("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpCardCover() = hcard("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpCardInner() = hcard("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpSortCover() = hsort("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpSortInner() = hsort("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpSumCover() = hsum("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpSumInner() = hsum("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpFillCover() = hfill("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpFillInner() = hfill("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpNamesCover() = hnames("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpNamesInner() = hnames("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpAutoCover() = hauto("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpAutoInner() = hauto("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpAutoLiveCover() = hautoLive("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpAutoLiveInner() = hautoLive("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpAutoOff() = hautoOff()
    @Config(qualifiers = REAL_COVER) @Test fun hpAutoSettingsReadyCover() = hautoSettings("cover", true)
    @Config(qualifiers = REAL_INNER) @Test fun hpAutoSettingsReadyInner() = hautoSettings("inner", true)
    @Config(qualifiers = REAL_COVER) @Test fun hpAutoSettingsMissingCover() = hautoSettings("cover", false)
    @Config(qualifiers = REAL_COVER) @Test fun hpWrapCover() = hwrap("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpWrapInner() = hwrap("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpNamesPhotosCover() = hnamesPhotos("cover", false)
    @Config(qualifiers = REAL_COVER) @Test fun hpNamesPhotosFailCover() = hnamesPhotos("cover", true)
    @Config(qualifiers = REAL_COVER) @Test fun hpDownloadingCover() = hdownloading("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpDownloadingInner() = hdownloading("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpPickNoneCover() = hpick("cover", null)
    @Config(qualifiers = REAL_INNER) @Test fun hpPickNoneInner() = hpick("inner", null)
    @Config(qualifiers = REAL_COVER) @Test fun hpPickIconCover() = hpick("cover", "ic")
    @Config(qualifiers = REAL_COVER) @Test fun hpDownloadCover() = hdownload("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpDownloadInner() = hdownload("inner")
    @Config(qualifiers = REAL_COVER) @Test fun hpCollageCover() = hcollage("cover")
    @Config(qualifiers = REAL_INNER) @Test fun hpCollageInner() = hcollage("inner")

    // ---- the new corner and sparkle moves, cropped at real size for side by side with the motion lab

    /** The screen around a node, [pad] dp past its bounds on the left and top, saved at real size. */
    private fun cropAt(file: String, box: android.graphics.Rect) {
        val tmp = java.io.File("build/tmp-motion/screen.png").apply { parentFile?.mkdirs() }
        captureScreenRoboImage(tmp.path)
        val all = android.graphics.BitmapFactory.decodeFile(tmp.path)
        val r = android.graphics.Rect(box).apply { intersect(0, 0, all.width, all.height) }
        val part = android.graphics.Bitmap.createBitmap(all, r.left, r.top, r.width(), r.height())
        java.io.FileOutputStream("$OUT/$file.png").use { part.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun boxOf(description: String, left: Float, top: Float, right: Float, bottom: Float): android.graphics.Rect {
        val b = compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot
        val d = compose.activity.resources.displayMetrics.density
        return android.graphics.Rect((b.left - left * d).toInt(), (b.top - top * d).toInt(), (b.right + right * d).toInt(), (b.bottom + bottom * d).toInt())
    }

    /** The corner mark: open, a ring deeper (crash and unspool), back, close, at the motion lab's frame times. */
    private fun cornerMoves(screen: String) {
        board()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        val box = boxOf("Open menu", 26f, 26f, 0f, 0f)
        compose.mainClock.autoAdvance = false
        fun frames(tag: String, steps: List<Long>) {
            // The first frame after the tap starts the move; lab times count from there.
            compose.mainClock.advanceTimeBy(16)
            // A capture can run a frame of its own, so each frame is timed from the start, not the last one.
            val start = compose.mainClock.currentTime
            for (ms in steps) {
                val wait = start + ms - compose.mainClock.currentTime
                if (wait > 0) compose.mainClock.advanceTimeBy(wait)
                cropAt("mv-$tag-${ms.toString().padStart(4, '0')}-$screen", box)
            }
            compose.mainClock.advanceTimeBy(1500)
        }
        compose.onNodeWithContentDescription("Open menu").performClick()
        frames("1open", listOf(0L, 70L, 100L, 140L, 170L, 200L, 240L, 270L, 300L, 340L, 400L, 470L))
        compose.onNodeWithContentDescription("Add items").performClick()
        frames("2deeper", listOf(15L, 55L, 85L, 115L, 155L, 185L, 215L, 255L, 285L, 315L, 355L, 385L, 415L, 455L, 485L, 515L, 555L, 585L, 615L, 655L, 685L, 715L, 755L, 855L))
        compose.onNodeWithContentDescription("Back").performClick()
        frames("3back", listOf(10L, 60L, 100L, 150L, 180L, 210L, 250L, 290L, 330L, 370L, 410L, 460L, 500L, 530L, 560L, 590L, 620L, 650L, 690L, 730L))
        compose.onNodeWithContentDescription("Close menu").performClick()
        frames("4close", listOf(0L, 50L, 120L, 180L, 230L, 270L, 300L, 330L, 370L, 400L, 420L, 480L))
        compose.mainClock.autoAdvance = true
    }

    /** The sparkle in the bottom bar: jumping while the helper works, then landing when it's done. */
    private fun sparkleMoves(screen: String) {
        withHelper()
        board()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        val box = boxOf("Cudo helper", 8f, 8f, 8f, 8f)
        compose.mainClock.autoAdvance = false
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        kotlinx.coroutines.MainScope().launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            com.emilioeh.cudo.helper.Helper.busy { gate.await() }
        }
        fun frames(tag: String, until: Long) {
            compose.mainClock.advanceTimeBy(16)
            val start = compose.mainClock.currentTime
            for (ms in 0L..until step 50L) {
                val wait = start + ms - compose.mainClock.currentTime
                if (wait > 0) compose.mainClock.advanceTimeBy(wait)
                cropAt("sp-$tag-${ms.toString().padStart(4, '0')}-$screen", box)
            }
        }
        // One whole jump and the start of the next, while it works.
        frames("1work", 1400L)
        gate.complete(Unit)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        // The jump it is in runs on to a landing, then it rests.
        frames("2done", 1500L)
        compose.mainClock.autoAdvance = true
    }

    @Config(qualifiers = REAL_COVER) @Test fun mvCornerCover() = cornerMoves("cover")
    @Config(qualifiers = REAL_INNER) @Test fun mvCornerInner() = cornerMoves("inner")
    @Config(qualifiers = REAL_COVER) @Test fun mvSparkleCover() = sparkleMoves("cover")
    @Config(qualifiers = REAL_INNER) @Test fun mvSparkleInner() = sparkleMoves("inner")

    // ---- the ten idle moves, each cued as the lab's buttons do, at the lab's frame times

    @org.junit.After fun noIdles() {
        com.emilioeh.cudo.ui.Idles.reset()
        com.emilioeh.cudo.ui.Idles.allowed = false
    }

    private fun idleTimes(dur: Float) = (0 until 20).map { (it * dur * 1.02f / 19f * 1000f).toLong() }

    /** Cues [name] on [who], waits for it to start, then crops it at the lab's 20 frame times. */
    private fun idleFrames(who: Int, name: String, dur: Float, box: android.graphics.Rect, screen: String) {
        com.emilioeh.cudo.ui.Idles.cue(who, name)
        var n = 0
        while (com.emilioeh.cudo.ui.Idles.owner != who && n++ < 600) compose.mainClock.advanceTimeBy(16)
        val start = compose.mainClock.currentTime
        for ((k, ms) in idleTimes(dur).withIndex()) {
            val wait = start + ms - compose.mainClock.currentTime
            if (wait > 0) compose.mainClock.advanceTimeBy(wait)
            cropAt("id-$name-${k.toString().padStart(2, '0')}-$screen", box)
        }
        // Let it finish and settle before the next.
        n = 0
        while (com.emilioeh.cudo.ui.Idles.owner == who && n++ < 300) compose.mainClock.advanceTimeBy(16)
        compose.mainClock.advanceTimeBy(400)
    }

    private fun cornerIdles(screen: String, level: Int) {
        com.emilioeh.cudo.ui.Idles.reset()
        com.emilioeh.cudo.ui.Idles.allowed = true
        // Nothing else idles meanwhile: the sparkle needs the helper, which isn't set up here.
        board()
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(600)
        val box = boxOf("Open menu", 26f, 26f, 0f, 0f)
        if (level >= 1) {
            compose.onNodeWithContentDescription("Open menu").performClick()
            compose.mainClock.advanceTimeBy(1500)
        }
        if (level >= 2) {
            compose.onNodeWithContentDescription("Add items").performClick()
            compose.mainClock.advanceTimeBy(1500)
        }
        // The test's taps count as touches, and the test clock doesn't run the phone's clock, so forget them.
        com.emilioeh.cudo.ui.Idles.reset()
        for (name in com.emilioeh.cudo.ui.CornerIdle.pool(level)) idleFrames(com.emilioeh.cudo.ui.Idles.CORNER, name, com.emilioeh.cudo.ui.CornerIdle.DURS.getValue(name), box, screen)
        compose.mainClock.autoAdvance = true
    }

    private fun sparkleIdles(screen: String) {
        com.emilioeh.cudo.ui.Idles.reset()
        com.emilioeh.cudo.ui.Idles.allowed = true
        withHelper()
        board()
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(600)
        val box = boxOf("Cudo helper", 8f, 8f, 8f, 8f)
        // Keep the corner still, so only the sparkle idles.
        com.emilioeh.cudo.ui.Idles.hold(com.emilioeh.cudo.ui.Idles.CORNER)
        for (name in com.emilioeh.cudo.ui.StarIdle.POOL) idleFrames(com.emilioeh.cudo.ui.Idles.SPARKLE, name, com.emilioeh.cudo.ui.StarIdle.DURS.getValue(name), box, screen)
        // The helper starting in the middle of a chase: the move melts into the jump, the small stars never cross.
        com.emilioeh.cudo.ui.Idles.cue(com.emilioeh.cudo.ui.Idles.SPARKLE, "chase")
        var n = 0
        while (com.emilioeh.cudo.ui.Idles.owner != com.emilioeh.cudo.ui.Idles.SPARKLE && n++ < 600) compose.mainClock.advanceTimeBy(16)
        compose.mainClock.advanceTimeBy((2.35f * 0.42f * 1000f).toLong())
        cropAt("it-chase-00-$screen", box)
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        kotlinx.coroutines.MainScope().launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            com.emilioeh.cudo.helper.Helper.busy { gate.await() }
        }
        val start = compose.mainClock.currentTime
        for (k in 1 until 20) {
            val ms = if (k < 12) k * 21L else 230L + (k - 11) * 50L
            val wait = start + ms - compose.mainClock.currentTime
            if (wait > 0) compose.mainClock.advanceTimeBy(wait)
            cropAt("it-chase-${k.toString().padStart(2, '0')}-$screen", box)
        }
        gate.complete(Unit)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(2000)
        compose.mainClock.autoAdvance = true
    }

    @Config(qualifiers = REAL_COVER) @Test fun idDotsCover() = cornerIdles("cover", 0)
    @Config(qualifiers = REAL_INNER) @Test fun idDotsInner() = cornerIdles("inner", 0)
    @Config(qualifiers = REAL_COVER) @Test fun idRingsCover() = cornerIdles("cover", 1)
    @Config(qualifiers = REAL_INNER) @Test fun idRingsInner() = cornerIdles("inner", 1)
    @Config(qualifiers = REAL_COVER) @Test fun idArrowCover() = cornerIdles("cover", 2)
    @Config(qualifiers = REAL_INNER) @Test fun idArrowInner() = cornerIdles("inner", 2)
    @Config(qualifiers = REAL_COVER) @Test fun idSparkleCover() = sparkleIdles("cover")
    @Config(qualifiers = REAL_INNER) @Test fun idSparkleInner() = sparkleIdles("inner")

    // ---- the picked L1 choice marked on the band while L2 (or L3) is open

    @org.junit.After fun pickLook() { com.emilioeh.cudo.ui.PickLook.fill = com.emilioeh.cudo.ui.PickLook.BRIGHT }

    private fun arcBox() = boxOf("Open menu", 236f, 236f, 0f, 0f)

    private fun pickStill(screen: String) {
        board()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        val box = arcBox()
        tap("Open menu")
        tap("Add items")
        for ((look, tag) in listOf(com.emilioeh.cudo.ui.PickLook.MOCK to "mock", com.emilioeh.cudo.ui.PickLook.BRIGHT to "bright")) {
            com.emilioeh.cudo.ui.PickLook.fill = look
            compose.mainClock.advanceTimeBy(1200)
            compose.waitForIdle()
            cropAt("l1-1-add-$tag-$screen", box)
        }
        tap("Pictures")
        compose.mainClock.advanceTimeBy(1500)
        cropAt("l1-2-pictures-$screen", box)
        tap("Back")
        tap("Shapes")
        compose.mainClock.advanceTimeBy(1500)
        cropAt("l1-3-shapes-$screen", box)
    }

    private fun pickMotion(screen: String) {
        board()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        val box = arcBox()
        tap("Open menu")
        compose.mainClock.advanceTimeBy(1500)
        compose.mainClock.autoAdvance = false
        fun frames(tag: String, steps: List<Long>) {
            compose.mainClock.advanceTimeBy(16)
            val start = compose.mainClock.currentTime
            for (ms in steps) {
                val wait = start + ms - compose.mainClock.currentTime
                if (wait > 0) compose.mainClock.advanceTimeBy(wait)
                cropAt("l1m-$tag-${ms.toString().padStart(4, '0')}-$screen", box)
            }
            compose.mainClock.advanceTimeBy(1500)
        }
        val steps = listOf(0L, 60L, 120L, 180L, 240L, 300L, 380L, 460L, 560L, 700L)
        compose.onNodeWithContentDescription("Add items").performClick()
        frames("1appear", steps)
        compose.onNodeWithContentDescription("Pictures").performClick()
        frames("2deeper", steps)
        // On the band, from Pictures to Shapes: the circle glides.
        compose.onNodeWithContentDescription("Shapes").performClick()
        frames("3glide", listOf(0L, 30L, 60L, 90L, 120L, 150L, 180L, 220L, 270L, 330L, 420L, 560L))
        compose.onNodeWithContentDescription("Back").performClick()
        frames("4back-to-l2", steps)
        compose.onNodeWithContentDescription("Back").performClick()
        frames("5leave", steps)
        compose.mainClock.autoAdvance = true
    }

    @Config(qualifiers = REAL_COVER) @Test fun l1PickCover() = pickStill("cover")
    @Config(qualifiers = REAL_INNER) @Test fun l1PickInner() = pickStill("inner")
    @Config(qualifiers = REAL_COVER) @Test fun l1MotionCover() = pickMotion("cover")
    @Config(qualifiers = REAL_INNER) @Test fun l1MotionInner() = pickMotion("inner")

    // ---- the logo opening, at the lab's times, cropped round the logo at real size

    private fun logoFrames(screen: String, kind: String) {
        val film = com.emilioeh.cudo.ui.LogoOpening.load(compose.activity, com.emilioeh.cudo.ui.LogoOpening.asset(kind))
        var t by androidx.compose.runtime.mutableFloatStateOf(0f)
        compose.setContent {
            androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
                with(com.emilioeh.cudo.ui.LogoOpening) { drawFrame(film, film.at(t), density) }
            }
        }
        compose.waitForIdle()
        val m = compose.activity.resources.displayMetrics
        val half = (110 * m.density).toInt()
        val box = android.graphics.Rect(m.widthPixels / 2 - half, m.heightPixels / 2 - half, m.widthPixels / 2 + half, m.heightPixels / 2 + half)
        val n = Math.round(film.end * 10)
        for (k in 0..n) {
            t = k / 10f
            compose.waitForIdle()
            cropAt("lg-$kind-${(k * 100).toString().padStart(4, '0')}-$screen", box)
        }
    }

    /** The opening over the app: it starts on the board color, then fades to the boards behind. */
    private fun logoOverApp(screen: String) {
        com.emilioeh.cudo.ui.LogoOpening.allowed = true
        val dir = java.io.File(compose.activity.cacheDir, "lg-boards").apply { deleteRecursively() }
        val store = com.emilioeh.cudo.data.BoardStore(dir)
        store.save(store.create().copy(name = "Vox Motif player", camera = Camera(60f, 70f, 1f), items = items))
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CudoTheme(dark = true) {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    com.emilioeh.cudo.ui.CudoApp(store)
                    var on by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>("quick") }
                    com.emilioeh.cudo.ui.LogoOpeningOverlay(on) { on = null }
                }
            }
        }
        val start = compose.mainClock.currentTime
        for (ms in listOf(0L, 16L, 400L, 900L, 1700L, 1900L, 2000L, 2100L, 2300L)) {
            val wait = start + ms - compose.mainClock.currentTime
            if (wait > 0) compose.mainClock.advanceTimeBy(wait)
            Thread.sleep(30)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            captureScreenRoboImage("$OUT/lgapp-${ms.toString().padStart(4, '0')}-$screen.png")
        }
        compose.mainClock.autoAdvance = true
        com.emilioeh.cudo.ui.LogoOpening.allowed = false
    }

    @Config(qualifiers = REAL_COVER) @Test fun lgFullCover() = logoFrames("cover", "full")
    @Config(qualifiers = REAL_INNER) @Test fun lgFullInner() = logoFrames("inner", "full")
    @Config(qualifiers = REAL_COVER) @Test fun lgQuickCover() = logoFrames("cover", "quick")
    @Config(qualifiers = REAL_INNER) @Test fun lgQuickInner() = logoFrames("inner", "quick")
    @Config(qualifiers = REAL_COVER) @Test fun lgAppCover() = logoOverApp("cover")
    @Config(qualifiers = REAL_INNER) @Test fun lgAppInner() = logoOverApp("inner")
}
