package com.emilioeh.cudo

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Shape
import com.emilioeh.cudo.ui.BoardScreen
import com.emilioeh.cudo.ui.CudoTheme
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val OUT = "build/outputs/roborazzi"
private const val COVER = "w475dp-h751dp-420dpi"
private const val INNER = "w933dp-h704dp-420dpi"

/** Arranging and picking by type, on the phone's two screens: taps go through the real buttons, and each step is a picture. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ArrangeShots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun quiet() {
        androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("cudo_prefs", Context.MODE_PRIVATE).edit().putBoolean("helper_auto_name", false).commit()
    }

    private fun note(id: String, x: Float, y: Float, rot: Float, color: Int, text: String) =
        Item(id, ItemKind.Sticky, x, y, 104f, 104f, rotation = rot, color = color, text = text)

    /** The mixed pile from the drawings: notes, photos, shapes, a title and a circle drawn on a photo. */
    private val mixed = listOf(
        note("s1", 60f, 70f, -6f, Palette.YELLOW, "Beach day"),
        Item("p1", ItemKind.Photo, 214f, 92f, 150f, 104f, rotation = 5f, src = "a"),
        note("s2", 356f, 62f, 7f, Palette.BLUE, "Book hotel"),
        Item("b1", ItemKind.Box, 84f, 208f, 112f, 74f, rotation = 4f, color = Palette.RED),
        note("s3", 250f, 214f, -9f, Palette.YELLOW, "Rent a car"),
        Item("p2", ItemKind.Photo, 392f, 208f, 96f, 150f, rotation = -7f, src = "b"),
        com.emilioeh.cudo.model.strokeItem("d1", (0..24).map { i -> (394f + 40f * kotlin.math.cos(i / 24f * 6.28f)) to (240f + 18f * kotlin.math.sin(i / 24f * 6.28f)) }, Palette.argb[Palette.RED], 4f),
        note("s4", 92f, 330f, 8f, Palette.RED, "Pack list"),
        Item("p3", ItemKind.Photo, 246f, 346f, 150f, 104f, rotation = -4f, src = "a"),
        note("s5", 400f, 368f, 5f, Palette.YELLOW, "Snacks"),
        Item("b2", ItemKind.Box, 84f, 448f, 88f, 88f, shape = Shape.Circle, color = Palette.PURPLE),
        Item("t1", ItemKind.Text, 292f, 452f, 176f, 34f, rotation = 3f, fontSize = 26f, bold = true, color = Palette.RED, text = "Summer trip"),
    )

    private fun step(id: String, x: Float, y: Float, color: Int, text: String) = listOf(
        Item(id, ItemKind.Box, x, y, 116f, 60f, filled = true, color = color, corner = 8f),
        Item("$id-t", ItemKind.Text, x, y, 100f, 22f, fontSize = 15f, bold = true, color = Palette.WHITE, align = 1, text = text),
    )

    private fun arrow(a: String, b: String) = Item("$a$b", ItemKind.Line, 0f, 0f, 0f, 0f, color = Palette.RED, fromId = a, toId = b)

    private val steps = step("a", 240f, 90f, Palette.BLUE, "Open app") + step("b", 80f, 220f, Palette.PURPLE, "Pick a song") +
        step("c", 390f, 200f, Palette.PURPLE, "Search") + step("d", 330f, 350f, Palette.BLACK, "Player") + step("e", 110f, 400f, Palette.BLACK, "Save it") +
        listOf(arrow("a", "b"), arrow("a", "c"), arrow("b", "d"), arrow("c", "d"), arrow("d", "e"))

    private val inFrame = listOf(Item("f", ItemKind.Frame, 240f, 270f, 432f, 440f, title = "Kickoff brainstorm")) + listOf(
        note("s1", 96f, 128f, -4f, Palette.YELLOW, "Faster checkout"), note("s2", 246f, 116f, 3f, Palette.BLUE, "Dark mode"), note("s3", 384f, 150f, -2f, Palette.YELLOW, "Offline maps"),
        note("s4", 118f, 262f, 5f, Palette.RED, "Price too high"), note("s5", 272f, 250f, -4f, Palette.YELLOW, "Onboarding is long"), note("s6", 390f, 290f, 2f, Palette.BLUE, "Widgets"),
        note("s7", 100f, 400f, 3f, Palette.PURPLE, "Share to friends"), note("s8", 250f, 390f, -5f, Palette.RED, "Login fails"), note("s9", 380f, 420f, 3f, Palette.YELLOW, "Cheaper plan"),
    )

    private val photos = object : com.emilioeh.cudo.ui.PhotoSource {
        override val version = 0
        private fun make(w: Int, h: Int, sky: Int, hill: Int) = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { bmp ->
            val c = android.graphics.Canvas(bmp)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            c.drawColor(sky)
            p.color = 0xFFFFD43B.toInt(); c.drawCircle(w * 0.75f, h * 0.27f, minOf(w, h) * 0.13f, p)
            p.color = hill
            c.drawPath(android.graphics.Path().apply { moveTo(0f, h * 0.7f); quadTo(w * 0.3f, h * 0.4f, w * 0.6f, h * 0.7f); quadTo(w * 0.8f, h * 0.55f, w.toFloat(), h * 0.62f); lineTo(w.toFloat(), h.toFloat()); lineTo(0f, h.toFloat()); close() }, p)
        }.asImageBitmap()
        private val a by lazy { make(750, 520, 0xFF8CCBEE.toInt(), 0xFF2F7D4F.toInt()) }
        private val b by lazy { make(480, 750, 0xFFFFB48A.toInt(), 0xFF2C6E9B.toInt()) }
        override fun bitmap(src: String, need: Int) = if (src == "b") b else a
    }

    private var now: List<Item> = emptyList()

    private fun board(list: List<Item>, pick: List<String>, dark: Boolean = true) {
        now = list
        compose.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent {
            CudoTheme(dark = dark) {
                BoardScreen(
                    Board("a", "Trip", 0L, 0L, colorIndex = 0, camera = Camera(240f, 260f, 0.85f), items = com.emilioeh.cudo.model.routeLines(list)),
                    onSaveCamera = {}, onSaveItems = { now = it }, onRename = {}, onBack = {},
                    startPicked = pick, photoSource = photos,
                )
            }
        }
        compose.runOnUiThread {
            val d = compose.activity.resources.displayMetrics.density
            ViewCompat.dispatchApplyWindowInsets(
                compose.activity.window.decorView,
                WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (40 * d).toInt(), 0, 0))
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (16 * d).toInt())).build(),
            )
        }
        compose.waitForIdle()
    }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    private fun arrange() {
        compose.onNode(hasContentDescription("Arrange") and hasParent(hasContentDescription("Style rail"))).performClick()
        compose.waitForIdle()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1200)
        compose.waitForIdle()
        captureScreenRoboImage("$OUT/$name.png")
    }

    private fun mixedPile(screen: String) {
        board(mixed, mixed.map { it.id })
        shot("x01-picked-$screen")
        arrange()
        shot("x02-panel-$screen")
        tap("Arrange, best fit")
        compose.onNodeWithContentDescription("Arrange by type").assertIsSelected()
        shot("x03-best-fit-$screen")
        tap("Arrange in a grid")
        shot("x04-grid-$screen")
        tap("More space")
        tap("Less across")
        shot("x05-grid-changed-$screen")
        compose.onNodeWithContentDescription("Align left").performScrollTo()
        shot("x06-panel-end-$screen")
        // One undo goes all the way back.
        tap("Undo")
        compose.onNodeWithContentDescription("Arrange in a grid").assertIsNotSelected()
        shot("x07-undone-$screen")
    }

    @Config(qualifiers = COVER) @Test fun mixedCover() = mixedPile("cover")
    @Config(qualifiers = INNER) @Test fun mixedInner() = mixedPile("inner")

    private fun types(screen: String) {
        board(mixed, mixed.map { it.id })
        tap("5 sticky notes")
        compose.onNodeWithContentDescription("5 sticky notes").assertIsSelected()
        compose.onNodeWithContentDescription("3 photos").assertIsNotSelected()
        shot("x11-only-notes-$screen")
        tap("3 photos")
        compose.onNodeWithContentDescription("3 photos").assertIsSelected()
        shot("x12-notes-and-photos-$screen")
        tap("5 sticky notes")
        arrange()
        tap("Arrange in a row")
        shot("x13-photos-in-a-row-$screen")
        tap("1 text")
        tap("3 photos")
        // One thing left: the panel is about its place again.
        compose.onNodeWithContentDescription("Arrange in a row").assertDoesNotExist()
        shot("x14-one-text-$screen")
    }

    @Config(qualifiers = COVER) @Test fun typesCover() = types("cover")
    @Config(qualifiers = INNER) @Test fun typesInner() = types("inner")

    private fun arrows(screen: String) {
        board(steps, steps.map { it.id })
        arrange()
        tap("Arrange, best fit")
        compose.onNodeWithContentDescription("Arrange along the arrows").assertIsSelected()
        shot("x21-arrows-$screen")
    }

    @Config(qualifiers = COVER) @Test fun arrowsCover() = arrows("cover")
    @Config(qualifiers = INNER) @Test fun arrowsInner() = arrows("inner")

    private fun framed(screen: String) {
        board(inFrame, inFrame.drop(1).map { it.id })
        arrange()
        tap("Arrange, best fit")
        shot("x31-in-frame-$screen")
    }

    @Config(qualifiers = COVER) @Test fun framedCover() = framed("cover")
    @Config(qualifiers = INNER) @Test fun framedInner() = framed("inner")

    @Config(qualifiers = INNER) @Test fun lightInner() {
        board(mixed, mixed.map { it.id }, dark = false)
        arrange()
        tap("Arrange, best fit")
        shot("x41-light-inner")
        tap("3 photos")
        shot("x42-light-types-inner")
    }

    /** The move itself, a moment at a time. */
    @Config(qualifiers = COVER) @Test fun moveCover() {
        board(mixed, mixed.map { it.id })
        arrange()
        shot("x50-move-000-cover")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Arrange in a grid").performClick()
        var at = 0L
        for (ms in listOf(16L, 48L, 112L, 176L, 240L, 320L, 432L, 640L, 1200L)) {
            compose.mainClock.advanceTimeBy(ms - at)
            at = ms
            captureScreenRoboImage("$OUT/x50-move-${ms.toString().padStart(4, '0')}-cover.png")
        }
        compose.mainClock.autoAdvance = true
    }
}
