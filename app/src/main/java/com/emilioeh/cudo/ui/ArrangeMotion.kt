package com.emilioeh.cudo.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.emilioeh.cudo.edit.BoardEditor
import com.emilioeh.cudo.model.Item
import com.emilioeh.cudo.model.ItemKind
import com.emilioeh.cudo.model.routeLines
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Arranged things on their way to their new places. Each piece chases a goal that glides along a
 * slight curve, on the arc's glide spring, a moment after the piece before it. It lifts off the
 * board a little and stretches by its real speed, so big things barely bend and small ones do.
 * What rides on a piece moves with it. The outlines step aside until everything has landed.
 */

/** How long a piece's goal takes to glide over, in ms. */
private const val GLIDE_MS = 340f

/** How long after the piece before it each piece leaves, in ms, and the most the last one waits. */
private const val STAGGER_MS = 24f
private const val MOST_WAIT_MS = 420f

/** Time for the spring to come to rest after the goal has arrived, in ms. */
private const val REST_MS = 520f

/** Slow at both ends: 0 to 1 along half a cosine. */
private fun soft(p: Float) = 0.5f - 0.5f * cos(PI.toFloat() * cl(p))

/** One item in flight: where it is now, and how it's stretched and lifted. */
class FlyPose(internal val from: Item, internal val to: Item, internal val lead: FlyPose?) {
    var x = from.x
        internal set
    var y = from.y
        internal set
    var rot = from.rotation
        internal set
    var w = from.w
        internal set
    var h = from.h
        internal set

    /** Stretch along [along] (radians): the log of how much longer it is that way. */
    var stretch = 0f
        internal set
    var along = 0f
        internal set

    /** How far it's off the board, 0 to 1. */
    var lift = 0f
        internal set

    /** The middle it stretches and lifts around: its own, or that of the piece it rides on. */
    val pivotX: Float get() = lead?.x ?: x
    val pivotY: Float get() = lead?.y ?: y

    internal var at = 0f
    internal var vx = 0f
    internal var vy = 0f
    internal var vr = 0f
    internal var vw = 0f
    internal var vh = 0f
    internal var vs = 0f

    /** The shortest way round to the new angle. */
    internal val turn = (((to.rotation - from.rotation) % 360f) + 540f) % 360f - 180f
}

/** Plays arranged items' moves. Time comes in from outside, so a test or a picture can hold any moment. */
class FlyStage {
    private val poses = LinkedHashMap<String, FlyPose>()
    private var now = 0f

    /** What was last sent, so the board can tell a new move from the one that's playing. */
    var sent: Any? = null
        private set

    /** Changes with every frame; reading it while drawing draws the next one. */
    var frame by mutableIntStateOf(0)
        private set

    /** How much the outlines of what's picked show, 0 to 1. */
    var outlines = 1f
        private set

    val busy: Boolean get() = poses.isNotEmpty() || outlines < 1f

    /** With the phone's animations off, things are simply there. */
    var calm = false

    /** Sends off a [flight] it hasn't seen yet to where [items] are. */
    fun follow(flight: BoardEditor.Flight?, items: List<Item>) {
        if (flight == null || calm || sent === flight) return
        send(flight, flight.from, items, flight.leads)
    }

    /** Starts the items that differ between [from] and [to] on their way. [leads] says what each one moves with. */
    fun send(key: Any, from: List<Item>, to: List<Item>, leads: Map<String, String>) {
        sent = key
        val was = from.associateBy { it.id }
        val old = HashMap(poses)
        poses.clear()
        val movers = to.filter { !it.isLine || leads[it.id] != null }.mapNotNull { b ->
            val a = was[b.id] ?: return@mapNotNull null
            val p = old[b.id]
            // Caught mid-air, it goes on from where it is.
            val start = if (p != null) a.copy(x = p.x, y = p.y, rotation = p.rot, w = p.w, h = p.h) else a
            if (start.x == b.x && start.y == b.y && start.rotation == b.rotation && start.w == b.w && start.h == b.h) null else start to b
        }
        val first = movers.filter { (_, b) -> (leads[b.id] ?: b.id) == b.id }.sortedWith(compareBy({ it.second.y }, { it.second.x }))
        val gap = min(STAGGER_MS, MOST_WAIT_MS / max(1, first.size))
        first.forEachIndexed { i, (a, b) ->
            poses[b.id] = FlyPose(a, b, null).also { p ->
                p.at = now + if (leads[b.id] == null) 0f else i * gap
                old[b.id]?.let { o ->
                    p.vx = o.vx; p.vy = o.vy; p.vr = o.vr; p.vw = o.vw; p.vh = o.vh; p.vs = o.vs
                    p.stretch = o.stretch
                    p.along = o.along
                }
            }
        }
        for ((a, b) in movers) {
            val lead = leads[b.id] ?: continue
            if (lead == b.id) continue
            val p = poses[lead] ?: continue
            poses[b.id] = FlyPose(a, b, p).also { it.at = p.at }
        }
    }

    /** Everything lands at once. */
    fun land() {
        poses.clear()
        outlines = 1f
        frame++
    }

    fun step(ms: Float, zoom: Float) {
        now += ms
        val late = poses.values.maxOfOrNull { it.at + GLIDE_MS + 60f - now } ?: 0f
        outlines = cl(outlines + if (late > 0f) -ms / 60f else ms / 160f)
        val gone = ArrayList<String>()
        for ((id, p) in poses) if (p.lead == null && fly(p, ms / 1000f, zoom)) gone += id
        for ((id, p) in poses) if (p.lead != null) {
            ride(p, p.lead)
            if (now - p.at > GLIDE_MS + REST_MS) gone += id
        }
        gone.forEach(poses::remove)
        frame++
    }

    /** Moves a piece on by [dt] seconds. True once it has landed. */
    private fun fly(p: FlyPose, dt: Float, zoom: Float): Boolean {
        val t = now - p.at
        if (t <= 0f) return false
        if (t > GLIDE_MS + REST_MS) return true
        val flat = p.to.kind == ItemKind.Frame
        val u = soft(t / GLIDE_MS)
        val dx = p.to.x - p.from.x
        val dy = p.to.y - p.from.y
        val d = hypot(dx, dy).coerceAtLeast(1f)
        val bow = if (flat) 0f else sin(PI.toFloat() * u) * min(26f, d * 0.13f)
        val gx = p.from.x + dx * u - dy / d * bow
        val gy = p.from.y + dy * u + dx / d * bow
        val gr = p.from.rotation + p.turn * u
        val gw = lerpF(p.from.w, p.to.w, u)
        val gh = lerpF(p.from.h, p.to.h, u)
        val k = 6
        val s = dt / k
        val om = 2f * PI.toFloat() / (GLIDE_MS * 0.00078f)
        // Frames follow without a bounce, so what's on them doesn't swim.
        val damp = 2f * (if (flat) 1f else 0.38f) * om
        repeat(k) {
            p.vx += (om * om * (gx - p.x) - damp * p.vx) * s; p.x += p.vx * s
            p.vy += (om * om * (gy - p.y) - damp * p.vy) * s; p.y += p.vy * s
            p.vr += (om * om * (gr - p.rot) - damp * p.vr) * s; p.rot += p.vr * s
            p.vw += (om * om * (gw - p.w) - damp * p.vw) * s; p.w += p.vw * s
            p.vh += (om * om * (gh - p.h) - damp * p.vh) * s; p.h += p.vh * s
        }
        if (flat) return false
        val speed = hypot(p.vx, p.vy) * zoom * 30f / max(40f, p.w * zoom)
        if (speed > 14f) p.along = atan2(p.vy, p.vx)
        val pull = min(0.215f, 0.0011f * speed) * 0.85f
        repeat(k) {
            p.vs += (1366f * (pull - p.stretch) - 2f * 0.34f * 37f * p.vs) * s
            p.stretch += p.vs * s
        }
        p.lift = cl(sin(PI.toFloat() * cl(t / (GLIDE_MS + 60f))))
        return false
    }

    /** Keeps what sits on a piece in its place there, turning with it. */
    private fun ride(p: FlyPose, on: FlyPose) {
        val turned = on.rot - on.from.rotation
        val a = Math.toRadians(turned.toDouble())
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        val dx = p.from.x - on.from.x
        val dy = p.from.y - on.from.y
        p.x = on.x + dx * c - dy * s
        p.y = on.y + dx * s + dy * c
        p.rot = p.from.rotation + turned
        p.stretch = on.stretch
        p.along = on.along
        p.lift = on.lift
    }

    /** [items] as they look right now, with arrows joined to where things are. */
    fun shown(items: List<Item>): List<Item> {
        if (poses.isEmpty()) return items
        var any = false
        val out = items.map { i ->
            val p = pose(i) ?: return@map i
            any = true
            i.copy(x = p.x, y = p.y, rotation = p.rot, w = p.w.coerceAtLeast(0f), h = p.h.coerceAtLeast(0f))
        }
        return if (any) routeLines(out) else items
    }

    /** The pose of an item in flight; null once something else has moved it. */
    private fun pose(i: Item): FlyPose? = poses[i.id]?.takeIf { it.to.x == i.x && it.to.y == i.y && it.to.w == i.w && it.to.h == i.h }

    /** How each item in flight is stretched and lifted, by id. */
    val flying: Map<String, FlyPose> get() = poses
}
