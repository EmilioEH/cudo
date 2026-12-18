package com.emilioeh.cudo

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performClick
import com.emilioeh.cudo.data.BoardStore
import com.emilioeh.cudo.ui.CudoApp
import com.emilioeh.cudo.ui.CudoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Walks through the app the way you would on the phone, with real files. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w416dp-h657dp-xxhdpi")
class AppFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val tmp = TemporaryFolder()

    @Test fun makeABoardGoBackAndFindItInTheList() {
        val store = BoardStore(File(tmp.root, "boards"))
        compose.setContent { CudoTheme { CudoApp(store) } }

        compose.waitUntilAtLeastOneExists(hasText("No boards yet"), 5_000)
        try {
            compose.onNodeWithTag("new-board").performClick()
        } catch (e: AssertionError) {
            throw AssertionError("Tapping New board failed: ${e.message}\n" + compose.onRoot().printToString(), e)
        }

        // The new board opens straight away.
        compose.waitUntilAtLeastOneExists(hasContentDescription("Back to boards"), 5_000)
        // The cover screen keeps the board's name off the top bar to leave room.
        compose.onNodeWithContentDescription("Open tools").assertExistsCompat()
        compose.onNodeWithContentDescription("Back to boards").performClick()

        compose.waitUntilAtLeastOneExists(hasText("1 board"), 5_000)
        assertEquals(listOf("Board 1"), store.list().map { it.name })
    }

    @Test fun addAStickyTypeAndItIsSaved() {
        val store = BoardStore(File(tmp.root, "boards"))
        store.create()
        compose.setContent { CudoTheme { CudoApp(store) } }
        compose.waitUntilAtLeastOneExists(hasText("Board 1"), 5_000)
        compose.onNodeWithText("Board 1").performClick()

        // Notes are in the corner menu: + opens it, then Add, then Note.
        compose.waitUntilAtLeastOneExists(hasContentDescription("Open tools"), 5_000)
        compose.onNodeWithContentDescription("Open tools").performClick()
        compose.onNodeWithContentDescription("Add items").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Sticky note"), 5_000)
        compose.onNodeWithContentDescription("Sticky note").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("typing"), 5_000)
        compose.onNodeWithTag("typing").performTextInput("Hello")
        compose.onNodeWithText("Done").performClick()

        // The sticky is picked now; the corner button opens what you can do with it.
        compose.waitUntilAtLeastOneExists(hasContentDescription("Item actions"), 5_000)
        compose.onNodeWithContentDescription("Item actions").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Duplicate"), 5_000)
        compose.onNodeWithContentDescription("Undo").assertIsEnabled()
        compose.onNodeWithContentDescription("Back to boards").performClick()

        compose.waitUntil(5_000) { store.list().singleOrNull()?.items?.singleOrNull()?.text == "Hello" }
    }

    @Test fun boardsMadeEarlierShowWhenTheAppOpens() {
        val store = BoardStore(File(tmp.root, "boards"))
        store.create()
        store.create()
        compose.setContent { CudoTheme { CudoApp(store) } }
        compose.waitUntilAtLeastOneExists(hasText("2 boards"), 5_000)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsCompat() = assertExists()
}
