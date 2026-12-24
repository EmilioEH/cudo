package com.emilioeh.cudo

import com.emilioeh.cudo.ui.LogoOpening
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** When the opening plays: the long one after an install or update, the short one after, never on a warm return. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LogoOpeningTest {
    private val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun fresh() {
        LogoOpening.decided = false
        LogoOpening.allowed = true
    }

    @Test fun longFirstThenShortThenNothingOnReturn() {
        context.getSharedPreferences("cudo_opening", 0).edit().clear().commit()
        fresh()
        assertEquals("full", LogoOpening.choose(context, coldStart = true))
        // Back to Cudo while it still runs: nothing.
        assertNull(LogoOpening.choose(context, coldStart = true))
        fresh()
        assertEquals("quick", LogoOpening.choose(context, coldStart = true))
        fresh()
        assertNull(LogoOpening.choose(context, coldStart = false))
        LogoOpening.allowed = false
    }

    @Test fun bothFilmsLoadAndEndOnTheLogo() {
        for ((kind, end) in listOf("full" to 3.1f, "quick" to 1.68f)) {
            val f = LogoOpening.load(context, LogoOpening.asset(kind))
            assertEquals(end, f.end, 0.001f)
            assertEquals(120, f.fps)
            // 120 a second from 0 to the end, then the finished logo.
            assertEquals(kotlin.math.floor(end * 120 + 1e-4).toInt() + 2, f.frames.size)
            assertEquals(7, f.at(99f).size)
        }
    }
}
