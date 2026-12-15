package com.nxtwebxr.stickyfingers.game

import kotlin.math.exp
import kotlin.math.sqrt

/** The tuning, exactly as in the WebXR original (CFG at the top of game.js). Metres and seconds. */
object CFG {
    const val NZ = -.14f; const val LINE = .1f                              // where the nest is and where the tape is, from the middle of your table
    const val SHIFT = .04f; const val SPEED = .24f; const val GRACE = .16f  // while she watches: how far a hand may drift, how fast it may go, how long after her eyes open before either counts
    const val MOUTH = .14f; const val TOSS = .22f; const val LOST = .26f    // this close to your mouth an egg is eaten; let go this close, it is tossed in; a hand the headset loses this close was on its way there
    const val GRAB = .055f; const val CHEW = .26f; const val GULP = .3f     // reach of a pinch; seconds between crunches; from the last crunch to the swallow
    const val GAS = 3; const val WARN = 1.15f; const val COVER = .15f       // eggs to a big burp; how long you feel it coming; how close a hand must be to your mouth to hold it in
    const val FUSE = 5.5f; const val STUFF = 3                              // seconds a warmed hatcher gives you; how many eggs your mouth holds
    const val EGG_H = .0235f                                                // half the height of an egg
    val NEST = Vec3(0f, 0f, NZ)
}

/** eggs: plain, golden, rotten, hatchers. sleep/watch: seconds least..most. stir: the warning. fake: how often she dozes off only to look again. tail: seconds between sweeps (null = never). */
class Wave(val name: String, val eggs: IntArray, val sleep: ClosedFloatingPointRange<Float>, val watch: ClosedFloatingPointRange<Float>, val stir: Float, val fake: Float, val tail: ClosedFloatingPointRange<Float>?) {
    val eggCount get() = eggs.sum()
}

val WAVES = listOf(
    Wave("The nest", intArrayOf(6, 0, 0, 0), 3.4f..4.8f, 1.3f..2f, .95f, 0f, null),
    Wave("She laid more", intArrayOf(6, 1, 2, 1), 2.8f..4.2f, 1.4f..2.3f, .8f, .2f, 11f..15f),
    Wave("Both heads", intArrayOf(6, 2, 2, 2), 2.6f..4f, 1.4f..2.4f, .7f, .35f, 7f..10f),
)

// ── small maths, named as in the original so the rules read the same ──
internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun lerp(a: Vec3, b: Vec3, t: Float) = a + (b - a) * t
internal fun clamp(x: Float, a: Float, b: Float) = if (x < a) a else if (x > b) b else x
/** smoothstep from a to b; works downhill too (a > b). */
internal fun sm(a: Float, b: Float, x: Float): Float { val t = clamp((x - a) / (b - a), 0f, 1f); return t * t * (3 - 2 * t) }
/** frame-rate independent ease: how much of the way to go this frame. */
internal fun ease(dt: Float, rate: Float) = 1 - exp(-dt * rate)
internal fun Vec3.norm(fallback: Vec3 = Vec3(0f, 0f, -1f)): Vec3 { val l = len(); return if (l < 1e-6f) fallback else this * (1 / l) }
internal fun Vec3.up(dy: Float) = Vec3(x, y + dy, z)
internal fun Vec3.clampLen(max: Float): Vec3 { val l = len(); return if (l > max) this * (max / l) else this }
internal fun hypot(a: Float, b: Float) = sqrt(a * a + b * b)
/** where a sound sits between your ears: things on the table pan with their x. */
fun panOf(p: Vec3) = clamp(p.x * 2.5f, -1f, 1f)
/** the bowl of the nest: how high its floor is, r metres from the middle. */
fun floorY(r: Float): Float { val k = r / .122f; return .012f + k * k * .03f }

/** Three.js' CatmullRomCurve3 ('catmullrom', tension .5, open) sampled at [n] points evenly spaced along its length. */
internal fun catmullSpaced(pts: List<Vec3>, n: Int): List<Vec3> {
    val l = pts.size
    fun at(t: Float): Vec3 {
        val p = (l - 1) * t; var i = p.toInt(); var w = p - i
        if (i >= l - 1) { i = l - 2; w = 1f }
        val p0 = if (i > 0) pts[i - 1] else pts[0] + (pts[0] - pts[1]); val p1 = pts[i]; val p2 = pts[i + 1]
        val p3 = if (i + 2 < l) pts[i + 2] else pts[l - 1] + (pts[l - 1] - pts[l - 2])
        fun c(x0: Float, x1: Float, x2: Float, x3: Float): Float { val t0 = .5f * (x2 - x0); val t1 = .5f * (x3 - x1)
            return x1 + t0 * w + (-3 * x1 + 3 * x2 - 2 * t0 - t1) * w * w + (2 * x1 - 2 * x2 + t0 + t1) * w * w * w }
        return Vec3(c(p0.x, p1.x, p2.x, p3.x), c(p0.y, p1.y, p2.y, p3.y), c(p0.z, p1.z, p2.z, p3.z))
    }
    val dense = List(601) { at(it / 600f) }; val cum = FloatArray(601)
    for (i in 1..600) cum[i] = cum[i - 1] + dense[i].dist(dense[i - 1])
    var j = 0
    return List(n) { k -> val want = cum[600] * k / (n - 1); while (j < 599 && cum[j + 1] < want) j++
        val seg = cum[j + 1] - cum[j]; lerp(dense[j], dense[j + 1], if (seg > 0) clamp((want - cum[j]) / seg, 0f, 1f) else 0f) }
}
