package com.emilioeh.cudo

import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.ui.BoardScreen
import com.emilioeh.cudo.ui.BoardsScreen
import com.emilioeh.cudo.ui.CudoTheme
import com.emilioeh.cudo.ui.PhotoSource
import com.emilioeh.cudo.ui.StitchScreen
import com.emilioeh.cudo.model.StitchPart
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.emilioeh.cudo.model.Crop
import com.emilioeh.cudo.model.Dash
import com.emilioeh.cudo.model.Route
import com.emilioeh.cudo.model.Shape
import com.emilioeh.cudo.ui.Exporter
import com.emilioeh.cudo.ui.ItemPainter
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val OUT = "build/outputs/roborazzi"

// Galaxy Z Fold 8 sizes, roughly: cover screen 1248 x 1972 px, inner screen 2448 x 1848 px.
private const val COVER = "w416dp-h657dp-xxhdpi"
private const val INNER = "w816dp-h616dp-xxhdpi"

/** Draws the main screens on both Fold screens so the look can be checked on the build server. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_765_800_000_000L
    private val boards = listOf(
        Board("a", "Vox Motif listening screen", now - 4 * 60_000, now - 4 * 60_000, colorIndex = 0),
        Board("b", "Kitchen remodel", now - 3 * 3_600_000, now - 3 * 3_600_000, colorIndex = 1),
        Board("c", "Timer widget ideas", now - 26 * 3_600_000, now - 26 * 3_600_000, colorIndex = 2),
        Board("d", "Trip photos", now - 9 * 86_400_000L, now - 9 * 86_400_000L, colorIndex = 3),
        Board("e", "Board 5", now - 20_000, now - 20_000, colorIndex = 4),
    )

    private val notes = listOf(
        Item("t", ItemKind.Text, 40f, -170f, 420f, 46f, fontSize = 36f, text = "Listening screen"),
        Item("shot", ItemKind.Box, -60f, 40f, 200f, 300f, filled = true, color = Palette.BLACK),
        Item("hl", ItemKind.Box, -60f, 120f, 220f, 70f, color = Palette.RED),
        Item("s1", ItemKind.Sticky, 170f, 0f, 160f, 160f, rotation = 2f, text = "Waveform feels too busy. Try one line?"),
        Item("s2", ItemKind.Sticky, 170f, 180f, 160f, 160f, color = Palette.BLUE, text = "Record button moves to the thumb zone"),
        Item("n", ItemKind.Text, -60f, 220f, 240f, 30f, fontSize = 20f, color = Palette.RED, text = "Too small to tap"),
    )

    private val styled = listOf(
        Item("t", ItemKind.Text, 40f, -170f, 420f, 50f, fontSize = 34f, text = "Checkout flow", font = 1, bold = true, textArgb = 0xFF0B6E4F),
        Item("frame", ItemKind.Box, -60f, 40f, 200f, 300f, fillArgb = 0xFFE8F1FF, strokeArgb = 0xFF1F4FA8, strokeWidth = 6f),
        Item("s1", ItemKind.Sticky, 170f, 0f, 160f, 160f, fillArgb = 0xFFFFD6E8, strokeArgb = 0xFFD6336C, strokeWidth = 4f,
            text = "Price should stay visible", font = 2, align = 0),
        Item("s2", ItemKind.Sticky, 170f, 180f, 160f, 160f, fillArgb = 0xFFFFFFFF, text = "Big tap target", autoFit = false,
            fontSize = 28f, bold = true, italic = true, underline = true, textArgb = 0xFF7C5CFF),
        Item("n", ItemKind.Text, -60f, 220f, 240f, 30f, fontSize = 22f, text = "Total sits here", font = 3, textArgb = 0xFFD6336C),
    )

    /** Pictures made up for the screenshots: a phone screenshot and a landscape photo. */
    private val fakePhotos = object : PhotoSource {
        override val version = 0
        private val made = HashMap<String, ImageBitmap>()
        override fun bitmap(src: String, need: Int): ImageBitmap? = made.getOrPut(src) {
            when {
                src == "screen.png" -> phoneScreen()
                src.startsWith("chat") -> chatScreen(src.filter { it.isDigit() }.toIntOrNull() ?: 1)
                else -> landscape()
            }
        }

        /** A chat screenshot: the same header and typing bar every time, different messages. */
        private fun chatScreen(n: Int): ImageBitmap {
            val bmp = android.graphics.Bitmap.createBitmap(540, 1170, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            c.drawColor(0xFFF4F6F8.toInt())
            p.color = 0xFF2F6FED.toInt(); c.drawRect(0f, 0f, 540f, 150f, p)
            p.color = 0xFFFFFFFF.toInt(); p.textSize = 40f; c.drawText("Team chat", 40f, 110f, p)
            p.textSize = 30f
            for (i in 0 until 7) {
                val mine = (i + n) % 2 == 0
                val top = 190f + i * 125f
                p.color = if (mine) 0xFF2F6FED.toInt() else 0xFFFFFFFF.toInt()
                val l = if (mine) 170f else 30f
                c.drawRoundRect(l, top, l + 340f, top + 95f, 30f, 30f, p)
                p.color = if (mine) 0xFFFFFFFF.toInt() else 0xFF1B1F24.toInt()
                c.drawText("Message ${(n - 1) * 7 + i + 1}", l + 30f, top + 58f, p)
            }
            p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 1060f, 540f, 1170f, p)
            p.color = 0xFFCED4DA.toInt(); c.drawRoundRect(30f, 1080f, 510f, 1150f, 35f, 35f, p)
            return bmp.asImageBitmap()
        }

        private fun phoneScreen(): ImageBitmap {
            val bmp = android.graphics.Bitmap.createBitmap(540, 1170, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            c.drawColor(0xFF101418.toInt())
            p.color = 0xFF1E2A33.toInt(); c.drawRect(0f, 0f, 540f, 90f, p)
            p.color = 0xFF7C5CFF.toInt(); c.drawCircle(270f, 420f, 150f, p)
            p.color = 0xFFFFFFFF.toInt(); p.textSize = 42f; c.drawText("Now playing", 150f, 690f, p)
            p.color = 0xFF8A99A6.toInt()
            for (i in 0 until 40) c.drawRect(70f + i * 10f, 780f - (i * 37 % 60), 76f + i * 10f, 800f + (i * 37 % 60), p)
            p.color = 0xFFF03E3E.toInt(); c.drawCircle(270f, 1010f, 60f, p)
            return bmp.asImageBitmap()
        }

        private fun landscape(): ImageBitmap {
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
            return bmp.asImageBitmap()
        }
    }

    private val photos = listOf(
        Item("screen", ItemKind.Photo, -90f, 20f, 180f, 390f, src = "screen.png"),
        Item("hl", ItemKind.Box, -90f, 140f, 170f, 60f, color = Palette.RED),
        Item("land", ItemKind.Photo, 160f, -60f, 240f, 168f, rotation = -3f, src = "land.jpg",
            strokeArgb = 0xFFFFFFFF, strokeWidth = 8f),
        Item("s1", ItemKind.Sticky, 170f, 130f, 150f, 150f, text = "Play button feels far from the thumb"),
        Item("t", ItemKind.Text, -90f, -205f, 260f, 34f, fontSize = 26f, bold = true, text = "Player, before"),
        Item("crop", ItemKind.Photo, 160f, 300f, 240f, 84f, src = "land.jpg", crop = Crop(0f, 0.3f, 1f, 0.65f)),
    )

    private val flow = com.emilioeh.cudo.model.routeLines(listOf(
        Item("f1", ItemKind.Frame, -90f, 40f, 170f, 340f, title = "Home"),
        Item("f2", ItemKind.Frame, 150f, 40f, 170f, 340f, title = "Player"),
        Item("p1", ItemKind.Box, -90f, -40f, 130f, 90f, filled = true, color = Palette.BLUE),
        Item("b1", ItemKind.Box, -90f, 140f, 120f, 44f, filled = true, color = Palette.BLACK),
        Item("p2", ItemKind.Box, 150f, -20f, 130f, 130f, filled = true, color = Palette.PURPLE),
        Item("s", ItemKind.Sticky, 150f, 260f, 120f, 90f, text = "Tap plays the song"),
        Item("a1", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "b1", toId = "p2"),
        Item("a2", ItemKind.Line, 0f, 0f, 0f, 0f, color = Palette.RED, fromId = "s", toId = "b1", strokeWidth = 4f),
        Item("t", ItemKind.Text, 30f, -235f, 300f, 34f, fontSize = 26f, bold = true, text = "Play flow"),
    ))

    private val routes = com.emilioeh.cudo.model.routeLines(listOf(
        Item("f1", ItemKind.Frame, -90f, 60f, 170f, 300f, title = "Sign in", titleSize = 26f, titleArgb = 0xFF1F4FA8),
        Item("f2", ItemKind.Frame, 150f, 60f, 170f, 300f, title = "Home", dash = Dash.Dashed, strokeArgb = 0xFF8A879A, strokeWidth = 2f),
        Item("b1", ItemKind.Box, -90f, 140f, 120f, 44f, filled = true, color = Palette.BLACK),
        Item("p2", ItemKind.Box, 150f, -10f, 130f, 110f, filled = true, color = Palette.PURPLE),
        Item("s", ItemKind.Sticky, 150f, 160f, 120f, 90f, text = "Tap opens home"),
        Item("e", ItemKind.Box, -90f, 0f, 120f, 44f, color = Palette.RED, dash = Dash.Dotted, strokeWidth = 4f),
        Item("a1", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "b1", toId = "p2", route = Route.Curved),
        Item("a2", ItemKind.Line, 0f, 0f, 0f, 0f, color = Palette.RED, fromId = "s", toId = "e", route = Route.Angled, dash = Dash.Dashed, strokeWidth = 3f),
        Item("t", ItemKind.Text, 30f, -235f, 300f, 34f, fontSize = 26f, bold = true, text = "Sign in flow"),
    ))

    private val shapes = listOf(
        Item("c", ItemKind.Box, -110f, -120f, 140f, 140f, shape = Shape.Circle, filled = true, color = Palette.BLUE),
        Item("d", ItemKind.Box, 110f, -120f, 150f, 150f, shape = Shape.Diamond, color = Palette.PURPLE, strokeWidth = 4f, corner = 18f),
        Item("r", ItemKind.Box, -110f, 90f, 170f, 80f, corner = 28f, filled = true, fillArgb = 0xFF2F9E44, strokeArgb = 0xFF2F9E44),
        Item("tri", ItemKind.Box, -110f, 250f, 120f, 110f, shape = Shape.Triangle, filled = true, color = Palette.YELLOW, corner = 16f),
        Item("o", ItemKind.Box, 110f, 90f, 160f, 100f, shape = Shape.Circle, color = Palette.RED, dash = Dash.Dashed, strokeWidth = 4f),
        Item("b", ItemKind.Box, 110f, 250f, 160f, 70f, color = Palette.BLACK),
        Item("l1", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "c", toId = "d"),
        Item("l2", ItemKind.Line, 0f, 0f, 0f, 0f, fromId = "d", toId = "o", route = Route.Curved),
    )

    private fun list(items: List<Board>, dark: Boolean = false) = compose.setContent {
        CudoTheme(dark = dark) {
            BoardsScreen(items, now, SnackbarHostState(), {}, {}, { _, _ -> }, {}, {})
        }
    }

    private fun board(dark: Boolean = false, items: List<Item> = emptyList(), selected: String? = null, picked: List<String> = emptyList()) =
        compose.setContent {
            CudoTheme(dark = dark) {
                BoardScreen(
                    boards[0].copy(camera = Camera(30f, 20f, 1f), items = items),
                    onSaveCamera = {},
                    onSaveItems = {},
                    onRename = {},
                    onBack = {},
                    startSelected = selected,
                    startPicked = picked,
                    photoSource = fakePhotos,
                )
            }
        }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("$OUT/$name.png")

    /** Taps the choice or button with this description and lets the screen settle. */
    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    /** Opens the corner menu with nothing picked. */
    private fun tools() = tap("Open menu")

    /** Makes sure the corner menu shows what's picked; it opens by itself when something is picked. */
    private fun actions() {
        compose.waitForIdle()
        if (compose.onAllNodesWithContentDescription("Open menu").fetchSemanticsNodes().isNotEmpty()) tap("Open menu")
    }

    /** Opens the right-hand panel for what's picked. */
    private fun panel() {
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Style rail").performTouchInput { longClick() }
        compose.waitForIdle()
        openAllSections()
    }

    /** Opens every folded section of the panel, so the checks below find their rows. */
    private fun openAllSections() {
        val folded = androidx.compose.ui.test.SemanticsMatcher("folded section") { node ->
            node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }
                ?.any { it.startsWith("Open ") && it.endsWith(" section") } == true
        }
        repeat(12) {
            val nodes = compose.onAllNodes(folded).fetchSemanticsNodes()
            if (nodes.isEmpty()) return
            compose.onAllNodes(folded)[0].performClick()
            compose.waitForIdle()
        }
    }

    /** Taps a choice in the panel, scrolling to it first. */
    private fun tapIn(description: String) {
        val node = compose.onNodeWithContentDescription(description)
        runCatching { node.performScrollTo() } // the panel's top row doesn't scroll
        node.performClick()
        compose.waitForIdle()
    }

    /** Checks a choice is in the panel, scrolling to it. */
    private fun inPanel(description: String) =
        compose.onNodeWithContentDescription(description).performScrollTo()

    /** Opens the board's menu and picks a line from it. */
    private fun boardMenu(line: String) {
        tap("Board menu")
        compose.onNodeWithText(line).performClick()
        compose.waitForIdle()
    }

    /** Checks the corner button names this ring. */
    private fun ring(name: String) {
        compose.onNode(
            androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, name),
        ).assertExists()
    }

    @Config(qualifiers = COVER) @Test fun boardsCover() {
        list(boards.mapIndexed { i, b -> if (i == 0) b.copy(items = notes) else b })
        shot("1-boards-cover")
    }
    @Config(qualifiers = INNER) @Test fun boardsInner() { list(boards); shot("2-boards-inner") }
    @Config(qualifiers = COVER) @Test fun boardsEmptyCover() { list(emptyList()); shot("3-boards-empty-cover") }
    @Config(qualifiers = COVER) @Test fun boardCover() { board(); shot("4-board-cover") }
    @Config(qualifiers = INNER) @Test fun boardInner() { board(); shot("5-board-inner") }
    @Config(qualifiers = COVER) @Test fun boardsCoverDark() { list(boards, dark = true); shot("6-boards-cover-dark") }
    @Config(qualifiers = INNER) @Test fun boardInnerDark() { board(dark = true); shot("7-board-inner-dark") }
    @Config(qualifiers = COVER) @Test fun notesCover() { board(items = notes); shot("8-notes-cover") }
    @Config(qualifiers = COVER) @Test fun notesSelectedCover() { board(items = notes, selected = "s1"); shot("9-sticky-selected-cover") }
    @Config(qualifiers = INNER) @Test fun notesSelectedInner() { board(items = notes, selected = "hl"); shot("10-box-selected-inner") }
    @Config(qualifiers = INNER) @Test fun notesInnerDark() { board(dark = true, items = notes); shot("11-notes-inner-dark") }
    @Config(qualifiers = INNER) @Test fun styledStickyInner() { board(items = styled, selected = "s1"); shot("12-styled-sticky-inner") }
    @Config(qualifiers = INNER) @Test fun styledTextInner() { board(items = styled, selected = "t"); shot("13-styled-text-inner") }
    @Config(qualifiers = COVER) @Test fun styleSheetCover() {
        board(items = styled, selected = "s2")
        actions()
        panel()
        shot("14-style-panel-cover")
        tapIn("Color")
        compose.mainClock.advanceTimeBy(500)
        captureScreenRoboImage("$OUT/14a-color-popup-cover.png")
        tap("Blue")
        tapIn("Color")
        compose.onNodeWithContentDescription("Blue").assertIsSelected()
    }
    @Config(qualifiers = COVER) @Test fun colorPickerCover() {
        board(items = styled, selected = "frame")
        actions()
        panel()
        tapIn("Fill")
        tap("More fill colors")
        compose.onNodeWithContentDescription("Back to the item").assertExists()
        shot("15-color-panel-cover")
    }
    @Config(qualifiers = INNER) @Test fun styledInnerDark() { board(dark = true, items = styled); shot("16-styled-inner-dark") }
    @Config(qualifiers = COVER) @Test fun photosCover() { board(items = photos, selected = "screen"); shot("17-photo-selected-cover") }
    @Config(qualifiers = COVER) @Test fun photoCropCover() {
        board(items = photos, selected = "crop")
        actions()
        panel()
        tapIn("Crop photo")
        shot("18-photo-crop-cover")
    }
    @Config(qualifiers = INNER) @Test fun photosInner() { board(items = photos, selected = "land"); shot("19-photo-selected-inner") }
    @Config(qualifiers = INNER) @Test fun photoCropInner() {
        board(items = photos, selected = "crop")
        actions()
        panel()
        tapIn("Crop photo")
        shot("20-photo-crop-inner")
    }
    @Config(qualifiers = COVER) @Test fun photoStyleCover() {
        board(items = photos, selected = "land")
        actions()
        panel()
        shot("21-photo-style-cover")
    }
    @Config(qualifiers = INNER) @Test fun photosInnerDark() { board(dark = true, items = photos); shot("22-photos-inner-dark") }
    @Config(qualifiers = COVER) @Test fun groupCover() { board(items = notes, picked = listOf("s1", "s2", "hl")); shot("23-group-cover") }
    @Config(qualifiers = COVER) @Test fun arrangeMenuCover() {
        board(items = notes, selected = "s1")
        actions()
        panel()
        inPanel("Bring forward").assertExists()
        shot("24-arrange-panel-cover")
    }
    @Config(qualifiers = COVER) @Test fun alignMenuCover() {
        board(items = notes, picked = listOf("s1", "s2", "hl"))
        actions()
        panel()
        compose.onNodeWithContentDescription("Group picked items").assertExists()
        inPanel("Space evenly across").assertExists()
        shot("25-align-panel-cover")
    }
    @Config(qualifiers = INNER) @Test fun groupInner() { board(items = notes, picked = listOf("s1", "s2")); shot("26-group-inner") }
    @Config(qualifiers = COVER) @Test fun selectMoreCover() {
        board(items = photos, selected = "screen")
        actions()
        tap("Select more")
        compose.onNodeWithContentDescription("Select more").assertIsSelected()
        shot("27-select-more-cover")
    }
    @Config(qualifiers = COVER) @Test fun pointerMenuCover() {
        board(items = notes)
        compose.waitForIdle()
        // A board opens in Cudo; the mode button by the map goes to Pan, where nothing can be picked.
        compose.onNodeWithContentDescription("Mode: Cudo, tap to change").assertExists()
        tap("Mode: Cudo, tap to change")
        tap("Pan: Move the board only")
        compose.onNodeWithContentDescription("Mode: Pan, tap to change").assertExists()
        shot("28-pan-mode-cover")
    }
    @Config(qualifiers = COVER) @Test fun flowCover() { board(items = flow); shot("29-flow-cover") }
    @Config(qualifiers = COVER) @Test fun arrowSelectedCover() { board(items = flow, selected = "a1"); shot("30-arrow-selected-cover") }
    @Config(qualifiers = COVER) @Test fun frameSelectedCover() { board(items = flow, selected = "f2"); shot("31-frame-selected-cover") }
    @Config(qualifiers = INNER) @Test fun flowInnerDark() { board(dark = true, items = flow, selected = "a2"); shot("32-flow-inner-dark") }
    @Config(qualifiers = COVER) @Test fun arrowToolMenuCover() {
        board(items = flow)
        compose.waitForIdle()
        tools()
        tap("Add items")
        tap("Shapes")
        tap("Line")
        compose.onNodeWithContentDescription("Open menu").assertExists()
        compose.onNodeWithContentDescription("Stop drawing").assertExists()
        compose.onNodeWithText("Drag from one item to another to connect them with a line").assertExists()
        shot("33-line-tool-cover")
    }

    @Config(qualifiers = COVER) @Test fun routesCover() { board(items = routes); shot("34-curved-angled-dashed-cover") }
    @Config(qualifiers = COVER) @Test fun frameNameStyledCover() { board(items = routes, selected = "f1"); shot("35-frame-name-styled-cover") }
    @Config(qualifiers = COVER) @Test fun deviceMenuCover() {
        board(items = routes)
        compose.waitForIdle()
        tools()
        tap("Add items")
        tap("Back")
        tap("Draw a frame")
        compose.onNodeWithText("Drag to draw a frame any size").assertExists()
        shot("36-device-picked-cover")
    }
    @Config(qualifiers = COVER) @Test fun exportDialogCover() {
        board(items = routes)
        compose.waitForIdle()
        boardMenu("Export")
        compose.onNodeWithText("Save to phone").assertExists()
        compose.onNodeWithText("Everything on the board.").assertExists()
        captureScreenRoboImage("$OUT/37-export-dialog-cover.png")
    }
    @Config(qualifiers = COVER) @Test fun lineStyleSheetCover() {
        board(items = routes, selected = "a2")
        compose.waitForIdle()
        actions()
        panel()
        inPanel("Dashed line").assertExists()
        tapIn("Curved")
        compose.onNodeWithContentDescription("Curved").assertIsSelected()
        shot("38-line-style-panel-cover")
    }
    @Config(qualifiers = COVER) @Test fun shapesCover() { board(items = shapes); shot("41-shapes-cover") }
    @Config(qualifiers = INNER) @Test fun shapesInnerDark() { board(dark = true, items = shapes, selected = "c"); shot("42-circle-selected-inner-dark") }
    @Config(qualifiers = COVER) @Test fun shapeMenuCover() {
        board(items = shapes)
        compose.waitForIdle()
        tools()
        tap("Add items")
        tap("Shapes")
        compose.onNodeWithContentDescription("Triangle").assertExists()
        compose.onAllNodesWithContentDescription("Rounded box").assertCountEquals(0)
        tap("Circle")
        compose.onNodeWithText("Drag to draw a circle, or tap for one").assertExists()
        shot("43-shape-picked-cover")
    }
    @Config(qualifiers = COVER) @Test fun changeShapeCover() {
        board(items = shapes, selected = "b")
        compose.waitForIdle()
        actions()
        panel()
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Change kind", substring = true)).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Diamond").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Change kind, now Diamond").assertExists()
        shot("44-box-changed-to-diamond-cover")
    }
    @Config(qualifiers = COVER) @Test fun roundCornersCover() {
        board(items = shapes, selected = "r")
        compose.waitForIdle()
        actions()
        panel()
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Corners", substring = true)).performScrollTo().assertExists()
        shot("45-corners-panel-cover")
    }
    @Config(qualifiers = COVER) @Test fun roundedPhotoAndNoteCover() {
        board(items = listOf(
            Item("ph", ItemKind.Photo, -60f, -80f, 240f, 320f, src = "land.jpg", corner = 28f),
            Item("nt", ItemKind.Sticky, 150f, 140f, 150f, 150f, text = "Round corners", corner = 24f),
        ), selected = "nt")
        compose.waitForIdle()
        shot("46-rounded-photo-and-note-cover")
        actions()
        panel()
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Corners", substring = true)).performScrollTo().assertExists()
    }
    @Config(qualifiers = COVER) @Test fun itemsAtTheEdgesCover() {
        // Each item reaches onto the screen only partly; all of them still have to show.
        board(items = listOf(
            Item("ph", ItemKind.Photo, -200f, 0f, 240f, 320f, src = "land.jpg"),
            Item("nt", ItemKind.Sticky, 250f, -150f, 180f, 180f, text = "Half off the edge", rotation = 12f),
            Item("fr", ItemKind.Frame, 30f, 520f, 300f, 300f, title = "Frame below"),
            Item("ln", ItemKind.Line, 30f, 100f, 1400f, 0f, rotation = 30f, endHead = true),
            Item("far", ItemKind.Sticky, 3000f, 3000f, 150f, 150f, text = "Far away"),
        ))
        compose.waitForIdle()
        shot("47-items-at-the-edges-cover")
    }
    private val stitchParts = listOf(
        StitchPart("chat1.png", 0f, 0.9f),
        StitchPart("chat2.png", 0.13f, 0.9f),
        StitchPart("chat3.png", 0.13f, 1f),
    )

    private fun stitchScreen(dark: Boolean = false, across: Boolean = false) = compose.setContent {
        CudoTheme(dark = dark) {
            var parts by remember { mutableStateOf(stitchParts) }
            var sideways by remember { mutableStateOf(across) }
            StitchScreen(
                parts, fakePhotos, { parts = it }, {}, {}, onAdd = {}, working = false,
                across = sideways,
                onAcross = { a -> sideways = a; parts = parts.map { it.untrimmed() } },
            )
        }
    }

    @Config(qualifiers = COVER) @Test fun stitchAcrossCover() {
        stitchScreen()
        compose.onNodeWithText("Side by side").performClick()
        compose.onNodeWithContentDescription("Trim right of screenshot 1").assertExists()
        compose.onNodeWithText("Drag the bars to trim the sides that repeat. Tap a screenshot to crop it.").assertExists()
        shot("54-stitch-across-cover")
    }
    @Config(qualifiers = COVER) @Test fun stitchAcrossPreviewCover() {
        stitchScreen(across = true)
        compose.onNodeWithText("Preview").performClick()
        shot("55-stitch-across-preview-cover")
    }
    @Config(qualifiers = COVER) @Test fun stitchTurnCover() {
        stitchScreen()
        compose.onNodeWithContentDescription("Turn screenshot 1").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Turn screenshot 1").assertExists()
        shot("58-stitch-turned-cover")
    }
    @Config(qualifiers = COVER) @Test fun stitchCropCover() {
        stitchScreen()
        compose.onNodeWithContentDescription("Crop screenshot 2").performScrollTo().performClick()
        compose.onNodeWithText("Reset").assertExists()
        compose.onNodeWithContentDescription("Crop box").performTouchInput {
            swipe(androidx.compose.ui.geometry.Offset(2f, 2f), androidx.compose.ui.geometry.Offset(width * 0.2f, height * 0.15f))
        }
        shot("59-stitch-crop-cover")
        // The crop's Done sits over the stitch screen's own.
        compose.onAllNodesWithText("Done")[1].performClick()
        compose.onNodeWithText("Reset").assertDoesNotExist()
        shot("60-stitch-after-crop-cover")
    }
    @Config(qualifiers = INNER) @Test fun stitchAcrossInner() {
        stitchScreen(across = true)
        shot("56-stitch-across-inner")
    }
    @Config(qualifiers = COVER) @Test fun exportStitchCover() {
        board(items = listOf(
            Item("st", ItemKind.Photo, 0f, 0f, 200f, 433f, src = "chat1.png", stitch = stitchParts),
        ), selected = "st")
        compose.waitForIdle()
        shot("57-stitch-selected-cover")
        actions()
        tap("Export")
        compose.onNodeWithText("Export stitch").assertExists()
        compose.onNodeWithText("The picture at full size, cut as it shows on the board.").assertExists()
    }

    @Config(qualifiers = COVER) @Test fun stitchCover() {
        stitchScreen()
        compose.onNodeWithContentDescription("Trim bottom of screenshot 1").assertExists()
        shot("48-stitch-cover")
    }
    @Config(qualifiers = INNER) @Test fun stitchInnerDark() { stitchScreen(dark = true); shot("49-stitch-inner-dark") }
    @Config(qualifiers = COVER) @Test fun stitchPreviewCover() {
        stitchScreen()
        compose.onNodeWithText("Preview").performClick()
        shot("50-stitch-preview-cover")
    }
    @Config(qualifiers = COVER) @Test fun stitchMoveAndRemoveCover() {
        stitchScreen()
        compose.onNodeWithContentDescription("Move screenshot 1 down").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Remove screenshot 1").performScrollTo().performClick()
        compose.onNodeWithText("Screenshot 1 of 2").assertExists()
        shot("51-stitch-changed-cover")
    }
    @Config(qualifiers = COVER) @Test fun stitchFromBoardCover() {
        val shots = listOf(
            Item("c1", ItemKind.Photo, -100f, 0f, 160f, 347f, src = "chat1.png"),
            Item("c2", ItemKind.Photo, 100f, 60f, 160f, 347f, src = "chat2.png"),
        )
        board(items = shots, picked = listOf("c1", "c2"))
        shot("52-two-photos-picked-cover")
        actions()
        panel()
        tapIn("Stitch picked photos")
        compose.onNodeWithText("Screenshot 1 of 2").assertExists()
        shot("53-stitch-from-board-cover")
    }
    @Config(qualifiers = COVER) @Test fun moreMenuCover() {
        board()
        tools()
        tap("Add items")
        tap("Pictures")
        compose.onNodeWithContentDescription("Stitch screenshots").assertExists()
        compose.onNodeWithContentDescription("Collage").assertExists()
        compose.onNodeWithContentDescription("Add a photo without its background").assertExists()
        shot("80-picture-ring-cover")
    }

    @Config(qualifiers = COVER) @Test fun frameExportPicture() {
        var painter: ItemPainter? = null
        compose.setContent {
            val m = rememberTextMeasurer()
            painter = androidx.compose.runtime.remember(m) { ItemPainter(m) }
        }
        compose.waitForIdle()
        val p = painter!!
        p.photos = fakePhotos
        val frame = routes.first { it.id == "f1" }
        val job = Exporter.frameJob(routes, frame)
        val image = Exporter.render(p, job).asAndroidBitmap()
        // A 170 by 300 frame comes out at 3 times size.
        org.junit.Assert.assertEquals(510, image.width)
        org.junit.Assert.assertEquals(900, image.height)
        java.io.File(OUT).mkdirs()
        java.io.File("$OUT/39-frame-export.png").outputStream().use {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        val board = Exporter.boardJob(routes, "Sign in flow")!!
        java.io.File("$OUT/40-board-export.png").outputStream().use {
            Exporter.render(p, board).asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private val playButton = listOf(
        Item("ring", ItemKind.Box, 60f, 60f, 200f, 200f, filled = true, color = Palette.RED, shape = Shape.Circle, group = "g"),
        Item("tri", ItemKind.Box, 75f, 60f, 90f, 110f, filled = true, color = Palette.BLACK, shape = Shape.Triangle, rotation = 90f, group = "g"),
        Item("note", ItemKind.Text, 60f, -110f, 360f, 46f, fontSize = 32f, text = "05:00", align = 1),
    )

    /** Center lines the text up in the middle of its box, not at its left edge. */
    @Config(qualifiers = COVER) @Test fun centeredTextCover() {
        board(items = playButton, selected = "note")
        shot("61-centered-text-cover")
    }

    /** Tapping one shape of a group picks the whole group, with corners to size it. */
    @Config(qualifiers = COVER) @Test fun groupedCover() {
        board(items = playButton, selected = "ring")
        actions()
        panel()
        compose.onNodeWithContentDescription("Ungroup picked items").assertExists()
        shot("62-grouped-cover")
    }

    /** Two loose shapes picked together offer Group. */
    @Config(qualifiers = COVER) @Test fun groupButtonCover() {
        board(items = playButton.map { it.copy(group = "") }, picked = listOf("ring", "tri"))
        actions()
        panel()
        tapIn("Group picked items")
        compose.onNodeWithContentDescription("Ungroup picked items").assertExists()
        shot("63-group-made-cover")
    }

    private val collageStart = com.emilioeh.cudo.model.Collage.of(listOf("land.jpg", "screen.png", "chat1.png", "land2.jpg"))

    private fun collageScreen(start: com.emilioeh.cudo.model.Collage = collageStart, dark: Boolean = false) = compose.setContent {
        CudoTheme(dark = dark) {
            var c by remember { mutableStateOf(start) }
            com.emilioeh.cudo.ui.CollageScreen(c, fakePhotos, { c = it }, {}, {}, onAdd = {}, onReplace = {}, working = false)
        }
    }

    /** Four photos open in a grid, with the layouts, shape, spacing and background to change. */
    @Config(qualifiers = COVER) @Test fun collageCover() {
        collageScreen()
        compose.onNodeWithContentDescription("Collage preview").assertExists()
        compose.onNodeWithText("Drag a photo to move it, pinch to zoom. Tap one to swap or replace it.").assertExists()
        shot("64-collage-cover")
    }

    /** Tapping a photo picks it; another layout, round corners and a dark background. */
    @Config(qualifiers = INNER) @Test fun collageInner() {
        collageScreen(collageStart.copy(layout = "FourBigTop", corner = 0.05f, gap = 0.03f, background = 0xFF2B2F36))
        compose.onNodeWithContentDescription("Collage preview").performTouchInput { click(androidx.compose.ui.geometry.Offset(width * 0.5f, height * 0.3f)) }
        compose.onNodeWithText("Earlier").assertExists()
        compose.onNodeWithText("Replace").assertExists()
        shot("65-collage-picked-inner")
    }

    /** A layout with more spaces than photos shows where to add one. */
    @Config(qualifiers = COVER) @Test fun collageEmptyCellCover() {
        collageScreen(collageStart.copy(layout = "SixTall", shape = com.emilioeh.cudo.model.CollageShape.Portrait))
        shot("66-collage-six-cover")
    }

    /** Picked photos offer Collage; a collage on the board offers Edit collage. */
    @Config(qualifiers = COVER) @Test fun collageOnBoardCover() {
        board(items = photos, picked = photos.filter { it.kind == ItemKind.Photo }.map { it.id })
        actions()
        panel()
        compose.onNodeWithContentDescription("Make a collage of picked photos").assertExists()
        shot("67-collage-button-cover")
    }
    @Config(qualifiers = COVER) @Test fun collageSelectedCover() {
        board(items = listOf(
            Item("co", ItemKind.Photo, 0f, 0f, 320f, 320f, src = "land.jpg", collage = collageStart),
        ), selected = "co")
        actions()
        panel()
        inPanel("Edit collage").assertExists()
        shot("68-collage-selected-cover")
        tap("Export")
        compose.onNodeWithText("Export collage").assertExists()
    }

    /** A board with frames exports as a PDF with a page for each frame, or as one page. */
    @Config(qualifiers = COVER) @Test fun exportPdfPagesCover() {
        board(items = routes)
        compose.waitForIdle()
        boardMenu("Export")
        compose.onNodeWithText("PDF").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Page per frame").assertExists()
        compose.onNodeWithText("Whole board").assertExists()
        compose.onNodeWithText("2 pages, one for each frame, top to bottom and left to right.").assertExists()
        captureScreenRoboImage("$OUT/69-export-pdf-pages-cover.png")
    }

    /** Two or more picked items offer Export, which shows just them. */
    @Config(qualifiers = COVER) @Test fun exportPickedCover() {
        board(items = routes, picked = listOf("b1", "p2"))
        compose.waitForIdle()
        actions()
        tap("Export")
        compose.onNodeWithText("Export picked items").assertExists()
        compose.onNodeWithText("Just the picked items, with nothing else around them.").assertExists()
        captureScreenRoboImage("$OUT/70-export-picked-cover.png")
    }

    /** The picture of two picked boxes keeps the arrow between them and nothing else. */
    @Config(qualifiers = COVER) @Test fun pickedExportPicture() {
        var painter: ItemPainter? = null
        compose.setContent {
            val m = rememberTextMeasurer()
            painter = androidx.compose.runtime.remember(m) { ItemPainter(m) }
        }
        compose.waitForIdle()
        val p = painter!!
        p.photos = fakePhotos
        val job = Exporter.pickedJob(routes, setOf("b1", "p2"))!!
        org.junit.Assert.assertEquals(setOf("b1", "p2", "a1"), job.items.map { it.id }.toSet())
        java.io.File(OUT).mkdirs()
        java.io.File("$OUT/71-picked-export.png").outputStream().use {
            Exporter.render(p, job).asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /** The boards list's menu backs up every board, or restores them from a backup. */
    @Config(qualifiers = COVER) @Test fun backupMenuCover() {
        list(boards)
        compose.onNodeWithContentDescription("Backup options").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Back up all boards").assertExists()
        compose.onNodeWithText("Restore from a backup").assertExists()
        captureScreenRoboImage("$OUT/72-backup-menu-cover.png")
    }

    /** A board canvas run straight from an editor, so a test can hold a drag partway. */
    private fun heldDrag(items: List<Item>, pick: String?, finger: (com.emilioeh.cudo.edit.BoardEditor) -> Pair<Float, Float>, by: Pair<Float, Float>, zoom: Float = 1f): com.emilioeh.cudo.edit.BoardEditor {
        val e = com.emilioeh.cudo.edit.BoardEditor(
            items,
            mutableStateOf(Camera(30f, 20f, zoom)),
            com.emilioeh.cudo.edit.TextHeight { it.text.lines().size * it.fontSize * 1.25f },
        ).apply { panMode = false }
        compose.setContent {
            CudoTheme {
                val p = com.emilioeh.cudo.ui.rememberItemPainter().also { it.photos = fakePhotos }
                com.emilioeh.cudo.ui.BoardCanvas(e, p, androidx.compose.ui.Modifier.fillMaxSize())
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            e.select(pick)
            val (x, y) = finger(e)
            e.dragStart(x, y)
            e.dragTo(x + by.first, y + by.second, by.first, by.second)
        }
        compose.waitForIdle()
        return e
    }

    /** Dragging a corner handle shows a magnifier above the finger with a cross on the corner. */
    @Config(qualifiers = COVER) @Test fun loupeHandleCover() {
        val e = heldDrag(routes, "p2", { it.handles()!!.corners[2] }, 30f to 24f)
        org.junit.Assert.assertNotNull(e.loupe)
        shot("73-loupe-handle-cover")
    }

    /** Near the top of the screen the magnifier moves beside the finger. */
    @Config(qualifiers = INNER) @Test fun loupeArrowEndInner() {
        val e = heldDrag(routes, "a1", { it.handles()!!.corners[1] }, 0f to -330f, zoom = 1.4f)
        org.junit.Assert.assertNotNull(e.loupe)
        shot("74-loupe-arrow-end-inner")
    }

    /** The full-screen crop shows the magnifier while a corner is dragged. */
    @Config(qualifiers = COVER) @Test fun loupeCropCover() {
        stitchScreen()
        compose.onNodeWithContentDescription("Crop screenshot 2").performScrollTo().performClick()
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithContentDescription("Crop box").performTouchInput {
            down(androidx.compose.ui.geometry.Offset(width - 2f, height - 2f))
            repeat(6) { moveBy(androidx.compose.ui.geometry.Offset(-12f, -20f)) }
        }
        compose.waitForIdle()
        shot("75-loupe-crop-cover")
    }

    /** Sizing a box close to square pulls it to a true square, and the label beside the magnifier says so. */
    @Config(qualifiers = COVER) @Test fun squareReadoutCover() {
        val e = heldDrag(listOf(Item("sq", ItemKind.Box, 30f, 20f, 120f, 110f, color = 3)), "sq", { it.handles()!!.corners[2] }, 0f to 20f)
        org.junit.Assert.assertEquals("120 × 120 · square", e.readout?.text)
        shot("76-square-readout-cover")
    }

    /** Turning shows the angle by the finger, landing on 45. */
    @Config(qualifiers = COVER) @Test fun turnReadoutCover() {
        val e = heldDrag(listOf(Item("tn", ItemKind.Box, 30f, 20f, 160f, 100f, color = 3)), "tn", { it.handles()!!.rotate!! }, 200f to 50f)
        org.junit.Assert.assertEquals("45°", e.readout?.text)
        shot("77-turn-readout-cover")
    }

    /** A tiny item keeps its handles apart, so each can still be taken. */
    @Config(qualifiers = COVER) @Test fun tinyHandlesCover() {
        board(items = listOf(
            Item("tiny", ItemKind.Box, 30f, 20f, 6f, 6f, color = 0, filled = true),
            Item("label", ItemKind.Text, 30f, 90f, 240f, 40f, text = "A 6 by 6 box"),
        ), selected = "tiny")
        compose.waitForIdle()
        shot("78-tiny-handles-cover")
    }

    /** Style has Make square, Lock proportions and the angle buttons. */
    @Config(qualifiers = COVER) @Test fun shapeAndAngleStyleCover() {
        board(items = shapes, selected = "r")
        compose.waitForIdle()
        actions()
        panel()
        inPanel("Lock proportions").assertExists()
        tapIn("Angle 0°")
        compose.onNodeWithContentDescription("Type angle").performTextReplacement("45")
        compose.onNodeWithContentDescription("Type angle").performImeAction()
        compose.waitForIdle()
        inPanel("Angle 45°").assertExists()
        shot("79-angle-panel-cover")
    }

    // The corner menu.

    /** The corner menu open on the cover screen: Add, Media, View and Board. */
    @Config(qualifiers = COVER) @Test fun arcMakeCover() {
        board(items = notes)
        tools()
        compose.onNodeWithContentDescription("Close menu").assertExists()
        shot("81-arc-make-cover")
        tap("Add items")
        compose.onNodeWithContentDescription("Back").assertExists()
        ring("Add")
        shot("82-arc-add-cover")
        tap("Back")
        compose.onNodeWithContentDescription("Add items").assertExists()
    }

    /** The bigger corner menu on the open screen, with the mini map and the board name. */
    @Config(qualifiers = INNER) @Test fun arcMakeInner() {
        board(items = flow)
        compose.onNodeWithContentDescription("Mini map. Tap to move the view there").assertExists()
        tools()
        shot("83-arc-make-inner")
        tap("Add items")
        shot("84-arc-add-inner")
    }

    /** With something picked, the corner button opens Style, Arrange, Duplicate, Delete and More. */
    @Config(qualifiers = COVER) @Test fun arcActCover() {
        board(items = notes, selected = "s1")
        actions()
        for (d in listOf("Select more", "Duplicate", "Export", "Lock", "Delete")) {
            compose.onNodeWithContentDescription(d).assertExists()
        }
        shot("85-arc-item-cover")
    }

    /** Duplicate picks the copy, and the corner menu shows what you can do with the copy. */
    @Config(qualifiers = COVER) @Test fun arcDuplicateShowsTheCopy() {
        board(items = notes, selected = "s1")
        actions()
        tap("Duplicate")
        compose.onNodeWithContentDescription("Delete").assertExists()
    }

    /** Picking something opens the corner menu by itself; tapping empty board folds it back. */
    @Config(qualifiers = COVER) @Test fun arcOpensOnPickCover() {
        board(items = notes, selected = "s1")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Duplicate").assertExists()
        compose.onNodeWithContentDescription("Close menu").assertExists()
        shot("99-arc-opens-on-pick-cover")
        compose.onNodeWithContentDescription("Board").performTouchInput {
            click(androidx.compose.ui.geometry.Offset(width * 0.85f, height * 0.1f))
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Duplicate").assertDoesNotExist()
        compose.onNodeWithContentDescription("Open menu").assertExists()
        shot("100-arc-folds-on-empty-tap-cover")
    }

    @Config(qualifiers = INNER) @Test fun arcOpensOnPickInner() {
        board(items = notes, selected = "s1")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Duplicate").assertExists()
        shot("101-arc-opens-on-pick-inner")
    }

    /** The menu can move to the bottom left. */
    @Config(qualifiers = COVER) @Test fun arcFlippedCover() {
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("cudo_prefs", android.content.Context.MODE_PRIVATE).edit().putBoolean("arc_left", true).commit()
        board(items = notes)
        tools()
        shot("87-arc-flipped-left-cover")
    }

    /** The tab on the left edge opens the frames list on the open screen; tapping one goes to it. */
    @Config(qualifiers = INNER) @Test fun layersPanelInner() {
        board(items = routes + flow.filter { it.kind == ItemKind.Frame }.map { it.copy(id = "x" + it.id, x = it.x + 900f) })
        tap("Frames and layers")
        compose.onNodeWithText("Frames and layers").assertExists()
        shot("88-frames-panel-inner")
        compose.waitForIdle()
        shot("89-layers-panel-inner")
    }

    /** On the cover screen the list slides in from the left too. */
    @Config(qualifiers = COVER) @Test fun layersSheetCover() {
        board(items = routes)
        tap("Frames and layers")
        compose.waitForIdle()
        shot("90-frames-panel-cover")
    }

    // ---- fonts and icons

    private val iconBoard = listOf(
        Item("i1", ItemKind.Icon, -120f, -60f, 96f, 96f, text = "\uE9B2", glyph = "home"),
        Item("i2", ItemKind.Icon, 0f, -60f, 96f, 96f, text = "\uEF7A", glyph = "search", textArgb = 0xFF3A8DFF),
        Item("i3", ItemKind.Icon, 120f, -60f, 96f, 96f, text = "\uE87E", glyph = "favorite", filled = true, textArgb = 0xFFF03E3E),
        Item("i4", ItemKind.Icon, 0f, 90f, 160f, 160f, text = "\uF09A", glyph = "star", filled = true, textArgb = 0xFFFFC107, rotation = 15f),
        Item("lbl", ItemKind.Text, 0f, 200f, 320f, 46f, fontSize = 28f, text = "Icons on a board", fontName = "Caveat", align = 1),
        Item("lbl2", ItemKind.Text, 0f, 250f, 320f, 40f, fontSize = 22f, text = "Built-in Merriweather", fontName = "Merriweather", align = 1),
    )

    @Config(qualifiers = COVER) @Test fun iconsOnBoardCover() {
        board(items = iconBoard)
        shot("91-icons-board-cover")
    }
    @Config(qualifiers = COVER) @Test fun iconStyleCover() {
        board(items = iconBoard, selected = "i2")
        actions()
        panel()
        tapIn("Filled icon")
        compose.onNodeWithContentDescription("Filled icon").assertIsSelected()
        shot("92-icon-panel-cover")
    }
    @Config(qualifiers = COVER) @Test fun iconPickerCover() {
        board()
        tools()
        tap("Add items")
        tap("Add an icon")
        compose.onNodeWithText("Common").assertExists()
        shot("93-icon-panel-cover")
        compose.onNodeWithContentDescription("Search icons").performTextInput("arrow forward")
        compose.waitForIdle()
        shot("94-icon-search-cover")
        compose.onAllNodesWithContentDescription("Icon: arrow forward").onFirst().performClick()
        compose.waitForIdle()
        // The icon lands on the board, picked, with its actions open.
        compose.onNodeWithContentDescription("Duplicate").assertExists()
        shot("95-icon-added-cover")
    }
    @Config(qualifiers = INNER) @Test fun fontPickerInner() {
        board(items = notes, selected = "t")
        actions()
        panel()
        tapIn("Font")
        compose.onNodeWithText("Built in, work without a connection").assertExists()
        shot("96-font-panel-inner")
        compose.onNodeWithContentDescription("Search fonts").performTextInput("mono")
        compose.waitForIdle()
        shot("97-font-search-inner")
        // A built-in font needs no download, so picking it changes the text at once.
        compose.onNodeWithContentDescription("JetBrains Mono").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("JetBrains Mono").assertIsSelected()
        shot("98-font-picked-inner")
    }

    /** A note low in the corner moves up out from under the menu when it's picked. */
    @Config(qualifiers = COVER) @Test fun arcMovesBoardCover() {
        board(items = listOf(
            Item("low", ItemKind.Sticky, 150f, 240f, 120f, 120f, text = "Under the menu"),
        ), selected = "low")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Duplicate").assertExists()
        shot("102-board-moves-for-arc-cover")
    }
}
