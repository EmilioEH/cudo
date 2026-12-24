package com.emilioeh.cudo.ui

import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The idle moves from the motion lab, picked by Emilio: small scenes that play now and then while
 * nothing else happens. One icon idles at a time, never the same move twice in a row, with uneven
 * gaps of real stillness between. Nothing idles while he touches the board or for a moment after,
 * or when the phone's animations are off. Waiting uses timers only, so the screen isn't redrawn in
 * the still gaps.
 */
internal object Idles {
    const val CORNER = 0
    const val SPARKLE = 1

    /** Seconds each icon still waits before its next move. */
    private val wait = floatArrayOf(2.2f, 3.4f)
    private val last = arrayOf("", "")

    /** Who is idling now, or -1. */
    var owner = -1
        private set

    /** For pictures: the next move an icon plays, straight away. */
    private val cued = arrayOfNulls<String>(2)

    /** Off in tests and pictures unless they ask, so the board settles; on on a phone. */
    var allowed = android.os.Build.FINGERPRINT != "robolectric"

    @Volatile var touching = false
    @Volatile private var lastTouch = Long.MIN_VALUE / 2

    var random: () -> Float = { Math.random().toFloat() }

    private fun gap() = 2f + 7f * random().pow(2)
    private fun hush() = 1.6f + 3f * random()

    /** True while the board is touched, and for 1.2 s after. */
    val quiet get() = touching || android.os.SystemClock.uptimeMillis() - lastTouch < 1200L

    /** Watches every touch on the board without taking it. */
    suspend fun PointerInputScope.watchTouches() = awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            val down = e.changes.any { it.pressed }
            if (touching && !down) lastTouch = android.os.SystemClock.uptimeMillis()
            touching = down
        }
    }

    /** Plays [name] on [who] as soon as it can, for pictures and tests. */
    fun cue(who: Int, name: String) {
        cued[who] = name
        wait[who] = 0f
    }

    /** Keeps [who] still, for pictures of the other icon. */
    fun hold(who: Int) {
        wait[who] = 1e9f
    }

    fun reset() {
        owner = -1
        wait[0] = 2.2f
        wait[1] = 3.4f
        last[0] = ""
        last[1] = ""
        cued[0] = null
        cued[1] = null
        touching = false
        lastTouch = Long.MIN_VALUE / 2
    }

    /**
     * Waits, on timers alone, until it's [who]'s turn, and returns the move to play. [pool] is the
     * moves that fit now (none while its icon can't idle), [ready] whether no main move runs.
     */
    suspend fun awaitTurn(who: Int, on: () -> Boolean, ready: () -> Boolean, pool: () -> List<String>): String {
        while (true) {
            val moves = pool()
            val free = on() && !quiet && moves.isNotEmpty()
            when {
                !free || !ready() -> {
                    wait[who] = maxOf(wait[who], 1.4f)
                    delay(300)
                }
                owner >= 0 -> delay(300)
                else -> {
                    val step = min(wait[who], 0.3f)
                    if (step > 0f) delay((step * 1000).toLong())
                    if (owner >= 0 || !on() || quiet || !ready()) continue
                    wait[who] -= step
                    if (wait[who] <= 0.0001f) {
                        val cue = cued[who]?.takeIf { it in moves }
                        cued[who] = null
                        val choice = cue ?: moves.filter { it != last[who] }.ifEmpty { moves }.let { it[min(it.size - 1, (random() * it.size).toInt())] }
                        owner = who
                        last[who] = choice
                        return choice
                    }
                }
            }
        }
    }

    /** [who]'s move is over: it waits a while, and the other icon waits at least a little. */
    fun end(who: Int) {
        if (owner == who) owner = -1
        wait[who] = gap()
        val other = 1 - who
        wait[other] = maxOf(wait[other], hush())
    }

    // ---- the lab's little curves, in seconds
    fun up(t: Float, a: Float, b: Float) = smooth((t - a) / (b - a))
    fun hill(t: Float, a: Float, d: Float): Float { val p = (t - a) / d; return if (p > 0f && p < 1f) sin(PI.toFloat() * p).pow(2) else 0f }
    fun ring(t: Float, a: Float, f: Float = 3f, z: Float = 8f) = if (t < a) 0f else exp(-z * (t - a)) * sin(2f * PI.toFloat() * f * (t - a))
    fun drop(t: Float, a: Float, f: Float = 2.8f, z: Float = 8f) = if (t < a) 1f else exp(-z * (t - a)) * cos(2f * PI.toFloat() * f * (t - a))
    fun near(a: Float, n: Float) = floor(a / n + 0.5f) * n
    fun melt(name: String) = when (name) { "chase" -> 0.26f; "spin" -> 0.18f; else -> 0.15f }
}

/** What an idle move adds to the corner mark: offsets per dot in mark units, stretch, order, the arrow's pull. */
internal class CornerPose(
    val o: Array<Offset2>, val k: FloatArray, val a: FloatArray, val ord: String,
    val ax: Float, val ak: Float, val whip: Float,
) {
    companion object {
        val CALM = CornerPose(Array(3) { Offset2(0f, 0f) }, FloatArray(3), FloatArray(3), "012", 0f, 0f, 0f)
    }
}

internal data class Offset2(val x: Float, val y: Float)

/** One idle move on the corner, as the lab plays it, with its own squash and stretch from speed. */
internal class CornerIdle(val name: String) {
    private val D = 0.7071f
    var t = 0f
        private set
    private var out = -1f
    private var off = 0f
    private var perm = false
    private val bx = FloatArray(4) { Float.NaN }
    private val by = FloatArray(4)
    private val bv = FloatArray(4)
    private var ak = 0f
    var pose = CornerPose.CALM
        private set

    val dur get() = DURS.getValue(name)
    private val over get() = out > Idles.melt(name) || (t >= dur && out < 0f)
    /** Over, and its stretch has settled. */
    val done get() = over && pose.k.all { abs(it) < 0.002f } && abs(ak) < 0.002f && bv.all { abs(it) < 0.02f }
    val melting get() = out >= 0f

    /** Lets go of the move: it melts away in a moment, turns unwinding the short way. */
    fun melt() {
        if (out >= 0f || over) return
        out = 0f
        if (name == "roll") off = -Idles.near(rollTurn(t), 360f)
        if (name == "leap" && t > 0.44f) {
            perm = true
            pose = CornerPose(pose.o, floatArrayOf(pose.k[1], pose.k[2], pose.k[0]), floatArrayOf(pose.a[1], pose.a[2], pose.a[0]), pose.ord, pose.ax, pose.ak, pose.whip)
        }
    }

    private fun weight() = if (out < 0f) 1f else 1f - smooth(out / Idles.melt(name))

    fun step(dt0: Float) {
        val dt = min(0.05f, dt0)
        if (!over) {
            t += dt
            if (out >= 0f) out += dt
        }
        val live = !over
        val w = weight()
        var o = Array(3) { Offset2(0f, 0f) }
        var ord = "012"
        var ax = 0f
        var sq = 0f
        if (live) when (name) {
            "sling", "flick" -> { ax = arrowAx(name, t) * w; sq = squeeze(name, t) * w }
            "roll" -> o = roll(t, if (out < 0f) 1f else w, if (out < 0f) 0f else off)
            else -> {
                var p = dots(name, t)
                if (perm) p = arrayOf(Offset2(p[1].x - 39f, p[1].y - 39f), Offset2(p[2].x - 39f, p[2].y - 39f), Offset2(p[0].x + 78f, p[0].y + 78f))
                else if (name == "leap" && t > 0.44f) ord = "120"
                o = Array(3) { Offset2(p[it].x * w, p[it].y * w) }
            }
        }
        val M = CornerMark.M
        val po = Array(3) { Offset2(o[it].x * M, o[it].y * M) }
        val pa = pose.a.copyOf()
        val pk = FloatArray(3)
        var whip = 0f
        var akOut = 0f
        for (i in 0..3) {
            val x = if (i < 3) po[i].x else ax * M
            val y = if (i < 3) po[i].y else 0f
            var k = if (i < 3) pose.k[i] else ak
            if (dt > 0f) {
                var sp = 0f
                if (!bx[i].isNaN()) {
                    val vx = (x - bx[i]) / dt
                    val vy = (y - by[i]) / dt
                    sp = hypot(vx, vy)
                    if (i < 3 && sp > 9f) pa[i] = atan2(vy, vx)
                }
                val goal = min(0.3f, 0.0052f * sp) * ArcFeel.SQUASH / 1.4f
                val wv = 2f * PI.toFloat() / 0.17f
                val h = dt / 6f
                repeat(6) {
                    bv[i] += (wv * wv * (goal - k) - 2f * 0.4f * wv * bv[i]) * h
                    k += bv[i] * h
                }
                if (sp == 0f && abs(k) < 0.002f && abs(bv[i]) < 0.02f) {
                    k = 0f
                    bv[i] = 0f
                    if (i < 3) pa[i] = 0f
                }
                bx[i] = x
                by[i] = y
            }
            if (i < 3) pk[i] = cl(k, -0.35f, 0.42f) else {
                ak = k
                akOut = cl(k, -0.2f, 0.34f) + sq
                whip = cl(k * 2.6f, 0f, 1f)
            }
        }
        pose = CornerPose(po, pk, pa, ord, ax * M, akOut, whip)
    }

    companion object {
        val DURS = mapOf("ripple" to 1.45f, "leap" to 1.3f, "bump" to 1.7f, "tug" to 1.95f, "roll" to 1.5f, "sling" to 1.55f, "flick" to 1.35f)

        /** The moves for the menu as it is: closed, one ring open, or a ring deeper (the arrow). */
        fun pool(level: Int) = when (level) { 0 -> listOf("ripple", "leap", "bump"); 1 -> listOf("tug", "roll"); else -> listOf("sling", "flick") }

        private fun up(t: Float, a: Float, b: Float) = Idles.up(t, a, b)
        private fun hill(t: Float, a: Float, d: Float) = Idles.hill(t, a, d)
        private fun ring(t: Float, a: Float, f: Float = 3f, z: Float = 8f) = Idles.ring(t, a, f, z)
        private fun drop(t: Float, a: Float, f: Float = 2.8f, z: Float = 8f) = Idles.drop(t, a, f, z)

        fun rollTurn(t: Float) = when {
            t < 0.2f -> 18f * up(t, 0f, 0.2f)
            t < 0.92f -> lerpF(18f, -374f, soft(cl((t - 0.2f) / 0.72f)))
            else -> -360f - 14f * drop(t, 0.92f, 2.3f, 7f)
        }

        fun roll(t: Float, w: Float = 1f, off: Float = 0f): Array<Offset2> {
            val a = (rollTurn(t) + off) * w * PI.toFloat() / 180f
            val g = 1f + 0.16f * hill(t, 0.2f, 0.72f) * w
            val home = arrayOf(Offset2(0f, -39f), Offset2(38.5f, 24f), Offset2(-38.5f, 24f))
            return Array(3) {
                val (x, y) = home[it]
                val yy = y - 3f
                Offset2((x * cos(a) - yy * sin(a)) * g - x, (x * sin(a) + yy * cos(a)) * g + 3f - y)
            }
        }

        fun dots(name: String, t: Float): Array<Offset2> {
            val D = 0.7071f
            return when (name) {
                // A hump runs through the stack from back to front, like a caterpillar taking a step.
                "ripple" -> Array(3) { i ->
                    val a = 0.24f + i * 0.15f
                    val n = 36f * hill(t, a, 0.44f) - 9f * ring(t, a + 0.42f, 2.6f, 8f)
                    val g = (i - 1) * 13f * up(t, 0f, 0.24f) * (1f - up(t, a, a + 0.3f)) - 9f * hill(t, a, 0.4f)
                    Offset2(n * D + g * D, -n * D + g * D)
                }
                // The back dot crouches, leaps over the others and lands in front; they shuffle back.
                "leap" -> {
                    val c = 13f * up(t, 0f, 0.2f) * (1f - up(t, 0.2f, 0.27f))
                    val p = cl((t - 0.22f) / 0.46f)
                    val e = lerpF(p, smooth(p), 0.6f)
                    val b = 1f - e
                    fun bz(k0: Float, k1: Float) = b * b * b * 39f + 3f * b * b * e * k0 + 3f * b * e * e * k1 - e * e * e * 39f
                    val hit = 12f * ring(t, 0.68f, 3f, 7f)
                    val s1 = 39f * up(t, 0.32f, 0.6f) + 7f * ring(t, 0.72f, 3f, 8f)
                    val s2 = 39f * up(t, 0.4f, 0.68f) + 11f * ring(t, 0.68f, 3f, 7f)
                    arrayOf(Offset2(bz(128f, -2f) - 39f + c * D - hit * D, bz(2f, -128f) - 39f + c * D - hit * D), Offset2(s1, s1), Offset2(s2, s2))
                }
                // Newton's cradle: the back dot swings out and hits, the front one flies off and back.
                "bump" -> {
                    val a = if (t < 0.36f) 40f * up(t, 0f, 0.36f) else if (t < 0.47f) 40f * (1f - ((t - 0.36f) / 0.11f).pow(2)) else 0f
                    val f = if (t > 0.47f && t < 0.87f) 44f * sin(PI.toFloat() * (t - 0.47f) / 0.4f) else 0f
                    val g = if (t > 0.87f && t < 1.17f) 22f * sin(PI.toFloat() * (t - 0.87f) / 0.3f) else 0f
                    val h = if (t > 1.17f) 9f * ring(t, 1.17f, 2.6f, 8f) else 0f
                    val m = -7f * ring(t, 0.47f, 4f, 12f) + 6f * ring(t, 0.87f, 4f, 12f)
                    arrayOf(Offset2((a + g) * D, (a + g) * D), Offset2(m * D, m * D), Offset2((-f - h) * D, (-f - h) * D))
                }
                // Chain links: the purple ring pulls up and drags the others, then the white ones pull apart.
                "tug" -> {
                    val p = if (t < 0.38f) up(t, 0f, 0.38f) else drop(t, 0.38f)
                    val l = if (t < 0.46f) up(t, 0.1f, 0.46f) else drop(t, 0.44f)
                    val q = if (t < 1.08f) up(t, 0.74f, 1.08f) else drop(t, 1.08f)
                    val v = if (t < 1.14f) up(t, 0.84f, 1.14f) else drop(t, 1.12f)
                    arrayOf(Offset2(0f, -34f * p + 20f * v), Offset2(-14f * l + 30f * q, -15f * l + 9f * q), Offset2(14f * l - 30f * q, -15f * l + 9f * q))
                }
                else -> Array(3) { Offset2(0f, 0f) }
            }
        }

        /** The arrow pulled back like a slingshot and let go, or two quick flicks. */
        fun arrowAx(name: String, t: Float) = if (name == "sling") when {
            t < 0.62f -> 27f * up(t, 0f, 0.5f) + 1.3f * sin(t * 62f) * hill(t, 0.36f, 0.34f)
            t < 0.72f -> 27f - 63f * ((t - 0.62f) / 0.1f).pow(1.6f)
            else -> -36f * drop(t, 0.72f, 2.5f, 6.5f)
        } else when {
            t < 0.2f -> 15f * up(t, 0f, 0.2f)
            t < 0.29f -> 15f - 41f * ((t - 0.2f) / 0.09f).pow(1.5f)
            t < 0.52f -> -26f + 38f * up(t, 0.29f, 0.52f)
            t < 0.61f -> 12f - 32f * ((t - 0.52f) / 0.09f).pow(1.5f)
            else -> -20f * drop(t, 0.61f, 2.6f, 7f)
        }

        fun squeeze(name: String, t: Float) = if (name == "sling") {
            if (t < 0.62f) -0.2f * up(t, 0f, 0.5f) else -0.2f * (1f - up(t, 0.62f, 0.68f))
        } else -0.12f * hill(t, 0f, 0.3f) - 0.1f * hill(t, 0.36f, 0.24f)
    }
}

/** One small star's idle pose: offset and turn in video pixels and degrees, stretch, and comet tail. */
internal class SmallPose(val x: Float = 0f, val y: Float = 0f, val q: Float = 0f, val k: Float = 0f, val a: Float = 0f, val tail: Float = 0f, val at: Float = 0f, val r: Float = 80f)

/** What an idle move adds to the sparkle. */
internal class StarPose(
    val sx: Float = 1f, val sy: Float = 1f, val foot: Float = 0f, val lean: Float = 0f, val rot: Float = 0f,
    val c: Float = 0f, val g: Float = 0f, val s: List<SmallPose> = listOf(SmallPose(), SmallPose()),
) {
    companion object { val STILL = StarPose() }
}

/** One idle move on the sparkle, as the lab plays it. */
internal class StarIdle(val name: String) {
    var t = 0f
        private set
    private var out = -1f
    private var off = floatArrayOf(0f, 0f)
    var pose = StarPose.STILL
        private set

    val dur get() = DURS.getValue(name)
    val done get() = out > Idles.melt(name) || (t >= dur && out < 0f)
    val melting get() = out >= 0f

    /**
     * Lets go of the move: it melts away in a moment, turns unwinding the short way. Both small
     * stars unwind by the same turn, so they never cross on the way home (in the lab they could).
     */
    fun melt() {
        if (out >= 0f || done) return
        out = 0f
        if (name == "spin") off[0] = -Idles.near(spinTurn(t), 90f)
        if (name == "chase") {
            val mid = (chaseTurn(0, t) + chaseTurn(1, t)) / 2f
            val n = -Idles.near(mid, 360f)
            off = floatArrayOf(n, n)
        }
    }

    fun step(dt0: Float) {
        val dt = min(0.05f, dt0)
        if (done) { pose = StarPose.STILL; return }
        t += dt
        if (out >= 0f) out += dt
        if (done) { pose = StarPose.STILL; return }
        val w = if (out < 0f) 1f else 1f - smooth(out / Idles.melt(name))
        pose = at(name, t, w, if (out < 0f) floatArrayOf(0f, 0f) else off)
    }

    companion object {
        val DURS = mapOf("chase" to 2.35f, "yawn" to 2.5f, "spin" to 1.7f)
        val POOL = listOf("chase", "yawn", "spin")
        private val HOME = arrayOf(67f to -45f, 67f to 35f)
        private val BASE = HOME.map { (x, y) -> hypot(x, y) to atan2(y, x) * 180f / PI.toFloat() }

        private fun up(t: Float, a: Float, b: Float) = Idles.up(t, a, b)
        private fun hill(t: Float, a: Float, d: Float) = Idles.hill(t, a, d)
        private fun ring(t: Float, a: Float, f: Float = 3f, z: Float = 8f) = Idles.ring(t, a, f, z)
        private fun drop(t: Float, a: Float, f: Float = 2.8f, z: Float = 8f) = Idles.drop(t, a, f, z)
        private fun rad(d: Float) = d * PI.toFloat() / 180f

        fun chaseTurn(i: Int, t: Float): Float {
            val a = if (i == 1) 0.34f else 0.14f
            val b = if (i == 1) 1.72f else 1.78f
            return if (t < a) 11f * up(t, 0f, a) else if (t < b) lerpF(11f, -368f, soft((t - a) / (b - a))) else -360f - 8f * drop(t, b, 2.2f, 6.5f)
        }

        fun spinTurn(t: Float) = if (t < 0.3f) 32f * up(t, 0f, 0.3f) else if (t < 0.92f) lerpF(32f, -376f, soft((t - 0.3f) / 0.62f)) else -360f - 16f * drop(t, 0.92f, 2.3f, 6.5f)

        fun at(name: String, t: Float, w: Float, off: FloatArray): StarPose = when (name) {
            // The small stars race once around the big one with comet tails; the second nearly catches the first.
            "chase" -> {
                val s = (0..1).map { i ->
                    val (br, ba) = BASE[i]
                    val v = chaseTurn(i, t)
                    val sp = (chaseTurn(i, t + 0.01f) - chaseTurn(i, t - 0.01f)) / 0.02f
                    val at = ba + (v + off[i]) * w
                    val r = br + 7f * hill(t, 0.3f, 1.4f) * w
                    val R = rad(at)
                    SmallPose(r * cos(R) - HOME[i].first, r * sin(R) - HOME[i].second, v * w, cl(abs(sp) / 1500f, 0f, 0.3f) * w, at + 90f, cl(abs(sp) * 0.17f, 0f, 78f) * w, at, r)
                }
                val on = hill(t, 0.25f, 1.5f) * w
                val a = rad(s[0].at)
                val sy = 1f + 0.07f * on * cos(2f * a)
                StarPose(sx = 1f / sy, sy = sy, lean = 9f * on * sin(a + 0.6f), s = s)
            }
            // A long slow stretch up, a shiver at the top, then everything flops and wobbles.
            "yawn" -> {
                val u = up(t, 0.16f, 1f) * (1f - up(t, 1.42f, 1.56f))
                val f = if (t > 1.5f) ring(t, 1.5f, 2f, 5f) else 0f
                val c = hill(t, 0f, 0.3f)
                val sh = 0.016f * sin(t * 75f) * hill(t, 0.9f, 0.6f)
                val s = (0..1).map { i ->
                    val v = up(t, 0.3f + i * 0.1f, 1.08f) * (1f - up(t, 1.5f + i * 0.07f, 1.68f + i * 0.07f))
                    val b = ring(t, 1.62f + i * 0.08f, 2.4f, 6f)
                    SmallPose((11f * v - 3f * b) * w, ((if (i == 1) 9f else -17f) * v + (if (i == 1) -7f else 10f) * b) * w, (if (i == 1) -14f else 14f) * v * w, (0.24f * v - 0.2f * b) * w, if (i == 1) 60f else -60f)
                }
                StarPose(
                    sx = 1f + (-0.2f * u + 0.06f * c + 0.22f * f) * w, sy = 1f + (0.34f * u - 0.08f * c - 0.26f * f + sh) * w,
                    lean = (-9f * u + 5f * f) * w, foot = -5f * u * w, s = s,
                )
            }
            // Winds up, whirls once, and a flash of teal and pink runs through it.
            else -> {
                val v = spinTurn(t)
                val sp = hill(t, 0.3f, 0.62f)
                val wind = up(t, 0f, 0.3f) * (1f - up(t, 0.3f, 0.42f))
                val z = 1f + (-0.13f * wind + 0.16f * sp - 0.1f * ring(t, 0.94f, 2.4f, 7f)) * w
                val s = (0..1).map { i ->
                    val (br, ba) = BASE[i]
                    val g = hill(t, 0.34f + i * 0.05f, 0.66f)
                    val A = ba + (-26f * g + 8f * ring(t, 1f + i * 0.05f, 2.4f, 7f)) * w
                    val r = br + 15f * g * w
                    val R = rad(A)
                    SmallPose(r * cos(R) - HOME[i].first, r * sin(R) - HOME[i].second, -180f * up(t, 0.36f + i * 0.05f, 0.98f + i * 0.05f) * w, 0.26f * g * w, A + 90f, 48f * g * w, A, r)
                }
                StarPose(
                    sx = z, sy = z, rot = (v + off[0]) * w,
                    c = up(t, 0.28f, 0.5f) * (1f - up(t, 0.95f, 1.45f)) * w, g = 0.8f * up(t, 0.32f, 0.6f) * (1f - up(t, 0.85f, 1.4f)) * w, s = s,
                )
            }
        }
    }
}
