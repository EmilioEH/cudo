package com.emilioeh.cudo.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.GZIPInputStream
import kotlin.math.floor
import kotlin.math.min

/**
 * The logo animation that opens Cudo, "Made in Cudo" from the motion lab, which Emilio picked: the
 * cursor types the C, the pencil whips out the swooshes, a sticky rolls up into the yellow petal
 * and two copies spring out and snap into place.
 *
 * The lab's frames are kept as they are, 120 a second, so the app draws exactly what the lab draws.
 * Units are the lab's: 10 to a dp, with the logo's middle at [MID].
 */
internal object LogoOpening {
    val MID = Offset(1095.7f, 987f)
    const val BOARD = 0xFF17161F
    private const val DOT = 0xFF3D3C4C

    /** One shape of a frame, as the lab drew it. */
    class Shape(
        val d: String, val fill: String, val stroke: String, val w: Float, val o: Float, val grad: Int,
        val t: String, val dash: String, val text: String? = null, val x: Float = 0f, val y: Float = 0f, val z: Float = 0f,
    ) {
        var path: Path? = null
        var matrix: Matrix? = null
    }

    class Film(val fps: Int, val end: Float, val gr: List<FloatArray?>, val grColors: List<Pair<Color, Color>?>, val frames: List<List<Shape>>) {
        /** The frame for [t] seconds; past the end, the finished logo. */
        fun at(t: Float): List<Shape> = frames[min(frames.size - 1, floor(t * fps).toInt().coerceAtLeast(0))]
    }

    fun load(context: Context, asset: String): Film {
        val lines = GZIPInputStream(context.assets.open(asset)).bufferedReader().readLines()
        var fps = 120
        var end = 3.1f
        val gr = ArrayList<FloatArray?>()
        val grColors = ArrayList<Pair<Color, Color>?>()
        val frames = ArrayList<List<Shape>>()
        var cur: ArrayList<Shape>? = null
        for (line in lines) {
            when {
                line.startsWith("fps ") -> fps = line.substring(4).trim().toInt()
                line.startsWith("end ") -> end = line.substring(4).trim().toFloat()
                line.startsWith("gr ") -> {
                    val p = line.substring(3).trim().split(' ')
                    if (p.size < 6) { gr += null; grColors += null } else {
                        gr += floatArrayOf(p[0].toFloat(), p[1].toFloat(), p[2].toFloat(), p[3].toFloat())
                        grColors += color(p[4]) to color(p[5])
                    }
                }
                line.startsWith("F ") -> { cur = ArrayList(); frames += cur }
                line.startsWith("S|") -> {
                    val p = line.split('|', limit = 9)
                    cur?.add(Shape(p[8], p[1], p[2], p[3].toFloat(), p[4].toFloat(), p[5].toIntOrNull() ?: -1, p[6], p[7]))
                }
                line.startsWith("T|") -> {
                    val p = line.split('|')
                    cur?.add(Shape("", "", "", 0f, 1f, -1, "", "", p[1], p[2].toFloat(), p[3].toFloat(), p[4].toFloat()))
                }
            }
        }
        return Film(fps, end, gr, grColors, frames)
    }

    fun color(hex: String): Color {
        val h = hex.removePrefix("#")
        val v = when (h.length) {
            3 -> h.map { "$it$it" }.joinToString("")
            else -> h
        }
        return Color(0xFF000000 or v.toLong(16))
    }

    /** The lab's transform strings: translate, rotate and scale, applied in order. */
    fun matrixOf(t: String): Matrix? {
        if (t.isBlank()) return null
        val m = android.graphics.Matrix()
        Regex("(translate|rotate|scale)\\(([^)]*)\\)").findAll(t).forEach { r ->
            val a = r.groupValues[2].trim().split(Regex("[ ,]+")).map { it.toFloat() }
            when (r.groupValues[1]) {
                "translate" -> m.preTranslate(a[0], a.getOrElse(1) { 0f })
                "rotate" -> m.preRotate(a[0])
                else -> m.preScale(a[0], a.getOrElse(1) { a[0] })
            }
        }
        val v = FloatArray(9)
        m.getValues(v)
        return Matrix().apply {
            // android.graphics.Matrix is row-major 3x3; Compose's is a 4x4 column-major.
            values[Matrix.ScaleX] = v[0]; values[Matrix.SkewX] = v[1]; values[Matrix.TranslateX] = v[2]
            values[Matrix.SkewY] = v[3]; values[Matrix.ScaleY] = v[4]; values[Matrix.TranslateY] = v[5]
            values[Matrix.Perspective0] = v[6]; values[Matrix.Perspective1] = v[7]; values[Matrix.Perspective2] = v[8]
        }
    }

    /** Draws one frame: the board with its dots, then the shapes, the logo's middle at the screen's middle. */
    fun DrawScope.drawFrame(film: Film, shapes: List<Shape>, dp: Float) {
        drawRect(Color(BOARD))
        val k = dp / 10f
        withTransform({
            translate(size.width / 2f, size.height / 2f)
            scale(k, k, Offset.Zero)
            translate(-MID.x, -MID.y)
        }) {
            // The board's dots, every 24 dp, lined up with the logo as in the lab.
            val w = size.width / k
            val h = size.height / k
            val x0 = MID.x - w / 2f - 240f
            val y0 = MID.y - h / 2f - 240f
            var x = floor((x0 - 100f) / 240f) * 240f + 100f
            while (x < x0 + w + 480f) {
                var y = floor((y0 - 184f) / 240f) * 240f + 184f
                while (y < y0 + h + 480f) {
                    drawCircle(Color(DOT), 12f, Offset(x, y))
                    y += 240f
                }
                x += 240f
            }
            for (s in shapes) {
                if (s.text != null) {
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        textSize = s.z
                        textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                    }
                    drawContext.canvas.nativeCanvas.drawText(s.text, s.x, s.y, paint)
                    continue
                }
                val path = s.path ?: PathParser().parsePathString(s.d).toPath().also { s.path = it }
                val m = if (s.t.isEmpty()) null else s.matrix ?: matrixOf(s.t).also { s.matrix = it }
                withTransform({ if (m != null) transform(m) }) {
                    if (s.fill != "none") {
                        val paint: Brush = when {
                            s.fill.isEmpty() && s.grad >= 0 -> {
                                val g = film.gr.getOrNull(s.grad)
                                val c = film.grColors.getOrNull(s.grad)
                                if (g != null && c != null) Brush.linearGradient(listOf(c.first, c.second), Offset(g[0], g[1]), Offset(g[2], g[3])) else SolidColor(Color.White)
                            }
                            s.fill.isEmpty() -> SolidColor(Color.White)
                            else -> SolidColor(color(s.fill))
                        }
                        drawPath(path, paint, alpha = s.o)
                    }
                    if (s.stroke.isNotEmpty() && s.w > 0f) {
                        val effect = if (s.dash.isEmpty()) null else s.dash.split(' ').map { it.toFloat() }.let { PathEffect.dashPathEffect(it.toFloatArray()) }
                        drawPath(path, color(s.stroke), alpha = s.o, style = Stroke(s.w, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
                    }
                }
            }
        }
    }

    // ---- when it plays

    private const val PREFS = "cudo_opening"
    private const val K_SEEN = "seen_version"

    /** Set once this process has decided, so coming back to Cudo while it runs plays nothing. */
    @Volatile var decided = false

    /** Asked for from Settings, to see an opening again without reinstalling. */
    var replay by mutableStateOf<String?>(null)

    fun asset(kind: String) = if (kind == "quick") "logo-made-quick.cudologo" else "logo-made-full.cudologo"

    /** For tests and pictures: off unless they ask. */
    var allowed = android.os.Build.FINGERPRINT != "robolectric"

    /**
     * Which opening to play on this start: "full" the first time after installing or updating,
     * "quick" on later cold starts, or null when the phone's animations are off.
     */
    fun choose(context: Context, coldStart: Boolean): String? {
        if (decided || !coldStart || !allowed) return null
        decided = true
        val reduce = android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode }.getOrDefault(0L)
        val first = prefs.getLong(K_SEEN, -1L) != version
        if (first) prefs.edit().putLong(K_SEEN, version).apply()
        if (reduce) return null
        return if (first) "full" else "quick"
    }
}

/**
 * The opening over the app while the boards load behind it. A tap skips it; at the end the
 * finished logo rests a moment and the whole thing fades away.
 */
@Composable
fun LogoOpeningOverlay(kind: String?, onDone: () -> Unit) {
    if (kind == null) return
    val context = androidx.compose.ui.platform.LocalContext.current
    var film by remember { mutableStateOf<LogoOpening.Film?>(null) }
    var t by remember { mutableFloatStateOf(0f) }
    var fade by remember { mutableFloatStateOf(1f) }
    var skip by remember { mutableStateOf(false) }
    LaunchedEffect(kind) {
        film = withContext(Dispatchers.IO) { runCatching { LogoOpening.load(context, LogoOpening.asset(kind)) }.getOrNull() }
        val f = film ?: run { onDone(); return@LaunchedEffect }
        var last = 0L
        var out = -1f
        while (true) {
            val done = withFrameNanos { now ->
                val dt = if (last == 0L) 0f else min(0.05f, (now - last) / 1e9f)
                last = now
                if (out < 0f) {
                    t += dt
                    if (skip) out = 0f
                    // The finished logo rests a moment, then fades.
                    else if (t >= f.end + 0.25f) out = 0f
                } else {
                    out += dt
                    fade = 1f - smooth(out / if (skip) 0.18f else 0.35f)
                }
                fade <= 0.001f
            }
            if (done) break
        }
        onDone()
    }
    Canvas(
        Modifier
            .fillMaxSize()
            .clearAndSetSemantics { }
            .pointerInput(Unit) { detectTapGestures { skip = true } },
    ) {
        val f = film
        val dp = density
        if (f == null) {
            drawRect(Color(LogoOpening.BOARD), alpha = fade)
            return@Canvas
        }
        val layer = fade < 0.999f
        if (layer) {
            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), androidx.compose.ui.graphics.Paint().apply { alpha = fade })
        }
        with(LogoOpening) { drawFrame(f, f.at(t), dp) }
        if (layer) drawContext.canvas.restore()
    }
}
