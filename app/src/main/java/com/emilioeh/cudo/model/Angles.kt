package com.emilioeh.cudo.model

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Standard angles that turning and drawing lines pull toward. */
object Angles {
    /** Within this many degrees of a multiple of 45, the angle snaps to it. */
    const val PULL_45 = 6f
    /** Within this many degrees of a multiple of 15, the angle snaps to it. */
    const val PULL_15 = 3f

    /** [deg] in 0 until 360, snapped to a standard angle when it's close to one. */
    fun snap(deg: Float): Float {
        val d = ((deg % 360f) + 360f) % 360f
        val n45 = (d / 45f).roundToInt() * 45f
        if (abs(d - n45) <= PULL_45) return n45 % 360f
        val n15 = (d / 15f).roundToInt() * 15f
        if (abs(d - n15) <= PULL_15) return n15 % 360f
        return d
    }

    /** The angle from ([ax], [ay]) to ([bx], [by]) in degrees, 0 pointing right, turning clockwise on screen. */
    fun of(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val d = Math.toDegrees(atan2((by - ay).toDouble(), (bx - ax).toDouble())).toFloat()
        return ((d % 360f) + 360f) % 360f
    }

    /** The end ([bx], [by]) moved around ([ax], [ay]) so the line between them sits at a standard angle when close to one. */
    fun snapEnd(ax: Float, ay: Float, bx: Float, by: Float): Pair<Float, Float> {
        val len = hypot(bx - ax, by - ay)
        if (len < 0.001f) return bx to by
        val a = of(ax, ay, bx, by)
        val s = snap(a)
        if (s == a) return bx to by
        val r = Math.toRadians(s.toDouble())
        return ax + (cos(r) * len).toFloat() to ay + (sin(r) * len).toFloat()
    }

    /** How an angle reads in the label beside the finger: a whole number of degrees, 0 to 359. */
    fun label(deg: Float): String = "${((deg.roundToInt() % 360) + 360) % 360}°"

    /** The angle of a line on screen as people read it: 0 flat, 90 straight up or down, never past 180. */
    fun lineLabel(deg: Float): String {
        val d = ((deg.roundToInt() % 180) + 180) % 180
        return "${if (d > 90) 180 - d else d}°"
    }
}
