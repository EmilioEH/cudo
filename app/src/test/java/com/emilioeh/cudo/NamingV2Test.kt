package com.emilioeh.cudo

import com.emilioeh.cudo.helper.HelperPrompts
import com.emilioeh.cudo.helper.PhoneScreens
import com.emilioeh.cudo.ui.statusBarStrip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The naming instructions tested on the real model, the status bar strip, and names already used. */
class NamingV2Test {
    private val fold = listOf(PhoneScreens.Screen(1248, 1972, 110), PhoneScreens.Screen(1848, 2448, 110))

    @Test fun screenshotsFromThisPhoneAreFoundAndCameraPhotosAreNot() {
        assertEquals(110f / 1972, PhoneScreens.barShare(1248, 1972, fold)!!, 1e-6f)
        // A screenshot kept smaller on the board, same shape.
        assertEquals(110f / 1972, PhoneScreens.barShare(414, 653, fold)!!, 1e-6f)
        // The inner screen, turned either way.
        assertEquals(110f / 2448, PhoneScreens.barShare(1848, 2448, fold)!!, 1e-6f)
        assertEquals(110f / 1848, PhoneScreens.barShare(2448, 1848, fold)!!, 1e-6f)
        // A 4:3 camera photo is close to the inner screen's shape but isn't a screenshot.
        assertNull(PhoneScreens.barShare(4000, 3000, fold))
        assertNull(PhoneScreens.barShare(3000, 4000, fold))
        assertNull(PhoneScreens.barShare(1024, 768, emptyList()))
        assertEquals(fold, PhoneScreens.parse(setOf("1248x1972x110", "2448x1848x110", "bad")).sortedBy { it.short })
    }

    @Test fun theStripFollowsTheCrop() {
        assertEquals(0.05f, statusBarStrip(0.05f, 0f, 1f)!!, 1e-6f)
        // Cropped to the lower half: the bar is gone.
        assertNull(statusBarStrip(0.05f, 0.5f, 0.5f))
        // Cropped a little from the top: less of the bar shows, in a shorter picture.
        assertEquals(0.06f, statusBarStrip(0.05f, 0.02f, 0.5f)!!, 1e-6f)
    }

    @Test fun theFirstTurnAsksWhatKindOfThingItIs() {
        val f = HelperPrompts.lookFirst("frame", 0, "a picture", false)
        assertTrue(f.startsWith("This is one frame from a whiteboard app. The frame holds a picture.\nIgnore the phone's status bar"))
        assertTrue("Answer in 4 short lines:\nKind:" in f)
        assertFalse("Circled" in f)
        val m = HelperPrompts.lookFirst("frame", 2, "2 pictures and 2 hand-drawn marks", true)
        assertTrue("Answer in 5 short lines" in m && "Circled:" in m)
        assertTrue(HelperPrompts.lookFirst("picture", 0, "", false).startsWith("This is one picture on a whiteboard app.\nIgnore"))
    }

    @Test fun theSecondTurnFitsWhatWasFound() {
        val screen = "Kind: App screen\nTitle: Recording\nPurpose: To record and play back audio\nDetails: waveform"
        assertTrue(HelperPrompts.isScreen(screen))
        assertFalse(HelperPrompts.isScreen("Kind: Photo\nTitle: None"))
        val a = HelperPrompts.namesFor("frame", screen, false, emptyList(), 0, listOf("Recording playback screen"))
        assertTrue("Say which screen it is" in a)
        assertTrue("Names already used on this board, don't repeat them: Recording playback screen." in a)
        assertTrue("Don't put words like photo" in HelperPrompts.namesFor("picture", "Kind: Photo", false, emptyList(), 0, emptyList()))
        assertTrue("what is circled" in HelperPrompts.namesFor("frame", screen, true, emptyList(), 0, emptyList()))
        assertEquals("Can't drop images into this app.", HelperPrompts.circledOf("Kind: App screen\nCircled: Can't drop images into this app."))
    }

    @Test fun longTextIsCountedNeverQuoted() {
        val (labels, longs) = HelperPrompts.splitTexts(listOf("Recording", "0:07", "The color of the sunset over the Pacific Rim evokes a deep sense of awe"))
        assertEquals(listOf("Recording", "0:07"), labels)
        assertEquals(1, longs)
        val ask = HelperPrompts.namesFor("frame", "Kind: App screen", false, labels, longs, emptyList())
        assertFalse("sunset" in ask)
        assertTrue("1 longer passage of text" in ask)
    }

    @Test fun titleCaseNamesBecomeSentenceCase() {
        assertEquals("Recording review screen", HelperPrompts.sentenceCase("Recording Review Screen"))
        assertEquals("Macbook setup photo", HelperPrompts.sentenceCase("Macbook setup photo"))
        assertEquals("MacBook on wood", HelperPrompts.sentenceCase("MacBook On Wood"))
    }
}
