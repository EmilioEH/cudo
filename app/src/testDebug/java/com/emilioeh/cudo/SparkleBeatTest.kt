package com.emilioeh.cudo

import com.emilioeh.cudo.ui.SparkleBeat
import com.emilioeh.cudo.ui.SparkleMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sparkle's beat: it jumps again and again while the helper works and lands once the work ends. */
class SparkleBeatTest {
    private fun SparkleBeat.run(seconds: Float) = repeat((seconds * 60).toInt()) { step(1f / 60f) }

    @Test fun restsUntilWorkStarts() {
        val b = SparkleBeat()
        assertTrue(b.resting)
        b.run(1f)
        assertEquals(SparkleMotion.END, b.t, 0f)
    }

    @Test fun loopsWhileWorkingThenLands() {
        val b = SparkleBeat()
        b.work(true)
        assertEquals(0f, b.t, 0f)
        b.run(3.3f)
        // Three whole jumps at half the video's speed, still going.
        assertEquals(3, b.lap)
        assertTrue(!b.resting && b.t < SparkleMotion.LAP)
        b.work(false)
        b.run(0.2f)
        assertTrue(!b.resting)
        b.run(1.5f)
        assertTrue(b.resting)
        assertEquals(SparkleMotion.END, b.t, 0f)
    }

    @Test fun shortWorkStillJumpsOnce() {
        val b = SparkleBeat()
        b.work(true)
        b.work(false)
        b.run(0.5f)
        assertTrue(!b.resting && b.t > 0.9f)
        b.run(1f)
        assertTrue(b.resting)
    }
}
