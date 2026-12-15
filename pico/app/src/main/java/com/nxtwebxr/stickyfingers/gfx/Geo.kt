package com.nxtwebxr.stickyfingers.gfx

import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.core.math.Vector4
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A growable float array: geometry is built without boxing a single number. */
class FloatBuf(cap: Int = 256) {
    var a = FloatArray(cap); var n = 0
    fun add(v: Float) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v }
    fun add(x: Float, y: Float) { add(x); add(y) }
    fun add(x: Float, y: Float, z: Float) { add(x); add(y); add(z) }
    fun addAll(o: FloatBuf) { if (n + o.n > a.size) a = a.copyOf(max(a.size * 2, n + o.n)); System.arraycopy(o.a, 0, a, n, o.n); n += o.n }
    fun toArray() = a.copyOf(n)
    fun clear() { n = 0 }
}
class IntBuf(cap: Int = 256) {
    var a = IntArray(cap); var n = 0
    fun add(v: Int) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v }
    fun tri(i: Int, j: Int, k: Int) { add(i); add(j); add(k) }
    fun clear() { n = 0 }
}

/**
 * A triangle mesh under construction: positions, normals, uv, indices. The Three.js geometry helpers the original leans on
 * (LatheGeometry, SphereGeometry, CylinderGeometry, merge, translate/rotate/scale) are ported here with the same vertex order and winding.
 */
class Geo {
    val p = FloatBuf(); val nrm = FloatBuf(); val uv = FloatBuf(); val idx = IntBuf()
    val count get() = p.n / 3

    fun v(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, w: Float): Int { p.add(x, y, z); nrm.add(nx, ny, nz); uv.add(u, w); return count - 1 }
    fun v(pos: V, n: V, u: Float, w: Float) = v(pos.x, pos.y, pos.z, n.x, n.y, n.z, u, w)
    fun pos(i: Int) = V(p.a[i * 3], p.a[i * 3 + 1], p.a[i * 3 + 2])
    fun setPos(i: Int, x: Float, y: Float, z: Float) { p.a[i * 3] = x; p.a[i * 3 + 1] = y; p.a[i * 3 + 2] = z }
    fun setUv(i: Int, u: Float, w: Float) { uv.a[i * 2] = u; uv.a[i * 2 + 1] = w }

    /** Append another mesh (Three's mergeGeometries). */
    fun add(o: Geo): Geo { val base = count; p.addAll(o.p); nrm.addAll(o.nrm); uv.addAll(o.uv); for (i in 0 until o.idx.n) idx.add(o.idx.a[i] + base); return this }

    /** position = t + r·(s·p): scale, then turn, then move. Normals follow. */
    fun xf(t: V = V.ZERO, r: Q = Q.ID, s: V = ONE): Geo {
        for (i in 0 until count) {
            val q = r.rot(V(p.a[i * 3] * s.x, p.a[i * 3 + 1] * s.y, p.a[i * 3 + 2] * s.z)); setPos(i, q.x + t.x, q.y + t.y, q.z + t.z)
            val m = r.rot(V(nrm.a[i * 3] / s.x, nrm.a[i * 3 + 1] / s.y, nrm.a[i * 3 + 2] / s.z)).norm(); nrm.a[i * 3] = m.x; nrm.a[i * 3 + 1] = m.y; nrm.a[i * 3 + 2] = m.z
        }
        if (s.x * s.y * s.z < 0) flip()
        return this
    }
    /** The original's moved(geometry, x, y, z, rx, ry, rz, sx, sy, sz). */
    fun moved(x: Float, y: Float, z: Float, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f, sx: Float = 1f, sy: Float = 1f, sz: Float = 1f) = xf(V(x, y, z), Q.euler(rx, ry, rz), V(sx, sy, sz))
    fun rotX(a: Float) = xf(r = Q.axis(X_AXIS, a)); fun rotY(a: Float) = xf(r = Q.axis(Y_AXIS, a)); fun rotZ(a: Float) = xf(r = Q.axis(Z_AXIS, a))
    fun scale(x: Float, y: Float, z: Float) = xf(s = V(x, y, z)); fun translate(x: Float, y: Float, z: Float) = xf(t = V(x, y, z))
    fun flip(): Geo { var i = 0; while (i < idx.n) { val t = idx.a[i + 1]; idx.a[i + 1] = idx.a[i + 2]; idx.a[i + 2] = t; i += 3 }; return this }
    fun copy() = Geo().add(this)

    /** Smooth normals from the faces; vertices that share a place share a normal, so seams do not show. */
    fun computeNormals(weld: Boolean = true): Geo {
        val acc = FloatArray(p.n)
        var i = 0
        while (i < idx.n) {
            val a = idx.a[i]; val b = idx.a[i + 1]; val c = idx.a[i + 2]; val pa = pos(a); val n = (pos(b) - pa).cross(pos(c) - pa)
            for (k in intArrayOf(a, b, c)) { acc[k * 3] += n.x; acc[k * 3 + 1] += n.y; acc[k * 3 + 2] += n.z }
            i += 3
        }
        if (weld) {
            val seen = HashMap<Long, Int>()
            val sum = FloatArray(p.n)
            val first = IntArray(count)
            for (k in 0 until count) {
                val key = (Math.round(p.a[k * 3] * 20000f).toLong() and 0x1FFFFF) or ((Math.round(p.a[k * 3 + 1] * 20000f).toLong() and 0x1FFFFF) shl 21) or ((Math.round(p.a[k * 3 + 2] * 20000f).toLong() and 0x1FFFFF) shl 42)
                val f = seen.getOrPut(key) { k }; first[k] = f
                sum[f * 3] += acc[k * 3]; sum[f * 3 + 1] += acc[k * 3 + 1]; sum[f * 3 + 2] += acc[k * 3 + 2]
            }
            for (k in 0 until count) { val f = first[k]; acc[k * 3] = sum[f * 3]; acc[k * 3 + 1] = sum[f * 3 + 1]; acc[k * 3 + 2] = sum[f * 3 + 2] }
        }
        for (k in 0 until count) { val n = V(acc[k * 3], acc[k * 3 + 1], acc[k * 3 + 2]).norm(); nrm.a[k * 3] = n.x; nrm.a[k * 3 + 1] = n.y; nrm.a[k * 3 + 2] = n.z }
        return this
    }

    fun bounds(): BoundingBox {
        var x0 = 1e9f; var y0 = 1e9f; var z0 = 1e9f; var x1 = -1e9f; var y1 = -1e9f; var z1 = -1e9f
        for (i in 0 until count) { val x = p.a[i * 3]; val y = p.a[i * 3 + 1]; val z = p.a[i * 3 + 2]; x0 = min(x0, x); y0 = min(y0, y); z0 = min(z0, z); x1 = max(x1, x); y1 = max(y1, y); z1 = max(z1, z) }
        if (count == 0) return BoundingBox(Vector3(0f, 0f, 0f), Vector3(.001f, .001f, .001f))
        return BoundingBox(Vector3((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2), Vector3(max(.0005f, (x1 - x0) / 2), max(.0005f, (y1 - y0) / 2), max(.0005f, (z1 - z0) / 2)))
    }

    /** Per-vertex tangents (xyz + handedness) from the uv layout, for surfaces that carry a normal map. */
    private fun tangents(): List<Vector4> {
        val t = FloatArray(p.n)
        var i = 0
        while (i < idx.n) {
            val a = idx.a[i]; val b = idx.a[i + 1]; val c = idx.a[i + 2]
            val e1 = pos(b) - pos(a); val e2 = pos(c) - pos(a)
            val du1 = uv.a[b * 2] - uv.a[a * 2]; val dv1 = uv.a[b * 2 + 1] - uv.a[a * 2 + 1]; val du2 = uv.a[c * 2] - uv.a[a * 2]; val dv2 = uv.a[c * 2 + 1] - uv.a[a * 2 + 1]
            val det = du1 * dv2 - du2 * dv1
            if (kotlin.math.abs(det) > 1e-12f) { val tg = (e1 * dv2 - e2 * dv1) * (1 / det); for (k in intArrayOf(a, b, c)) { t[k * 3] += tg.x; t[k * 3 + 1] += tg.y; t[k * 3 + 2] += tg.z } }
            i += 3
        }
        return List(count) { k ->
            val n = V(nrm.a[k * 3], nrm.a[k * 3 + 1], nrm.a[k * 3 + 2]); var tg = V(t[k * 3], t[k * 3 + 1], t[k * 3 + 2]); tg = (tg - n * n.dot(tg))
            if (tg.dot(tg) < 1e-12f) tg = n.cross(if (kotlin.math.abs(n.y) < .9f) Y_AXIS else X_AXIS)
            tg = tg.norm(X_AXIS); Vector4(tg.x, tg.y, tg.z, 1f)
        }
    }

    fun model(withTangents: Boolean = false): MeshModel {
        if (idx.n == 0) { v(0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f); v(1e-5f, 0f, 0f, 0f, 1f, 0f, 0f, 0f); v(0f, 0f, 1e-5f, 0f, 1f, 0f, 0f, 0f); idx.tri(0, 1, 2) } // the SDK refuses an empty mesh
        val ind = ArrayList<Int>(idx.n)
        if (FLIP_WINDING) { var i = 0; while (i < idx.n) { ind.add(idx.a[i]); ind.add(idx.a[i + 2]); ind.add(idx.a[i + 1]); i += 3 } } else for (i in 0 until idx.n) ind.add(idx.a[i])
        val t = uv.toArray(); if (FLIP_V) { var i = 1; while (i < t.size) { t[i] = 1 - t[i]; i += 2 } }
        return MeshModel(Vector3.fromFloatArray(p.toArray()), ind, Vector3.fromFloatArray(nrm.toArray()), if (withTangents) tangents() else emptyList(), Vector2.fromFloatArray(t))
    }
    /** Names are made unique: the engine may keep resources by name. */
    fun mesh(name: String, withTangents: Boolean = false): MeshResource = MeshResource.createWithMeshModel(model(withTangents), bounds(), "sf_${name}_${serial++}")

    companion object {
        /** Every mesh here is wound counter-clockwise seen from outside, with v = 0 at the TOP row of its bitmap (as glTF has it).
         *  If on the headset everything looks inside out, or every texture upside down, these are the two switches. */
        const val FLIP_WINDING = false
        const val FLIP_V = false
        private var serial = 0

        /** Three's LatheGeometry: a profile of (radius, y) turned round the y axis. u runs round, v along the profile. */
        fun lathe(pts: List<Pair<Float, Float>>, seg: Int): Geo {
            val g = Geo(); val n = pts.size
            for (i in 0..seg) {
                val phi = i.toFloat() / seg * TAU; val s = sin(phi); val c = cos(phi)
                for (j in 0 until n) {
                    val (r, y) = pts[j]; val a = pts[max(0, j - 1)]; val b = pts[min(n - 1, j + 1)]; val dr = b.first - a.first; val dy = b.second - a.second
                    val nn = V(dy * s, -dr, dy * c).norm(V(s, 0f, c))
                    g.v(r * s, y, r * c, nn.x, nn.y, nn.z, i.toFloat() / seg, 1 - j / (n - 1f)) // v = 0 is the top row of the bitmap
                }
            }
            for (i in 0 until seg) for (j in 0 until n - 1) { val a = j + i * n; val b = a + n; val c = a + n + 1; val d = a + 1; g.idx.tri(a, b, d); g.idx.tri(c, d, b) }
            return g
        }
        /** Three's SphereGeometry, uv and all. */
        fun sphere(r: Float, ws: Int, hs: Int, phi0: Float = 0f, phiLen: Float = TAU, th0: Float = 0f, thLen: Float = PI): Geo {
            val g = Geo(); val thEnd = min(th0 + thLen, PI)
            for (iy in 0..hs) { val vv = iy.toFloat() / hs
                for (ix in 0..ws) { val u = ix.toFloat() / ws
                    val x = -cos(phi0 + u * phiLen) * sin(th0 + vv * thLen); val y = cos(th0 + vv * thLen); val z = sin(phi0 + u * phiLen) * sin(th0 + vv * thLen)
                    g.v(x * r, y * r, z * r, x, y, z, u, vv) } }
            for (iy in 0 until hs) for (ix in 0 until ws) { val a = iy * (ws + 1) + ix + 1; val b = iy * (ws + 1) + ix; val c = (iy + 1) * (ws + 1) + ix; val d = (iy + 1) * (ws + 1) + ix + 1
                if (iy != 0 || th0 > 0) g.idx.tri(a, b, d); if (iy != hs - 1 || thEnd < PI) g.idx.tri(b, c, d) }
            return g
        }
        /** A capped cylinder or cone along y, centred on the origin. */
        fun cyl(rTop: Float, rBot: Float, h: Float, seg: Int, caps: Boolean = true): Geo {
            val g = Geo(); val slope = (rBot - rTop) / h
            for (j in 0..1) for (i in 0..seg) { val a = i.toFloat() / seg * TAU; val s = sin(a); val c = cos(a); val r = if (j == 0) rTop else rBot; val n = V(s, slope, c).norm()
                g.v(r * s, if (j == 0) h / 2 else -h / 2, r * c, n.x, n.y, n.z, i.toFloat() / seg, j.toFloat()) }
            for (i in 0 until seg) { val a = i; val b = i + seg + 1; g.idx.tri(a, b, a + 1); g.idx.tri(b, b + 1, a + 1) }
            if (caps) for ((r, y, ny) in listOf(Triple(rTop, h / 2, 1f), Triple(rBot, -h / 2, -1f))) { if (r <= 1e-6f) continue
                val c0 = g.v(0f, y, 0f, 0f, ny, 0f, .5f, .5f); val first = g.count
                for (i in 0..seg) { val a = i.toFloat() / seg * TAU; g.v(r * sin(a), y, r * cos(a), 0f, ny, 0f, .5f + .5f * sin(a), .5f + .5f * cos(a)) }
                for (i in 0 until seg) if (ny > 0) g.idx.tri(c0, first + i, first + i + 1) else g.idx.tri(c0, first + i + 1, first + i) }
            return g
        }
        /** A flat disc in the xz plane facing up, with optional height by radius (the bowl of the nest). uv covers the disc once. */
        fun disc(r: Float, seg: Int, rings: Int, wobble: ((Int) -> Float)? = null, height: (Float) -> Float = { 0f }): Geo {
            val g = Geo(); g.v(0f, height(0f), 0f, 0f, 1f, 0f, .5f, .5f)
            for (k in 1..rings) for (i in 0..seg) { val a = i.toFloat() / seg * TAU; val rr = r * k / rings * (if (k == rings && wobble != null) wobble(i % seg) else 1f); val x = cos(a) * rr; val z = -sin(a) * rr
                g.v(x, height(rr), z, 0f, 1f, 0f, .5f + x / (2 * r), .5f + z / (2 * r)) }
            for (i in 0 until seg) g.idx.tri(0, 1 + i, 2 + i)
            for (k in 1 until rings) for (i in 0 until seg) { val a = 1 + (k - 1) * (seg + 1) + i; val b = a + seg + 1; g.idx.tri(a, b, a + 1); g.idx.tri(b, b + 1, a + 1) }
            return g.computeNormals()
        }
        /** A rectangle in the xz plane facing up (Three's PlaneGeometry turned flat). */
        fun quad(w: Float, d: Float): Geo { val g = Geo()
            g.v(-w / 2, 0f, -d / 2, 0f, 1f, 0f, 0f, 0f); g.v(w / 2, 0f, -d / 2, 0f, 1f, 0f, 1f, 0f); g.v(-w / 2, 0f, d / 2, 0f, 1f, 0f, 0f, 1f); g.v(w / 2, 0f, d / 2, 0f, 1f, 0f, 1f, 1f)
            g.idx.tri(0, 2, 1); g.idx.tri(2, 3, 1); return g }
        /** A flat ring facing +z (the teaching hairline). */
        fun ring(r0: Float, r1: Float, seg: Int): Geo { val g = Geo()
            for (i in 0..seg) { val a = i.toFloat() / seg * TAU; val c = cos(a); val s = sin(a); g.v(c * r0, s * r0, 0f, 0f, 0f, 1f, i.toFloat() / seg, 0f); g.v(c * r1, s * r1, 0f, 0f, 0f, 1f, i.toFloat() / seg, 1f) }
            for (i in 0 until seg) { val a = i * 2; g.idx.tri(a, a + 1, a + 3); g.idx.tri(a, a + 3, a + 2); g.idx.tri(a, a + 3, a + 1); g.idx.tri(a, a + 2, a + 3) } // both faces
            return g }
        /** A tube along a line of points (Three's TubeGeometry, open ended), with a round cap of triangles at each end. */
        fun tube(pts: List<V>, radius: (Float) -> Float, m: Int): Geo {
            val g = Geo(); val n = pts.size; var nPrev = Y_AXIS
            for (i in 0 until n) {
                val tn = (pts[min(n - 1, i + 1)] - pts[max(0, i - 1)]).norm(Z_AXIS)
                var nn = nPrev - tn * nPrev.dot(tn); if (nn.dot(nn) < 1e-6f) nn = tn.cross(X_AXIS); nn = nn.norm(); nPrev = nn; val b = nn.cross(tn); val r = radius(i / (n - 1f))
                for (j in 0..m) { val a = j.toFloat() / m * TAU; val o = nn * cos(a) + b * sin(a); g.v(pts[i] + o * r, o, j.toFloat() / m, i / (n - 1f)) }
            }
            for (i in 0 until n - 1) for (j in 0 until m) { val a = i * (m + 1) + j; val b = a + m + 1; g.idx.tri(a, b, a + 1); g.idx.tri(b, b + 1, a + 1) }
            return g
        }
        /** mother.js hornG: a tapered tube that sweeps back as it grows, growth rings round it. Points +y from the origin. */
        fun horn(len: Float, r: Float, curl: Float = .5f, m: Int = 7, n: Int = 12): Geo {
            val g = Geo(); val a = X_AXIS
            for (i in 0..n) { val u = i.toFloat() / n
                val c = V(0f, len * u * (1 - .3f * curl * u), -len * curl * u * u); val t = V(0f, len * (1 - .6f * curl * u), -2 * len * curl * u).norm(); val b = t.cross(a).norm()
                val rr = r * (1 - u).pow(.85f) * (1 + .07f * sin(u * 34) * (1 - u)) + r * .04f
                for (j in 0..m) { val q = j.toFloat() / m * TAU; val o = a * (cos(q) * 1.12f) + b * sin(q); g.v(c + o * rr, o.norm(), j.toFloat() / m, u) } }
            for (i in 0 until n) for (j in 0 until m) { val p = i * (m + 1) + j; val q = p + m + 1; g.idx.tri(p, p + 1, q); g.idx.tri(q, p + 1, q + 1) } // wound to face out
            return g
        }
        fun merge(list: List<Geo>): Geo { val g = Geo(); for (o in list) g.add(o); return g }
    }
}

/**
 * mother.js Tube: rings of vertices round a moving spine, rebuilt whenever she moves. c: the spine, r: its radius at each ring, w: how much wider than tall (a hood).
 */
class Tube(val n: Int, val m: Int, private val tile: Float = .36f) {
    val c = Array(n) { V.ZERO }; val r = FloatArray(n) { .03f }; val w = FloatArray(n) { 1f }
    val nrmAt = Array(n) { Y_AXIS }
    private val geo = Geo()
    init {
        for (i in 0 until n) for (j in 0..m) geo.v(0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f)
        for (i in 0 until n - 1) for (j in 0 until m) { val a = i * (m + 1) + j; val b = a + m + 1; geo.idx.tri(a, b, a + 1); geo.idx.tri(b, b + 1, a + 1) }
    }
    /** ref: where her back points. carry: hand the frame on from ring to ring, so a neck can point anywhere without twisting. */
    fun build(ref: V, carry: Boolean = false): Geo {
        var len = 0f
        for (i in 0 until n) {
            val tn = (c[min(n - 1, i + 1)] - c[max(0, i - 1)]).norm(Z_AXIS)
            var nn = if (carry && i > 0) nrmAt[i - 1] else ref
            nn -= tn * nn.dot(tn); if (nn.dot(nn) < .001f) nn = if (i > 0) nrmAt[i - 1] else Y_AXIS
            nn = nn.norm(); nrmAt[i] = nn; val b = nn.cross(tn)
            if (i > 0) len += c[i].dist(c[i - 1]); val ri = r[i]; val wi = w[i]
            for (j in 0..m) { val a = j.toFloat() / m * TAU; val cs = cos(a); val sn = sin(a); val o = i * (m + 1) + j
                geo.setPos(o, c[i].x + (nn.x * cs + b.x * sn * wi) * ri, c[i].y + (nn.y * cs + b.y * sn * wi) * ri, c[i].z + (nn.z * cs + b.z * sn * wi) * ri)
                val nx = nn.x * cs * wi + b.x * sn; val ny = nn.y * cs * wi + b.y * sn; val nz = nn.z * cs * wi + b.z * sn; val l = 1 / sqrt(nx * nx + ny * ny + nz * nz)
                geo.nrm.a[o * 3] = nx * l; geo.nrm.a[o * 3 + 1] = ny * l; geo.nrm.a[o * 3 + 2] = nz * l; geo.setUv(o, j.toFloat() / m, -len / tile) }
        }
        return geo
    }
}
