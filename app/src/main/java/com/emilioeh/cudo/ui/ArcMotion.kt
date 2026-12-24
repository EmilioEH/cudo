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
/** The lab's soft(): half a cosine, for the eased springs' glide. */
internal val soft: (Float) -> Float = { p -> 0.5f - 0.5f * cos(PI.toFloat() * p) }
internal val linear: (Float) -> Float = { p -> p }
/** Wind up a little, then rush in faster and faster: the dots crashing into one ring. */
internal val rush: (Float) -> Float = { p -> if (p < 0.38f) -0.09f * sin(PI.toFloat() * p / 0.38f) else ((p - 0.38f) / 0.62f).pow(2.1f) }
internal fun smooth(t: Float): Float { val x = cl(t); return x * x * (3f - 2f * x) }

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

    /** True while any move is still under way (not counting what [keepAlive] keeps going). */
    val moving get() = anims.isNotEmpty()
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
        /** An eased spring: the goal glides over [durMs] with a soft start, the value follows on a spring. */
        val eased: Boolean = false,
        /** A kick: a push of speed at the start, then a spring back to [to]. */
        val push: Float = 0f,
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

    /** An eased spring, as the lab's ces(): times in ms as seen at the corner icon speed 0.8. */
    fun ces(key: String, to: Float, dur: Float, delay: Float = 0f) =
        add(Anim(key, to, delay * k, spring = true, durMs = dur * k, eased = true))

    /** A kick, as the lab's kick(): a sudden push, then a spring back to 0. */
    fun kick(key: String, push: Float, delay: Float = 0f, stiff: Float = 1.6f) =
        add(Anim(key, 0f, delay * k, spring = true, stiff = stiff, push = push))

    /** Keeps frames running while it says so, for motion worked out from other values (squash from speed). */
    var keepAlive: (() -> Boolean)? = null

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
                if (a.from.isNaN()) {
                    a.from = s.floatValue
                    if (a.push != 0f) velocity[a.key] = (velocity[a.key] ?: 0f) + a.push * ArcFeel.SPEED
                }
                val w = if (a.eased) 2f * PI.toFloat() / (max(1f, a.durMs) * 0.00078f) else 2f * PI.toFloat() / (0.42f / (ArcFeel.SPEED * a.stiff))
                val z = if (a.eased) lerpF(1f, 0.38f, ArcFeel.BOUNCE) else max(lerpF(1f, 0.32f, ArcFeel.BOUNCE) * a.zf, a.zmin)
                val goal = if (a.eased) lerpF(a.from, a.to, soft(cl(t / max(1f, a.durMs)))) else a.to
                var x = s.floatValue
                var v = velocity[a.key] ?: 0f
                val n = if (a.eased || a.push != 0f) 6 else 4
                val h = dt / n
                repeat(n) {
                    val acc = -w * w * (x - goal) - 2f * z * w * v
                    v += acc * h
                    x += v * h
                }
                val settled = if (a.eased || a.push != 0f) abs(x - a.to) < 0.0015f && abs(v) < 0.03f else abs(x - a.to) < 0.0008f && abs(v) < 0.01f
                if ((!a.eased || t > a.durMs) && settled) {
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
        if (anims.isEmpty() && keepAlive?.invoke() != true) {
            for (key in values.keys) moved[key] = 0f
            running = false
        }
    }
}
