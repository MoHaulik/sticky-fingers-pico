package com.nxtwebxr.stickyfingers.gfx

import com.nxtwebxr.stickyfingers.game.Vec3
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The small maths the scene needs, named as in the WebXR original (core.js) so the ports read the same.
 * Everything is right-handed, +Y up, metres, like the PICO Spatial scene and like Three.js.
 */
typealias V = Vec3

const val PI = Math.PI.toFloat()
const val TAU = (Math.PI * 2).toFloat()

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
fun lerp(a: V, b: V, t: Float) = a + (b - a) * t
fun clamp(x: Float, a: Float, b: Float) = if (x < a) a else if (x > b) b else x
/** smoothstep from a to b; works downhill too (a > b). */
fun sm(a: Float, b: Float, x: Float): Float { val t = clamp((x - a) / (b - a), 0f, 1f); return t * t * (3 - 2 * t) }
/** frame-rate independent ease: how much of the way to go this frame. */
fun ease(dt: Float, rate: Float) = 1 - exp(-dt * rate)

fun V.cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
fun V.norm(fallback: V = V(0f, 1f, 0f)): V { val l = len(); return if (l < 1e-7f) fallback else this * (1 / l) }
fun V.up(dy: Float) = V(x, y + dy, z)
fun V.mul(o: V) = V(x * o.x, y * o.y, z * o.z)
fun V.finite() = x.isFinite() && y.isFinite() && z.isFinite()
fun V.sdk() = Vector3(x, y, z)
fun Vector3.v() = V(x, y, z)

val X_AXIS = V(1f, 0f, 0f); val Y_AXIS = V(0f, 1f, 0f); val Z_AXIS = V(0f, 0f, 1f); val ONE = V(1f, 1f, 1f)

/** A unit quaternion. */
class Q(val x: Float, val y: Float, val z: Float, val w: Float) {
    operator fun times(o: Q) = Q(
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w,
        w * o.w - x * o.x - y * o.y - z * o.z)
    fun rot(v: V): V { // v + 2w(q×v) + 2 q×(q×v)
        val tx = 2 * (y * v.z - z * v.y); val ty = 2 * (z * v.x - x * v.z); val tz = 2 * (x * v.y - y * v.x)
        return V(v.x + w * tx + (y * tz - z * ty), v.y + w * ty + (z * tx - x * tz), v.z + w * tz + (x * ty - y * tx))
    }
    fun inv() = Q(-x, -y, -z, w)
    fun sdk() = Quat(x, y, z, w)
    fun normalized(): Q { val l = sqrt(x * x + y * y + z * z + w * w); return if (l < 1e-9f) ID else Q(x / l, y / l, z / l, w / l) }

    companion object {
        val ID = Q(0f, 0f, 0f, 1f)
        fun of(q: Quat) = Q(q.x, q.y, q.z, q.w).normalized()
        fun axis(a: V, angle: Float): Q { val s = sin(angle / 2); return Q(a.x * s, a.y * s, a.z * s, cos(angle / 2)) }
        /** Three.js Euler, order XYZ. */
        fun euler(rx: Float, ry: Float, rz: Float) = axis(X_AXIS, rx) * axis(Y_AXIS, ry) * axis(Z_AXIS, rz)
        /** The shortest turn that takes unit vector a onto unit vector b. */
        fun fromTo(a: V, b: V): Q {
            val d = a.dot(b)
            if (d < -.999999f) { val o = (if (abs(a.x) > abs(a.z)) V(-a.y, a.x, 0f) else V(0f, -a.z, a.y)).norm(); return Q(o.x, o.y, o.z, 0f) }
            val c = a.cross(b); return Q(c.x, c.y, c.z, 1 + d).normalized()
        }
        /** +Z along [dir], +Y as near [up] as it can be: what Three's lookAt gives an object that is not a camera. */
        fun look(dir: V, up: V = Y_AXIS): Q {
            val z = dir.norm(Z_AXIS); var x = up.cross(z)
            if (x.dot(x) < 1e-8f) x = (if (abs(up.z) > .999f) V(1f, 0f, 0f) else V(up.x + .0001f, up.y, up.z + .0001f)).cross(z)
            x = x.norm(X_AXIS); val y = z.cross(x)
            return basis(x, y, z)
        }
        fun basis(x: V, y: V, z: V): Q {
            val m00 = x.x; val m11 = y.y; val m22 = z.z; val tr = m00 + m11 + m22
            return when {
                tr > 0 -> { val s = .5f / sqrt(tr + 1); Q((y.z - z.y) * s, (z.x - x.z) * s, (x.y - y.x) * s, .25f / s) }
                m00 > m11 && m00 > m22 -> { val s = 2 * sqrt(1 + m00 - m11 - m22); Q(.25f * s, (y.x + x.y) / s, (z.x + x.z) / s, (y.z - z.y) / s) }
                m11 > m22 -> { val s = 2 * sqrt(1 + m11 - m00 - m22); Q((y.x + x.y) / s, .25f * s, (z.y + y.z) / s, (z.x - x.z) / s) }
                else -> { val s = 2 * sqrt(1 + m22 - m00 - m11); Q((z.x + x.z) / s, (z.y + y.z) / s, .25f * s, (x.y - y.x) / s) }
            }.normalized()
        }
        fun slerp(a: Q, b0: Q, t: Float): Q {
            var d = a.x * b0.x + a.y * b0.y + a.z * b0.z + a.w * b0.w
            val b = if (d < 0) { d = -d; Q(-b0.x, -b0.y, -b0.z, -b0.w) } else b0
            if (d > .9995f) return Q(lerp(a.x, b.x, t), lerp(a.y, b.y, t), lerp(a.z, b.z, t), lerp(a.w, b.w, t)).normalized()
            val th = acos(d); val s = sin(th); val ka = sin((1 - t) * th) / s; val kb = sin(t * th) / s
            return Q(a.x * ka + b.x * kb, a.y * ka + b.y * kb, a.z * ka + b.z * kb, a.w * ka + b.w * kb)
        }
    }
}

/** A seeded stand-in for Math.random(), so the nest is woven the same way every time. */
class Rnd(seed: Long) {
    private val r = java.util.Random(seed)
    fun f() = r.nextFloat()
    fun f(a: Float, b: Float) = a + (b - a) * r.nextFloat()
    fun i(n: Int) = r.nextInt(n)
    fun <T> pick(l: List<T>) = l[r.nextInt(l.size)]
}

/** 0xRRGGBB (sRGB) as the SDK's colour. */
fun rgb(hex: Int, a: Float = 1f): com.pico.spatial.core.math.Color4 =
    com.pico.spatial.core.math.Color4.fromSRGBHex(String.format("%06X%02X", hex and 0xFFFFFF, (clamp(a, 0f, 1f) * 255).toInt()))
