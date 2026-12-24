package com.emilioeh.cudo.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The helper's sparkle in the bottom bar, as the motion lab draws it from Emilio's video: while the
 * helper works it crouches, jumps tall and tilted, hangs, and lands, and each landing is the crouch
 * for the next jump. When the work ends, the jump it is in runs on to a landing and the sparkle
 * settles back to its resting color. Units are dp from the button's middle; times are the video's
 * seconds, which the lab plays at half speed.
 */
internal object SparkleMotion {
    const val LAP = 2f
    const val END = 2.8f
    private const val PX = 0.0890f / 0.703f
    private const val SX = -1.8f
    private const val SY = 0.5f
    private const val RX = SX + 20.5f * PX
    private const val RY = SY - 5.5f * PX
    private const val RAD = 93.5f * PX

    private fun seq(ys: FloatArray) = CornerMark.Curve(FloatArray(ys.size) { it / 10f }, ys)
    private class Small(val x: CornerMark.Curve, val y: CornerMark.Curve, val a: CornerMark.Curve, val b: CornerMark.Curve, val q: CornerMark.Curve)

    private val WIDE = seq(floatArrayOf(1f, 1.0661f, 1.1736f, 1.2066f, 1.2479f, 1.0992f, 0.9174f, 0.8182f, 0.7934f, 0.7851f, 0.7851f, 0.7851f, 0.7851f, 0.8347f, 0.9339f, 1.0331f, 1.0992f, 1.1488f, 1.1322f, 1.0331f, 0.9835f, 0.9504f, 0.9339f, 0.9339f, 0.9504f, 0.9669f, 0.9752f, 0.9835f, 1f))
    private val TALL = seq(floatArrayOf(1f, 0.9344f, 0.8115f, 0.7705f, 0.7541f, 0.9426f, 1.1393f, 1.2295f, 1.2705f, 1.2787f, 1.2787f, 1.2787f, 1.2705f, 1.2213f, 1.1148f, 0.9918f, 0.9016f, 0.8525f, 0.8852f, 0.9836f, 1.041f, 1.0738f, 1.082f, 1.082f, 1.0656f, 1.0492f, 1.0328f, 1.0164f, 1f))
    private val FOOT = seq(floatArrayOf(0f, -1f, -3f, -4f, -4f, -5f, -8f, -9f, -9f, -9f, -9f, -9f, -9f, -8f, -6f, -4f, -3f, -2f, -1f, -2f, -2f, -2f, -2f, -2f, -1f, -1f, -1f, -1f, 0f))
    private val LEAN = seq(floatArrayOf(0f, 0.5f, 2.5f, 3.5f, 3.7f, 0f, -3f, -5.5f, -6f, -6.2f, -6.2f, -6.2f, -6.2f, -5.5f, -2.5f, 0.5f, 2.5f, 3.7f, 3.7f, 2f, 0.5f, -1f, -1.7f, -2f, -1.5f, -1.2f, -0.8f, -0.3f, 0f))
    private val HEAD = seq(floatArrayOf(18f, 92f, 166f, 221f, 278f, 322f, 352f, 360f, 360f, 360f, 360f, 360f, 360f, 360f, 360f, 360f, 360f, 360f, 360f, 360f, 360f))
    private val TAIL = seq(floatArrayOf(0f, 1f, 8f, 63f, 119f, 163f, 198f, 231f, 254f, 278f, 294f, 307f, 319f, 328f, 336f, 343f, 349f, 354f, 357.5f, 359.4f, 360f))
    private val GLOW = seq(floatArrayOf(0f, 0.03f, 0.09f, 0.2f, 0.36f, 0.55f, 0.76f, 0.92f, 1f, 1f, 1f, 1f, 1f, 1f, 0.98f, 0.95f, 0.9f, 0.86f, 0.8f, 0.68f, 0.55f, 0.45f, 0.36f, 0.28f, 0.2f, 0.13f, 0.07f, 0.02f, 0f))
    private val SMALL0 = Small(seq(floatArrayOf(0f, 0f, 0f, -1f, -2f, -3f, -2f, 9f, 12f, 15f, 17f, 16f, 17f, 15f, 16f, 15f, 13f, 9f, 7f, 5f, 3f, 3f, 2f, 2f, 2f, 2f, 2f, 2f, 1f)), seq(floatArrayOf(0f, 0f, 0f, 2f, 5f, 6f, 3f, -9f, -15f, -20f, -21f, -21f, -21f, -21f, -19f, -18f, -14f, -8f, -2f, 3f, 5f, 3f, -1f, -3f, -5f, -5f, -5f, -4f, -2f)), seq(floatArrayOf(1f, 1f, 1.05f, 1.2f, 1.36f, 1.39f, 1.36f, 1.23f, 0.96f, 0.92f, 0.93f, 0.93f, 0.93f, 0.92f, 0.92f, 0.93f, 1f, 1.13f, 1.2f, 1.26f, 1.31f, 1.26f, 1.15f, 1.07f, 1.03f, 1f, 0.98f, 0.99f, 1f)), seq(floatArrayOf(1f, 1f, 0.98f, 0.94f, 0.9f, 0.88f, 0.92f, 1.23f, 1.23f, 1.37f, 1.42f, 1.42f, 1.4f, 1.41f, 1.4f, 1.39f, 1.3f, 1.2f, 1.12f, 1.04f, 0.99f, 1.05f, 1.1f, 1.15f, 1.2f, 1.18f, 1.12f, 1.06f, 1f)), seq(floatArrayOf(0f, 0f, -2f, -4f, -7f, -7f, -3f, 45f, 62f, 70f, 74f, 75f, 76f, 77f, 78f, 79f, 82f, 86f, 89f, 90f, 91f, 91f, 90f, 90f, 90f, 90f, 90f, 90f, 90f)))
    private val SMALL1 = Small(seq(floatArrayOf(0f, 0f, 0f, 0f, 0f, -1f, -2f, -2f, 5f, 11f, 14f, 14f, 14f, 15f, 15f, 15f, 14f, 12f, 10f, 6f, 3f, 3f, 2f, 2f, 2f, 2f, 2f, 1f, 1f)), seq(floatArrayOf(0f, 0f, 0f, 0f, 2f, 5f, 6f, 7f, -3f, -11f, -14f, -15f, -16f, -16f, -15f, -16f, -14f, -10f, -7f, -3f, 1f, 4f, 4f, 0f, -2f, -3f, -2f, -1f, 0f)), seq(floatArrayOf(1f, 1f, 1f, 1.05f, 1.14f, 1.29f, 1.3f, 1.3f, 1.13f, 1f, 0.96f, 0.92f, 0.87f, 0.87f, 0.87f, 0.87f, 0.92f, 0.95f, 1f, 1.07f, 1.2f, 1.2f, 1.15f, 1.05f, 1f, 0.97f, 0.98f, 1f, 1f)), seq(floatArrayOf(1f, 1f, 1f, 1f, 1f, 0.86f, 0.8f, 0.8f, 1.2f, 1.39f, 1.45f, 1.42f, 1.42f, 1.42f, 1.42f, 1.42f, 1.33f, 1.3f, 1.2f, 1.1f, 0.95f, 0.88f, 0.92f, 1f, 1.07f, 1.1f, 1.06f, 1.03f, 1f)), seq(floatArrayOf(0f, 0f, 0f, -2f, -4f, -6f, -6f, -3f, 35f, 45f, 62f, 68f, 72f, 74f, 75f, 76f, 78f, 82f, 86f, 89f, 91f, 91f, 90f, 90f, 90f, 90f, 90f, 90f, 90f)))
    private val SMALLS = listOf(Triple(67f, -45f, 19f * PX) to SMALL0, Triple(67f, 35f, 14f * PX) to SMALL1)

    private val GLOW_STOPS = arrayOf(
        0f to Color(0xD1196F7F), 0.25f to Color(0xC22A5872), 0.45f to Color(0xB83F3F69), 0.62f to Color(0xA84F2F62),
        0.76f to Color(0x614F2F62), 0.9f to Color(0x1A4F2F62), 1f to Color(0x004F2F62),
    )

    /** How much of the blue-to-purple color shows: in over the crouch, out as it settles. */
    fun colorOf(t: Float, lap: Int) = (if (lap > 0) 1f else smooth(t / 0.42f)) * (1f - smooth((t - 2.35f) / 0.42f))

    /** A four-point star, rotated by [q] degrees, then stretched by [a] across and [b] down. */
    private fun spark(r: Float, c: Float, a: Float = 1f, b: Float = 1f, q: Float = 0f, at: Offset = Offset.Zero): Path {
        val qr = q * PI.toFloat() / 180f
        val cq = cos(qr)
        val sq = sin(qr)
        fun p(x: Float, y: Float) = Offset((x * cq - y * sq) * a + at.x, (x * sq + y * cq) * b + at.y)
        return Path().apply {
            val s = p(0f, -r)
            moveTo(s.x, s.y)
            for ((cx, cy, ex, ey) in listOf(listOf(c, -c, r, 0f), listOf(c, c, 0f, r), listOf(-c, c, -r, 0f), listOf(-c, -c, 0f, -r))) {
                val k = p(cx, cy)
                val e = p(ex, ey)
                quadraticTo(k.x, k.y, e.x, e.y)
            }
            close()
        }
    }

    /**
     * Draws the sparkle at beat [t] with [lap] jumps done. [center] is the button's middle and [dp]
     * pixels per dp; [rest] is the color it rests in.
     */
    fun DrawScope.drawSparkle(center: Offset, dp: Float, t: Float, lap: Int, rest: Color, d: StarPose = StarPose.STILL) {
        val c = max(colorOf(t, lap), d.c)
        val sx = WIDE(t) * d.sx
        val sy = TALL(t) * d.sy
        val foot = 61f + FOOT(t) + d.foot
        fun at(x: Float, y: Float) = center + Offset(x, y) * dp
        // The glow: teal in the middle and pink at its edge.
        val glow = cl(max(max(d.g, GLOW(t)), if (lap > 0) 0.55f * (1f - smooth((t - LAP) / 0.6f)) else 0f))
        if (glow > 0.003f) {
            val g = at(RX, RY)
            drawCircle(Brush.radialGradient(*GLOW_STOPS, center = g, radius = 18.7f * dp), 18.7f * dp, g, alpha = glow)
        }
        // The ring is a brush line too: thick at the front, a hair at the tail, and it runs out to a point.
        val head = HEAD(t)
        val tail = TAIL(t)
        val len = head - tail
        if (t < LAP && len > 0.6f) {
            val n = max(6, kotlin.math.ceil(len / 5f).toInt())
            val big = 1.75f * min(1f, (len / 75f).pow(0.7f))
            val pts = ArrayList<Offset>(n + 1)
            val wd = FloatArray(n + 1)
            for (i in 0..n) {
                val q = i / n.toFloat()
                val a = lerpF(head, tail, q) * PI.toFloat() / 180f
                pts += Offset(-RAD * sin(a), -RAD * cos(a))
                wd[i] = big * lerpF(1f, 0.06f, q.pow(1.15f)) * (if (q < 0.06f) lerpF(0.7f, 1f, q / 0.06f) else 1f)
            }
            val o = at(RX, RY)
            drawBrush(pts, wd, dp, o, Brush.linearGradient(listOf(Color(0xFF5CC8F2), Color(0xFFCF8FFF)), o + Offset(-10f, -8f) * dp, o + Offset(10f, 9f) * dp))
        }
        // Comet tails while the small stars chase, under the stars: thick at the star, a hair at the end.
        val smallInk = listOf(lerp(rest, Color(0xFF66C4F6), c), lerp(rest, Color(0xFFC695FF), c))
        for (e in d.s) {
            if (e.tail > 3f) {
                val n = 12
                val pts = (0..n).map { q ->
                    val a = (e.at + e.tail * q / n) * PI.toFloat() / 180f
                    Offset(SX + e.r * cos(a) * PX, SY + e.r * sin(a) * PX)
                }
                val wd = FloatArray(n + 1) { q -> lerpF(1.9f, 0.08f, (q / n.toFloat()).pow(0.8f)) }
                drawBrush(pts, wd, dp, center, Brush.linearGradient(smallInk.map { it.copy(alpha = 0.85f) }, center + Offset(-1f, -2.3f) * dp, center + Offset(0.3f, 0.3f) * dp))
            }
        }
        // The big star: squashed and stretched by the measured pose, standing on its foot.
        val pivot = at(SX, SY + (foot - 61f * sy) * PX)
        withTransform({
            translate(pivot.x, pivot.y)
            scale(sx, sy, Offset.Zero)
            rotate(LEAN(t) + d.lean, Offset.Zero)
        }) {
            drawPath(
                spark(6.85f * dp, 0f, q = d.rot),
                Brush.linearGradient(listOf(lerp(rest, Color(0xFF66C4F6), c), lerp(rest, Color(0xFFCC90FF), c)), Offset(-5f, -4.5f) * dp, Offset(3.6f, 3.6f) * dp),
                style = Stroke(1.62f * dp, join = StrokeJoin.Round),
            )
        }
        // The two small stars follow a beat late.
        for ((idx, pair) in SMALLS.withIndex()) {
            val (home, m) = pair
            val (x, y, r) = home
            val e = d.s[idx]
            val p = at(SX + (x + m.x(t) + e.x) * PX, SY + (y + m.y(t) + e.y) * PX)
            val k = exp(e.k)
            withTransform({
                if (e.k != 0f) {
                    rotate(e.a, p)
                    scale(k, 1f / k, p)
                    rotate(-e.a, p)
                }
            }) {
                drawPath(
                    spark(r * dp, r * 0.11f * dp, m.a(t), m.b(t), m.q(t) + e.q, p),
                    Brush.linearGradient(smallInk, p + Offset(-1f, -2.3f) * dp, p + Offset(0.3f, 0.3f) * dp),
                )
            }
        }
    }
}

/**
 * The sparkle's beat. While the helper works it loops the jump; when the work ends it runs on to the
 * landing and rests. No idle moves yet: Emilio is picking those in the lab, and they go in [step].
 */
internal class SparkleBeat {
    var t by androidx.compose.runtime.mutableFloatStateOf(SparkleMotion.END)
    var lap = 0
        private set
    private var working = false

    val resting get() = !working && t >= SparkleMotion.END

    fun work(on: Boolean) {
        // As in the lab, new work starts a fresh jump.
        if (on && !working) {
            t = 0f
            lap = 0
        }
        working = on
    }

    /** Moves the beat on by [dt] seconds. */
    fun step(dt: Float) {
        if (t >= SparkleMotion.END) return
        var n = t + min(0.05f, dt) * 2f
        if (working && n >= SparkleMotion.LAP) {
            n -= SparkleMotion.LAP
            lap++
        }
        if (n >= SparkleMotion.END) n = SparkleMotion.END
        t = n
    }
}
