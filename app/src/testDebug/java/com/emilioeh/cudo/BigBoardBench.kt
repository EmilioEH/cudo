package com.emilioeh.cudo

import android.content.Context
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.emilioeh.cudo.model.Camera
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.Palette
import com.emilioeh.cudo.model.Shape
import com.emilioeh.cudo.model.strokeItem
import com.emilioeh.cudo.ui.ItemPainter
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.sin

/**
 * How long a board of 600 items takes to draw, frame after frame as the view moves, with the
 * painter's speed-ups on and off. Prints the times; it doesn't fail on them, since the build
 * server's speed varies.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BigBoardBench {
    private fun bigBoard(): List<Item> = buildList {
        var n = 0
        for (row in 0 until 20) for (col in 0 until 30) {
            val x = col * 220f
            val y = row * 220f
            val id = "i${n++}"
            add(
                when (n % 6) {
                    0, 1 -> Item(id, ItemKind.Sticky, x, y, 180f, 180f, color = n % Palette.count, text = "Idea number $n, with a few more words to wrap")
                    2 -> Item(id, ItemKind.Text, x, y, 200f, 30f, text = "Heading $n", fontSize = 24f)
                    3 -> Item(id, ItemKind.Box, x, y, 180f, 120f, shape = if (n % 2 == 0) Shape.Circle else Shape.Box, filled = n % 3 == 0)
                    4 -> strokeItem(id, (0..60).map { i -> (x - 80f + i * 2.7f) to (y + 40f * sin(i / 6f)) }, Palette.argb[Palette.BLUE], 4f)
                    else -> Item(id, ItemKind.Line, x, y, 160f, 0f, endHead = true)
                },
            )
        }
    }

    private fun run(label: String, items: List<Item>, zoom: Float, cache: Boolean) {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val d = 2.625f
        val measurer = TextMeasurer(createFontFamilyResolver(app), Density(d), LayoutDirection.Ltr, 64)
        val painter = ItemPainter(measurer).apply {
            cacheText = cache
            skipTiny = cache
        }
        val w = 1248
        val h = 1972
        val image = ImageBitmap(w, h)
        val canvas = Canvas(image)
        val frames = 30
        fun frame(i: Int) = CanvasDrawScope().draw(Density(d), LayoutDirection.Ltr, canvas, Size(w.toFloat(), h.toFloat())) {
            with(painter) { drawBoard(items, Camera(3200f + i * 8f, 2100f + i * 5f, zoom), d) }
        }
        repeat(3) { frame(it) }
        val start = System.nanoTime()
        for (i in 0 until frames) frame(i)
        val ms = (System.nanoTime() - start) / 1e6 / frames
        val line = "==BENCH $label zoom=$zoom cache=$cache: ${"%.1f".format(ms)} ms per frame"
        println(line)
        java.io.File("build/outputs/roborazzi").apply { mkdirs() }.resolve("bench.txt").appendText(line + "\n")
    }

    @Test fun drawABigBoard() {
        val items = bigBoard()
        for (zoom in listOf(1f, 0.25f, 0.1f)) {
            run("600 items", items, zoom, cache = false)
            run("600 items", items, zoom, cache = true)
        }
    }
}
