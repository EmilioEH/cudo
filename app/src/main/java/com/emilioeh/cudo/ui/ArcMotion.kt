package com.emilioeh.cudo.ui

import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * The corner menu's motion, ported from the motion lab Emilio tuned and approved
 * (plans/arc-motion-lab/index.html). Values move by tweens (eased over a time) or springs
 * (physics), with his settings: speed 1.0, bounce 1.0, corner icon speed 0.8, squash 1.4.
 * The corner mark's geometry is in the lab's units; the menu scales it to the corner's size.
 */

/** Soft start, soft settle: the lab's cubic in-out. */
internal val inOut: (Float) -> Float = { p -> if (p < 0.5f) 4f * p * p * p else 1f - (-2f * p + 2f).pow(3) / 2f }
internal val easeIn: (Float) -> Float = { p -> p * p * p }
internal val easeOut: (Float) -> Float = { p -> 1f - (1f - p).pow(3) }
internal val popCurve: (Float) -> Float = { p -> sin(PI.toFloat() * p) }

internal fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun cl(x: Float, a: Float = 0f, b: Float = 1f) = min(b, max(a, x))

/** The settings Emilio picked in the lab. */
internal object ArcFeel {
    const val SPEED = 1.0f
    const val BOUNCE = 1.0f
    /** How fast the corner mark moves compared with the rest: the discs, the gather, the rope, the barb. */
    const val CORNER_SPEED = 0.8f
    const val SQUASH = 1.4f
}

/** Tweens and springs on named values, stepped once a frame. */
internal class ArcMotion {
    private val values = HashMap<String, MutableFloatState>()
    private val velocity = HashMap<String, Float>()
    private val prev = HashMap<String, Float>()
    /** How fast each value moved last frame, for squash and stretch. */
    private val moved = HashMap<String, Float>()
    private val anims = ArrayList<Anim>()
    /** True while anything moves; the menu runs frames only then. */
    var running by mutableStateOf(false)
        private set
    /** When set, every move jumps straight to its end (the phone's "Remove animations"). */
    var instant = false

    private class Anim(
        val key: String,
        val to: Float,
        val delayMs: Float,
        val spring: Boolean,
        val durMs: Float = 0f,
        val ease: (Float) -> Float = inOut,
        val stiff: Float = 1f,
        val zf: Float = 1f,
        val zmin: Float = 0f,
    ) {
        var t0 = -1f
        var from = Float.NaN
    }

    private fun state(key: String) = values.getOrPut(key) { mutableFloatStateOf(0f) }
    operator fun get(key: String): Float = state(key).floatValue
    fun velocityOf(key: String): Float = moved[key] ?: 0f
    fun set(key: String, v: Float) {
        anims.removeAll { it.key == key }
        state(key).floatValue = v
        velocity[key] = 0f
        prev[key] = v
    }

    private val k get() = 1f / ArcFeel.SPEED

    private fun add(a: Anim) {
        anims.removeAll { it.key == a.key }
        if (instant) {
            state(a.key).floatValue = a.to
            velocity[a.key] = 0f
            return
        }
        anims += a
        running = true
    }

    /** A tween, as the lab's tw(). */
    fun tw(key: String, to: Float, dur: Float, delay: Float = 0f, ease: (Float) -> Float = inOut) =
        add(Anim(key, to, delay * k, spring = false, durMs = dur * k, ease = ease))

    /** A spring, as the lab's sp(). */
    fun sp(key: String, to: Float, delay: Float = 0f, stiff: Float = 1f, zf: Float = 1f, zmin: Float = 0f) =
        add(Anim(key, to, delay * k, spring = true, stiff = stiff, zf = zf, zmin = zmin))

    /** The corner mark's spring and tween: at the corner icon speed. */
    fun msp(key: String, to: Float, delay: Float = 0f, stiff: Float = 1f, zf: Float = 1f, zmin: Float = 0f) =
        sp(key, to, delay / ArcFeel.CORNER_SPEED, stiff * ArcFeel.CORNER_SPEED, zf, zmin)

    fun mtw(key: String, to: Float, dur: Float, delay: Float = 0f, ease: (Float) -> Float = inOut) =
        tw(key, to, dur / ArcFeel.CORNER_SPEED, delay / ArcFeel.CORNER_SPEED, ease)

    /** One frame at [nowMs]; [dtS] is the time since the last frame, in seconds. */
    fun step(nowMs: Float, dtS: Float) {
        val dt = min(0.05f, dtS)
        val done = ArrayList<Anim>()
        for (a in anims) {
            if (a.t0 < 0f) a.t0 = nowMs
            val t = nowMs - a.t0 - a.delayMs
            if (t < 0f) continue
            val s = state(a.key)
            if (a.spring) {
                val w = 2f * PI.toFloat() / (0.42f / (ArcFeel.SPEED * a.stiff))
                val z = max(lerpF(1f, 0.32f, ArcFeel.BOUNCE) * a.zf, a.zmin)
                var x = s.floatValue
                var v = velocity[a.key] ?: 0f
                val h = dt / 4f
                repeat(4) {
                    val acc = -w * w * (x - a.to) - 2f * z * w * v
                    v += acc * h
                    x += v * h
                }
                if (abs(x - a.to) < 0.0008f && abs(v) < 0.01f) {
                    s.floatValue = a.to
                    velocity[a.key] = 0f
                    done += a
                } else {
                    s.floatValue = x
                    velocity[a.key] = v
                }
            } else {
                if (a.from.isNaN()) {
                    a.from = s.floatValue
                    velocity[a.key] = 0f
                }
                val p = min(1f, t / max(1f, a.durMs))
                s.floatValue = a.from + (a.to - a.from) * a.ease(p)
                if (p >= 1f) done += a
            }
        }
        anims.removeAll(done.toSet())
        for ((key, s) in values) {
            val now = s.floatValue
            moved[key] = if (dt > 0f) (now - (prev[key] ?: now)) / dt else 0f
            prev[key] = now
        }
        if (anims.isEmpty()) {
            for (key in values.keys) moved[key] = 0f
            running = false
        }
    }
}

/**
 * The rope that becomes the back arrow: a trail the tip travels (the circle, a swing right, the
 * shaft leftward, then up to the head's tip); the rope is the stretch of trail between its tail
 * and its tip. In the lab's units, centred on the corner mark.
 */
internal object Rope {
    val trail: List<FloatArray>
    val lengths: FloatArray
    val circle: Float
    val end: Float
    val arrow: Float

    private fun bez(ctrl: List<FloatArray>, n: Int = 30): List<FloatArray> = (0..n).map { i ->
        val t = i / n.toFloat()
        var p = ctrl.map { it.copyOf() }
        while (p.size > 1) p = p.drop(1).mapIndexed { j, c -> floatArrayOf(lerpF(p[j][0], c[0], t), lerpF(p[j][1], c[1], t)) }
        p[0]
    }

    init {
        val tr = ArrayList<FloatArray>()
        val r = 8.4f
        for (i in 0..72) {
            val a = (-58f - 360f + i * 5f) * PI.toFloat() / 180f
            tr += floatArrayOf(r * cos(a), r * sin(a))
        }
        val p0 = tr.last()
        bez(listOf(p0, floatArrayOf(10f, -3.6f), floatArrayOf(18.5f, -0.8f), floatArrayOf(14f, -0.5f))).drop(1).forEach { tr += it }
        bez(listOf(floatArrayOf(14f, -0.5f), floatArrayOf(6f, -0.3f), floatArrayOf(-1f, 0f), floatArrayOf(-7f, 0.3f))).drop(1).forEach { tr += it }
        bez(listOf(floatArrayOf(-7f, 0.3f), floatArrayOf(-3f, -2.2f), floatArrayOf(1f, -5.2f), floatArrayOf(4.5f, -8.5f))).drop(1).forEach { tr += it }
        trail = tr
        val l = FloatArray(tr.size)
        for (i in 1 until tr.size) l[i] = l[i - 1] + hypot(tr[i][0] - tr[i - 1][0], tr[i][1] - tr[i - 1][1])
        lengths = l
        circle = l[72]
        end = l.last()
        arrow = end - l[72 + 30]
    }

    /** The point [d] along the trail; past the end it carries on straight. */
    fun at(d0: Float): FloatArray {
        if (d0 >= end) {
            val a = trail[trail.size - 2]
            val b = trail.last()
            val len = hypot(b[0] - a[0], b[1] - a[1])
            val e = d0 - end
            return floatArrayOf(b[0] + (b[0] - a[0]) / len * e, b[1] + (b[1] - a[1]) / len * e)
        }
        val d = max(0f, d0)
        var lo = 0
        var hi = lengths.size - 1
        while (hi - lo > 1) {
            val m = (lo + hi) ushr 1
            if (lengths[m] <= d) lo = m else hi = m
        }
        val span = lengths[hi] - lengths[lo]
        val f = if (span == 0f) 0f else (d - lengths[lo]) / span
        return floatArrayOf(lerpF(trail[lo][0], trail[hi][0], f), lerpF(trail[lo][1], trail[hi][1], f))
    }

    /** The rope's length limits: it stretches to 1.1 times the circle and squashes to 0.7 times the arrow. */
    fun ends(tl: Float, tp0: Float): Pair<Float, Float> {
        val tp = min(tp0, end + 2.5f)
        return cl(tl, tp - circle * 1.1f, tp - arrow * 0.7f) to tp
    }

    const val POINTS = 48
}
