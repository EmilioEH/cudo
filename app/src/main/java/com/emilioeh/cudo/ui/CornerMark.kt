package com.emilioeh.cudo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * The corner mark from Emilio's videos and red arrows, as the motion lab draws it
 * (plans/arc-motion-lab/index.html, Dec 24). Closed: three dots. Opening, each dot swings
 * counterclockwise along its own curve and turns into a ring. A ring deeper, the rings rush into
 * one that bulges, and it unspools as one brush line, thick at the front and thin behind, into the
 * back arrow; the arrow's barbs grow last and it recoils a little. Back runs the other way.
 * Squash and stretch come from how fast each dot really moves.
 *
 * Units are the lab's dp, with the corner at 0,0 and the menu's quarter up and to the left.
 */
internal object CornerMark {
    /** The lab's hub size; the app scales the mark by its own hub size over this. */
    const val HUB = 64f
    /** Where the mark's middle sits from the corner. */
    const val HOME = -24f
    /** From the video's pixels to dp. */
    const val M = 0.165f
    private const val RR = 52f
    private val RING = 2f * PI.toFloat() * RR
    private const val OUTX = 69f
    private const val TURN = 26f
    private val TRACK = RING + OUTX + PI.toFloat() * TURN + OUTX + 70f

    val PUR = Color(0xFF9D8CF5)
    val DARK = Color(0xFF24213A)
    val LILAC = Color(0xFFBBADFC)
    val WHITE = Color.White

    /** Each dot's curve: 0 bottom right up to the top (purple), 1 middle round to bottom right, 2 top left down to bottom left. */
    private val PATH = arrayOf(
        floatArrayOf(39f, 39f, 84f, 8f, 56f, -58f, 0f, -39f),
        floatArrayOf(0f, 0f, -34f, 20f, -4f, 70f, 38.5f, 24f),
        floatArrayOf(-39f, -39f, -92f, -12f, -84f, 36f, -38.5f, 24f),
    )

    /** A point on dot [i]'s curve at [p]; past either end it carries straight on. */
    fun at3(i: Int, p: Float): Offset {
        val c = PATH[i]
        val b = cl(p)
        val a = 1f - b
        val w0 = a * a * a; val w1 = 3 * a * a * b; val w2 = 3 * a * b * b; val w3 = b * b * b
        var x = w0 * c[0] + w1 * c[2] + w2 * c[4] + w3 * c[6]
        var y = w0 * c[1] + w1 * c[3] + w2 * c[5] + w3 * c[7]
        if (p > 1f) { x += 3 * (c[6] - c[4]) * (p - 1f); y += 3 * (c[7] - c[5]) * (p - 1f) }
        if (p < 0f) { x += 3 * (c[2] - c[0]) * p; y += 3 * (c[3] - c[1]) * p }
        return Offset(x, y)
    }

    /** Dot [i]'s spot in dp from the mark's middle; [sign] is 1 for the menu on the right and -1 on the left, which mirrors the dots. */
    fun spot(i: Int, op: Float, col: Float, sign: Float): Offset {
        val p = at3(i, op)
        return Offset(sign * p.x * M * (1f - col), p.y * M * (1f - col))
    }

    /** A smooth curve through measured points, flat at the turning points (the lab's curve()). */
    internal class Curve(private val xs: FloatArray, private val ys: FloatArray) {
        private val d = FloatArray(xs.size)
        init {
            val n = xs.size
            for (i in 0 until n) d[i] = when {
                i == 0 -> (ys[1] - ys[0]) / (xs[1] - xs[0])
                i == n - 1 -> (ys[i] - ys[i - 1]) / (xs[i] - xs[i - 1])
                else -> (ys[i + 1] - ys[i - 1]) / (xs[i + 1] - xs[i - 1])
            }
            for (i in 1 until n - 1) if ((ys[i + 1] - ys[i]) * (ys[i] - ys[i - 1]) <= 0f) d[i] = 0f
        }
        operator fun invoke(x0: Float): Float {
            val n = xs.size
            val x = cl(x0, xs[0], xs[n - 1])
            var i = 1
            while (i < n - 1 && x > xs[i]) i++
            val h = xs[i] - xs[i - 1]
            val t = (x - xs[i - 1]) / h
            val a = 1f - t
            return a * a * (1 + 2 * t) * ys[i - 1] + t * t * (3 - 2 * t) * ys[i] + h * t * a * (a * d[i - 1] - t * d[i])
        }
    }

    private val T12 = FloatArray(13) { it / 12f }
    private val FRONT = Curve(T12, floatArrayOf(0f, 24f, 64f, 130f, 171f, 203f, 229f, 247f, 263f, 277f, 285f, 289.5f, TRACK - RING))
    private val TAIL = Curve(T12, floatArrayOf(0f, 5f, 14f, 28f, 43f, 66f, 113f, 180f, 258f, 362f, 408f, 460f, RING + OUTX + PI.toFloat() * TURN))

    /** The one track the line runs along: round the ring from its bottom, right, up and over, and left into the shaft. */
    private fun track(d0: Float): Offset {
        var d = d0
        if (d <= RING) {
            val a = PI.toFloat() / 2f - d / RR
            return Offset(RR * cos(a), RR * sin(a))
        }
        d -= RING
        if (d <= OUTX) return Offset(d, RR)
        d -= OUTX
        val half = PI.toFloat() * TURN
        if (d <= half) {
            val a = PI.toFloat() / 2f - d / TURN
            return Offset(OUTX + TURN * cos(a), TURN + TURN * sin(a))
        }
        return Offset(OUTX - (d - half), 0f)
    }

    /** The line at unspool [u] and barbs [bb]: points from the front to the tail in dp, each with its width. */
    fun strand(u: Float, bb: Float): Pair<List<Offset>, FloatArray> {
        val n = 110
        val f = RING + FRONT(u)
        val t = TAIL(u)
        val a = smooth(u * 4.2f)
        val fin = smooth((bb - 0.4f) / 0.6f)
        val pts = ArrayList<Offset>(n + 1)
        val wd = FloatArray(n + 1)
        for (i in 0..n) {
            val q = i / n.toFloat()
            val p = track(lerpF(f, t, q))
            pts += Offset(p.x * M, p.y * M)
            val top = lerpF(29f, 26f, smooth((u - 0.55f) / 0.35f))
            val tip = lerpF(14f, 16.5f, smooth((u - 0.6f) / 0.3f))
            val wet = if (q < 0.3f) lerpF(tip, top, smooth(q / 0.3f)) else lerpF(top, 2.6f, ((q - 0.3f) / 0.7f).pow(0.95f))
            wd[i] = lerpF(lerpF(17f, wet, a), lerpF(16f, 11f, q), fin) * M
        }
        return pts to wd
    }

    /** A brush line's outline along the points at each width; [drawBrush] adds the round ends. */
    fun brush(pts: List<Offset>, wd: FloatArray, scale: Float, origin: Offset): Path {
        val n = pts.size
        val l = ArrayList<Offset>(n)
        val r = ArrayList<Offset>(n)
        for (i in 0 until n) {
            val a = pts[max(0, i - 1)]
            val b = pts[min(n - 1, i + 1)]
            val len = hypot(b.x - a.x, b.y - a.y).takeIf { it > 0f } ?: 1f
            val c = -(b.y - a.y) / len
            val s = (b.x - a.x) / len
            val h = max(0.05f, wd[i]) / 2f
            l += Offset(pts[i].x + c * h, pts[i].y + s * h)
            r += Offset(pts[i].x - c * h, pts[i].y - s * h)
        }
        fun o(p: Offset) = origin + p * scale
        val path = Path()
        path.moveTo(o(l[0]).x, o(l[0]).y)
        for (i in 1 until n) path.lineTo(o(l[i]).x, o(l[i]).y)
        for (i in n - 1 downTo 0) path.lineTo(o(r[i]).x, o(r[i]).y)
        path.close()
        return path
    }

    /** The lab's open, close, deeper and back moves for the corner mark (not the rings of choices). */
    fun open(mo: ArcMotion) {
        mo.kick("pr", -1.5f, 0f, 1.5f)
        mo.ces("op", 1f, 245f, 65f)
        mo.tw("rk", 1f, 120f, 90f, linear)
        mo.tw("cd", 1f, 140f, 115f)
        mo.tw("fl", 0f, 100f, 265f)
    }

    fun close(mo: ArcMotion) {
        mo.kick("pr", -1.5f, 0f, 1.5f)
        // Closed while the arrow is still out: the line runs back and the circles part first.
        val w = if (mo["col"] > 0.1f) 200f else 0f
        if (w > 0f) {
            mo.tw("bb", 0f, 50f)
            mo.tw("un", 0f, 130f, 0f, linear)
            mo.ces("col", 0f, 90f, 125f)
        }
        mo.tw("fl", 1f, 60f, 20f + w)
        mo.ces("op", 0f, 240f, 70f + w)
        mo.tw("cd", 0f, 130f, 150f + w)
        mo.tw("rk", 0f, 110f, 230f + w, linear)
    }

    fun deeper(mo: ArcMotion) {
        mo.kick("pr", -1.5f, 0f, 1.5f)
        mo.tw("col", 1f, 175f, 0f, rush)
        mo.kick("im", 4.6f, 170f, 1.7f)
        mo.tw("un", 1f, 392f, 280f, linear)
        mo.kick("hx", -110f, 612f, 1.7f)
        mo.ces("bb", 1f, 130f, 596f)
    }

    fun back(mo: ArcMotion) {
        mo.kick("pr", -1.5f, 0f, 1.5f)
        mo.tw("bb", 0f, 80f, 30f, linear)
        mo.tw("un", 0f, 380f, 75f, linear)
        mo.kick("im", 4f, 452f, 1.7f)
        mo.ces("col", 0f, 95f, 500f)
    }

    /** At rest: closed, open on the first ring, or open deeper with the arrow out. */
    fun rest(mo: ArcMotion, open: Boolean, deep: Boolean) {
        for (k in listOf("pr", "im", "hx")) mo.set(k, 0f)
        mo.set("op", if (open) 1f else 0f)
        mo.set("rk", if (open) 1f else 0f)
        mo.set("cd", if (open) 1f else 0f)
        mo.set("fl", if (open) 0f else 1f)
        val d = if (open && deep) 1f else 0f
        for (k in listOf("col", "un", "bb")) mo.set(k, d)
    }
}

/**
 * How fast each dot really moves sets how far it stretches along its path; when it stops, the spring
 * carries on past zero and it squashes the other way (the lab's momentum()).
 */
internal class CornerMomentum {
    private val px = FloatArray(3) { Float.NaN }
    private val py = FloatArray(3)
    private val v = FloatArray(3)
    val k = FloatArray(3)
    val dir = FloatArray(3)
    val settled get() = (0..2).all { abs(k[it]) < 0.002f && abs(v[it]) < 0.02f }

    fun step(mo: ArcMotion, dt: Float, sign: Float) {
        if (dt <= 0f) return
        for (i in 0..2) {
            val p = CornerMark.spot(i, mo["op"], mo["col"], sign)
            if (!px[i].isNaN()) {
                val vx = (p.x - px[i]) / dt
                val vy = (p.y - py[i]) / dt
                val sp = hypot(vx, vy)
                if (sp > 14f) dir[i] = atan2(vy, vx)
                val goal = min(0.215f, 0.0011f * sp) * ArcFeel.SQUASH
                val w = 2f * PI.toFloat() / 0.17f
                val h = dt / 6f
                var kk = k[i]
                var vv = v[i]
                repeat(6) {
                    vv += (w * w * (goal - kk) - 2f * 0.34f * w * vv) * h
                    kk += vv * h
                }
                k[i] = cl(kk, -0.5f, 0.75f)
                v[i] = vv
            }
            px[i] = p.x
            py[i] = p.y
        }
    }
}

/**
 * Draws the corner: the quarter, darkening as it opens, and the mark. [corner] is the corner point
 * in pixels, [u] pixels per lab dp, [sign] 1 when the menu sits on the right and -1 on the left.
 */
internal fun DrawScope.drawCorner(mo: ArcMotion, mom: CornerMomentum, corner: Offset, hubPx: Float, u: Float, sign: Float, markOn: Boolean, pose: CornerPose = CornerPose.CALM) {
    val cd = cl(mo["cd"])
    val button = lerp(CornerMark.PUR, CornerMark.DARK, cd)
    val press = 1f + mo["pr"]
    withTransform({ scale(press, press, corner) }) {
        // The quarter: from the corner up and toward the screen's middle.
        drawArc(button, if (sign > 0f) 180f else 270f, 90f, true, Offset(corner.x - hubPx, corner.y - hubPx), androidx.compose.ui.geometry.Size(2 * hubPx, 2 * hubPx))
        if (!markOn) return@withTransform
        val c1 = cl(mo["col"])
        val un = mo["un"]
        val lineOn = un > 0.002f
        val hx = mo["hx"]
        val nudge = cl(-hx, -4f, 6f) - pose.ax
        val origin = corner + Offset((sign * CornerMark.HOME - nudge) * u, CornerMark.HOME * u)
        // Recoil: the arrow shoots a little too far left, stretched, then settles.
        val rx = exp(cl(-hx * 0.022f, -0.06f, 0.1f) * ArcFeel.SQUASH / 1.4f + pose.ak)
        withTransform({ scale(rx, 1f / rx, origin) }) {
            val rk = mo["rk"]
            val im = mo["im"]
            val bump = 1f + im * smooth((c1 - 0.7f) / 0.3f) * (1f - cl(un * 3f))
            if (!lineOn) for (ch in pose.ord) {
                val i = ch - '0'
                // An idle move's offset, mirrored with the dots on the left.
                val p = CornerMark.spot(i, mo["op"], c1, sign) + Offset(sign * pose.o[i].x, pose.o[i].y)
                val at = origin + p * u
                val kk = mom.k[i] * (1f - smooth((c1 - 0.9f) / 0.1f))
                val e = exp(kk)
                val lit = lerp(if (i == 0) CornerMark.PUR else CornerMark.WHITE, CornerMark.LILAC, cl((c1 - 0.2f) / 0.7f))
                val rr = lerpF(lerpF(41.5f, 45f, rk), 52f, c1) * CornerMark.M * bump
                val w = lerpF(lerpF(7f, 15f, rk), 17f, c1) * CornerMark.M * (1f + (bump - 1f) * 2.4f)
                // Thick at the front and thin behind while it moves.
                val lag = cl(abs(kk) * 2.6f, 0f, 0.82f) * w * 0.5f * rk
                val ang = mom.dir[i] * 180f / PI.toFloat()
                // The idle stretch sits inside the main one, along its own way.
                val ik = pose.k[i]
                val ia = if (sign > 0f) pose.a[i] else PI.toFloat() - pose.a[i]
                val turn = ia - mom.dir[i]
                val ei = exp(ik)
                val back = cl(abs(ik) * 3.4f, 0f, 0.82f) * w * 0.5f * rk
                withTransform({
                    rotate(ang, at)
                    scale(e, 1f / e, at)
                    if (ik != 0f) {
                        rotate(turn * 180f / PI.toFloat(), at)
                        scale(ei, 1f / ei, at)
                        rotate(-turn * 180f / PI.toFloat(), at)
                    }
                }) {
                    val fill = cl(mo["fl"])
                    if (fill > 0.001f) drawCircle(CornerMark.DARK.copy(alpha = fill), lerpF(38f, 45f, rk) * CornerMark.M * u, at)
                    val outer = (rr + w / 2f) * u
                    val inner = max(0.1f, rr - w / 2f) * u
                    val ring = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addOval(androidx.compose.ui.geometry.Rect(at.x - outer, at.y - outer, at.x + outer, at.y + outer))
                        val ix = at.x - (lag + back * cos(turn)) * u
                        val iy = at.y - back * sin(turn) * u
                        addOval(androidx.compose.ui.geometry.Rect(ix - inner, iy - inner, ix + inner, iy + inner))
                    }
                    drawPath(ring, lerp(lerp(button, lit, rk), CornerMark.WHITE, cl(im * 2.5f) * c1))
                }
            }
            if (lineOn) {
                val bb = mo["bb"]
                val (pts, wd) = CornerMark.strand(cl(un), bb)
                // A whip from an idle flick: thicker at the head, thinner at the tail.
                if (pose.whip > 0f) for (k in wd.indices) wd[k] *= 1f + pose.whip * lerpF(0.35f, -0.82f, k / (wd.size - 1f))
                val ink = lerp(CornerMark.LILAC, CornerMark.WHITE, smooth((un - 0.46f) / 0.46f))
                drawBrush(pts, wd, u, origin, SolidColor(ink))
                if (bb > 0.02f) for (g in floatArrayOf(-1f, 1f)) {
                    val len = max(0f, bb)
                    val a = pts[0]
                    val b = Offset(a.x + 48f * CornerMark.M * len, a.y + g * lerpF(30f, 41f, cl(len)) * CornerMark.M * len * (1f - 0.3f * pose.whip))
                    val m = Offset(lerpF(a.x, b.x, 0.5f), lerpF(a.y, b.y, 0.5f))
                    val bw = floatArrayOf(lerpF(25f, 17f, cl(bb)) * CornerMark.M, lerpF(12f, 14f, cl(bb)) * CornerMark.M, lerpF(3f, 11.5f, cl(bb)) * CornerMark.M)
                    drawBrush(listOf(a, m, b), bw, u, origin, SolidColor(ink))
                }
            }
        }
    }
}

/** A brush line, as the lab draws it: thick to thin along the points, with round ends. */
internal fun DrawScope.drawBrush(pts: List<Offset>, wd: FloatArray, scale: Float, origin: Offset, paint: Brush) {
    drawPath(CornerMark.brush(pts, wd, scale, origin), paint)
    for (i in intArrayOf(0, pts.size - 1)) drawCircle(paint, max(0.05f, wd[i]) / 2f * scale, origin + pts[i] * scale)
}

/** The band circle's look: Emilio's mock has #504978; the brighter one reads at a glance (white on it 4.1:1, it on the band 3:1). */
internal object PickLook {
    val MOCK = Color(0xFF504978)
    val BRIGHT = Color(0xFF7B6CE6)
    var fill by androidx.compose.runtime.mutableStateOf(BRIGHT)
    var size = 24.dp
}

/** Stretch of the band circle from how fast it glides along the band, with a spring so it squashes on landing. */
internal class PickMomentum {
    var k = 0f
        private set
    private var v = 0f
    private var last = Float.NaN
    val settled get() = abs(k) < 0.002f && abs(v) < 0.02f

    /** [pos] in choices along a band of [n] choices at [radiusDp]. */
    fun step(pos: Float, dt: Float, n: Int, radiusDp: Float) {
        if (dt <= 0f || n <= 0) return
        // A jump (the circle placed, not gliding) adds no stretch.
        val sp = if (last.isNaN() || abs(pos - last) > 0.5f) 0f else abs(pos - last) / dt * (90f / n) * PI.toFloat() / 180f * radiusDp
        last = pos
        val goal = min(0.3f, 0.0042f * sp) * ArcFeel.SQUASH / 1.4f
        val w = 2f * PI.toFloat() / 0.17f
        val h = dt / 6f
        repeat(6) {
            v += (w * w * (goal - k) - 2f * 0.38f * w * v) * h
            k += v * h
        }
        k = cl(k, -0.25f, 0.32f)
    }
}
