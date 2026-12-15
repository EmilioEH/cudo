package com.emilioeh.cudo

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.ui.BoardScreen
import com.emilioeh.cudo.ui.BoardsScreen
import com.emilioeh.cudo.ui.CudoTheme
import com.github.takahirom.roborazzi.captureRoboImage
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

    private fun list(items: List<Board>, dark: Boolean = false) = compose.setContent {
        CudoTheme(dark = dark) {
            BoardsScreen(items, now, SnackbarHostState(), {}, {}, { _, _ -> }, {}, {})
        }
    }

    private fun board(dark: Boolean = false) = compose.setContent {
        CudoTheme(dark = dark) {
            BoardScreen(boards[0].copy(camera = Camera(zoom = 1f)), {}, {}, {})
        }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("$OUT/$name.png")

    @Config(qualifiers = COVER) @Test fun boardsCover() { list(boards); shot("1-boards-cover") }
    @Config(qualifiers = INNER) @Test fun boardsInner() { list(boards); shot("2-boards-inner") }
    @Config(qualifiers = COVER) @Test fun boardsEmptyCover() { list(emptyList()); shot("3-boards-empty-cover") }
    @Config(qualifiers = COVER) @Test fun boardCover() { board(); shot("4-board-cover") }
    @Config(qualifiers = INNER) @Test fun boardInner() { board(); shot("5-board-inner") }
    @Config(qualifiers = COVER) @Test fun boardsCoverDark() { list(boards, dark = true); shot("6-boards-cover-dark") }
    @Config(qualifiers = INNER) @Test fun boardInnerDark() { board(dark = true); shot("7-board-inner-dark") }
}
