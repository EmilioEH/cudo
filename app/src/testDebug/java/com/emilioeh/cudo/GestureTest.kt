package com.emilioeh.cudo

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.longClick
import com.emilioeh.cudo.model.Board
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.ui.BoardScreen
import com.emilioeh.cudo.ui.CudoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Board gestures: finger taps for undo, redo and fit, double tap for a sticky, long press for the add ring. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w475dp-h751dp-420dpi")
class GestureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var saved: List<Item> = emptyList()
    private var camera = Camera()

    private fun open() {
        val now = 1_765_800_000_000L
        val box = Item("b", ItemKind.Box, 0f, 0f, 120f, 80f)
        saved = listOf(box)
        compose.setContent {
            CudoTheme {
                BoardScreen(
                    Board("a", "Gestures", now, now, colorIndex = 0, camera = Camera(), items = listOf(box)),
                    onSaveCamera = { camera = it },
                    onSaveItems = { saved = it },
                    onRename = {},
                    onBack = {},
                    startSelected = "b",
                )
            }
        }
        // Something to undo: a copy of the box.
        compose.waitUntilAtLeastOneExists(hasContentDescription("Duplicate"), 5_000)
        compose.onNodeWithContentDescription("Duplicate").performClick()
        compose.waitUntil(5_000) { saved.size == 2 }
    }

    /** Fingers land together near the middle, stay put, and lift again. */
    private fun tap(fingers: Int, holdMs: Long = 60L) {
        val d = compose.activity.resources.displayMetrics.density
        val board = compose.onNodeWithContentDescription("Board")
        board.performTouchInput {
            val c = Offset(width * 0.5f, height * 0.62f)
            for (i in 0 until fingers) down(i, c + Offset((i * 40f - 40f) * d, 0f))
            advanceEventTime(holdMs)
            for (i in 0 until fingers) up(i)
        }
        compose.waitForIdle()
    }

    /**
     * The short message shows for a moment; the menu's springs can take longer than that to settle,
     * so look for it frame by frame instead of waiting for everything to stop.
     */
    private fun seen(text: String) {
        compose.mainClock.autoAdvance = false
        try {
            repeat(60) {
                if (compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()) return
                compose.mainClock.advanceTimeBy(32L)
            }
            throw AssertionError("Never showed \"$text\"")
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun twoFingersUndoAndThreeRedo() {
        open()
        tap(2)
        // Undo waits a moment, in case a second two-finger tap comes to fit the board.
        compose.mainClock.advanceTimeBy(400L)
        compose.waitUntil(5_000) { saved.size == 1 }
        seen("Undone")

        tap(3)
        compose.waitUntil(5_000) { saved.size == 2 }
        seen("Redone")

        // Nothing left to redo: it says so and changes nothing.
        tap(3)
        seen("Nothing to redo")
        assertEquals(2, saved.size)
    }

    @Test fun twoFingerDoubleTapFitsTheBoardAndUndoesNothing() {
        open()
        val d = compose.activity.resources.displayMetrics.density
        compose.onNodeWithContentDescription("Board").performTouchInput {
            val c = Offset(width * 0.5f, height * 0.62f)
            repeat(2) { n ->
                if (n == 1) advanceEventTime(100L)
                down(0, c - Offset(40f * d, 0f))
                down(1, c + Offset(40f * d, 0f))
                advanceEventTime(60L)
                up(0)
                up(1)
            }
        }
        // The zoom shown by the map changes from 100% once the board fits the screen.
        val zoomed = androidx.compose.ui.test.SemanticsMatcher("zoom past 100%") { node ->
            node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }
                ?.any { it.startsWith("Zoom ") && !it.startsWith("Zoom 100%") } == true
        }
        try {
            compose.waitUntilAtLeastOneExists(zoomed, 5_000)
        } catch (e: Throwable) {
            val zooms = compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("oom", substring = true)).fetchSemanticsNodes()
                .map { it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null } }
            val undone = compose.onAllNodes(hasText("Undone")).fetchSemanticsNodes().size
            throw AssertionError("No fit: $zooms, items ${saved.size}, Undone shown $undone", e)
        }
        compose.mainClock.advanceTimeBy(1_000L)
        compose.waitForIdle()
        assertEquals(2, saved.size)
    }

    @Test fun doubleTapOnEmptyBoardAddsASticky() {
        open()
        compose.onNodeWithContentDescription("Board").performTouchInput {
            doubleClick(Offset(width * 0.5f, height * 0.62f))
        }
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasTestTag("typing"), 5_000)
        compose.waitUntil(5_000) { saved.count { it.kind == ItemKind.Sticky } == 1 }
    }

    @Test fun longPressOnEmptyBoardOpensTheAddRingThere() {
        open()
        compose.onNodeWithContentDescription("Board").performTouchInput {
            longClick(Offset(width * 0.5f, height * 0.62f))
        }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Close the add ring"), 5_000)
        compose.onNodeWithContentDescription("Text").performClick()
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasTestTag("typing"), 5_000)
        compose.onNodeWithContentDescription("Close the add ring").assertDoesNotExist()
    }

    @Test fun fingersHeldTooLongAreNotATap() {
        open()
        tap(2, holdMs = 900L)
        compose.waitForIdle()
        assertEquals(2, saved.size)
    }

    @Test fun twoFingersThatMoveStillMoveTheBoard() {
        open()
        val d = compose.activity.resources.displayMetrics.density
        val board = compose.onNodeWithContentDescription("Board")
        board.performTouchInput {
            val c = Offset(width * 0.5f, height * 0.62f)
            down(0, c - Offset(40f * d, 0f))
            down(1, c + Offset(40f * d, 0f))
            for (step in 1..10) {
                advanceEventTime(16L)
                moveTo(0, c - Offset((40f + step * 8f) * d, 0f))
                moveTo(1, c + Offset((40f + step * 8f) * d, 0f))
            }
            up(0)
            up(1)
        }
        compose.waitForIdle()
        compose.waitUntil(5_000) { camera.zoom > 1.2f }
        assertEquals(2, saved.size)
        assertNotEquals(1f, camera.zoom)
    }
}
