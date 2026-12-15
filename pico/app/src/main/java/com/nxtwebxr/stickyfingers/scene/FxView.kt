package com.nxtwebxr.stickyfingers.scene

import com.nxtwebxr.stickyfingers.game.CFG
import com.nxtwebxr.stickyfingers.game.EggKind
import com.nxtwebxr.stickyfingers.game.EggState
import com.nxtwebxr.stickyfingers.game.EggView
import com.nxtwebxr.stickyfingers.game.floorY
import com.nxtwebxr.stickyfingers.gfx.*
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * Everything loose: shell that tumbles, lands and lies there; yolk and blood that fly and stick; what an egg is when it meets
 * a table; a burp you can see; the hatchlings; and the wordless teaching of the first nest (a hairline closing round the egg
 * to take, a trail of warm light from it to your mouth).
 * All the loose bits are ONE mesh rebuilt while any of them is moving, coloured from a palette strip: one draw call however many there are.
 */
class FxView(private val table: Node) {
    // ── bits ──
    private class Bit { var life = 0f; var p = V.ZERO; var v = V.ZERO; var rx = 0f; var ry = 0f; var rz = 0f; var wx = 0f; var wy = 0f; var wz = 0f; var s = .004f; var rest = false; var col = 0; var flat = true; var stick = false }
    private val bits = Array(200) { Bit() }; private var bi = 0; private val rnd = Rnd(42)
    private val bitGeo = Geo(); private val bitsDyn = DynMesh("bits", Geo()); private var bitsDirty = false
    private val bitsNode = Kit.node(bitsDyn.mesh, Kit.pbr(rough = .4f, map = Kit.texture(Tex.palette(), "palette"), doubleSided = true), table, "bits", shadow = false)

    private fun colIndex(hex: Int) = Tex.PALETTE.indexOf(hex).let { if (it < 0) 0 else it }
    private fun shellOf(k: EggKind?) = when (k) { EggKind.GOLD -> 1; EggKind.ROTTEN -> 2; EggKind.HATCHER -> 3; EggKind.BIG -> 4; else -> 0 }
    private fun yolkOf(k: EggKind?) = when (k) { EggKind.GOLD -> intArrayOf(6, 9); EggKind.ROTTEN -> intArrayOf(7, 15); EggKind.HATCHER -> intArrayOf(8, 3, 10); EggKind.BIG -> intArrayOf(6, 5, 4); else -> intArrayOf(5, 5, 9) }

    /** shell: flat shards that tumble, land and lie there */
    fun shards(p: V, n: Int, col: Int, speed: Float = 1f, dir: V? = null, size: Float = .0045f) {
        repeat(n) { val q = bits[bi++ % bits.size]; q.life = rnd.f(9f, 16f); q.p = p; q.v = V(rnd.f(-1f, 1f), rnd.f(.1f, 1.2f), rnd.f(-1f, 1f)) * (speed * rnd.f(.2f, .6f)); if (dir != null) q.v += dir * (speed * rnd.f(.5f, 1.1f))
            q.rx = rnd.f(0f, TAU); q.ry = rnd.f(0f, TAU); q.rz = rnd.f(0f, TAU); q.wx = rnd.f(-14f, 14f); q.wy = rnd.f(-14f, 14f); q.wz = rnd.f(-14f, 14f); q.s = size * rnd.f(.5f, 1.5f); q.rest = false; q.col = col; q.flat = true; q.stick = false }
        bitsDirty = true
    }
    /** yolk, blood, sick: drops that fly and stay where they land */
    fun spray(p: V, n: Int, speed: Float, cols: IntArray, dir: V? = null, size: Float = .004f, life: Float = 12f, wide: Float = 1f) {
        repeat(n) { val q = bits[bi++ % bits.size]; q.life = life * rnd.f(.7f, 1.1f); q.p = p; q.v = V(rnd.f(-1f, 1f) * wide, rnd.f(0f, 1f), rnd.f(-1f, 1f) * wide) * (speed * rnd.f(.2f, .55f)); if (dir != null) q.v += dir * (speed * rnd.f(.5f, 1.1f))
            q.rx = rnd.f(0f, TAU); q.ry = rnd.f(0f, TAU); q.rz = 0f; q.wx = 0f; q.wy = 0f; q.wz = 0f; q.s = size * rnd.f(.6f, 1.4f); q.rest = false; q.col = cols[rnd.i(cols.size)]; q.flat = false; q.stick = true }
        bitsDirty = true
    }
    fun blood(p: V, n: Int, speed: Float, dir: V? = null, size: Float = .003f) = spray(p, n, speed, intArrayOf(10, 11), dir, size, 14f)
    fun clearBits() { for (q in bits) q.life = 0f; bitsDirty = true; for (s in splats) s.g.show(false) }

    private fun bitsUpd(dt: Float, head: V) {
        var moving = false
        for (q in bits) { if (q.life <= 0f) continue; q.life -= dt; if (q.life <= 0f || q.life < .5f) moving = true
            if (!q.rest) { moving = true; q.v = V(q.v.x, q.v.y - (if (q.flat) 3.2f else 4.5f) * dt, q.v.z); q.p += q.v * dt; q.rx += q.wx * dt; q.ry += q.wy * dt; q.rz += q.wz * dt
                if (q.p.y < .002f) { q.p = V(q.p.x, .002f, q.p.z); q.rest = true; q.rx = 0f; q.rz = 0f } } }
        if (!moving && !bitsDirty) return
        bitsDirty = false; val g = bitGeo; g.p.clear(); g.nrm.clear(); g.uv.clear(); g.idx.clear()
        for (q in bits) { if (q.life <= 0f) continue
            val s = q.s * min(1f, q.life * 2) * sm(.07f, .3f, q.p.dist(head)); if (s <= 1e-5f) continue // nothing loose is drawn right in your eyes
            val r = Q.euler(q.rx, q.ry, q.rz); val u = Tex.paletteU(q.col); val base = g.count
            if (q.flat) { // a tetrahedron pressed flat: a shard
                val vs = arrayOf(V(1f, .2f, .8f), V(-1f, -.2f, .8f), V(-1f, .2f, -.8f), V(1f, -.2f, -.8f))
                val faces = intArrayOf(2, 1, 0, 0, 3, 2, 1, 3, 0, 2, 3, 1)
                var f = 0; while (f < 12) { val a = r.rot(vs[faces[f]]); val b = r.rot(vs[faces[f + 1]]); val c = r.rot(vs[faces[f + 2]]); val n = (b - a).cross(c - a).norm()
                    val i0 = g.v(q.p + a * s, n, u, .5f); g.v(q.p + b * s, n, u, .5f); g.v(q.p + c * s, n, u, .5f); g.idx.tri(i0, i0 + 1, i0 + 2); f += 3 }
            } else { // a drop: a low dome once it has landed, a bead while it flies
                val flatK = if (q.rest) .35f else 1f; val wide = if (q.rest) 1.6f else 1f
                val top = g.v(q.p + V(0f, s * flatK, 0f), Y_AXIS, u, .5f)
                for (k in 0 until 5) { val a = k / 5f * TAU; val o = V(cos(a) * wide, 0f, sin(a) * wide); g.v(q.p + o * s, (o + V(0f, .5f, 0f)).norm(), u, .5f) }
                for (k in 0 until 5) g.idx.tri(top, base + 1 + (k + 1) % 5, base + 1 + k)
                if (!q.rest) { val bot = g.v(q.p + V(0f, -s, 0f), V(0f, -1f, 0f), u, .5f); for (k in 0 until 5) g.idx.tri(bot, base + 1 + k, base + 1 + (k + 1) % 5) }
            } }
        bitsDyn.update(g, bitsNode)
    }

    // ── what an egg is when it meets a table ──
    private class Splat(val g: Node, val white: Node, val yolk: Node, val wm: PhysicallyBasedMaterial, val ym: PhysicallyBasedMaterial) { var t = 0f; var w = .001f }
    private val splats = List(4) { i ->
        val g = Kit.group(table, "splat$i"); val wm = Kit.pbr(0xf4f0e2, rough = .07f); val ym = Kit.pbr(0xffb000, rough = .08f)
        val white = Kit.node(Geo.disc(1f, 22, 2, wobble = { k -> 1 + .32f * sin(k * 1.9f) + .2f * sin(k * 3.7f + 1) }).mesh("white"), wm, g, shadow = false).pos(V(0f, .0012f, 0f))
        val yolk = Kit.node(Geo.sphere(1f, 16, 8, 0f, TAU, 0f, PI / 2).mesh("yolk"), ym, g).pos(V(0f, .001f, 0f)); g.show(false); Splat(g, white, yolk, wm, ym) }
    private var spi = 0
    fun splat(p: V, k: EggKind?) {
        val s = splats[spi++ % 4]; s.g.pos(V(p.x, 0f, p.z)).rot(Q.axis(Y_AXIS, rnd.f(0f, TAU))).show(true); s.t = 16f; s.w = .001f
        soft("splat colours") { s.wm.setBaseColor(rgb(when (k) { EggKind.ROTTEN -> 0x8a9a3a; EggKind.HATCHER -> 0xf0c8b0; else -> 0xf4f0e2 })); s.ym.setBaseColor(rgb(Tex.PALETTE[yolkOf(k)[0]])) }
        val at = V(p.x, .02f, p.z); shards(at, 12, shellOf(k), .9f); spray(at, 14, .6f, yolkOf(k), size = .004f, life = 14f)
    }

    // ── a burp you can see ──
    private class Puff(val n: Node) { var t = 9f; var life = 1f; var p = V.ZERO; var v = V.ZERO; var size = .05f }
    private val puffM = Kit.pbr(0x9aa83a, rough = 1f, blend = BlendingMode.TRANSPARENT, opacity = .22f)
    private val puffs = List(8) { Puff(Kit.node(puffG, puffM, table, shadow = false).also { it.show(false) }) }; private var pi = 0
    fun puff(p: V, n: Int, size: Float, drift: V) { repeat(n) { val q = puffs[pi++ % puffs.size]; q.t = 0f; q.life = rnd.f(1.4f, 2.2f); q.p = p + V(rnd.f(-.02f, .02f), rnd.f(-.02f, .02f), rnd.f(-.02f, .02f)); q.v = drift + V(rnd.f(-.05f, .05f), rnd.f(.02f, .09f), rnd.f(-.05f, .05f)); q.size = size * rnd.f(.7f, 1.2f) } }

    // ── a hatchling: mostly eye. Back to mother, on the double ──
    private class Hatchling(val g: Node, val tail: Node) { var t = 9f; var from = V.ZERO }
    private val hatchM = Kit.pbr(0xc89c8c, rough = .34f); private val hatchEyeM = Kit.pbr(rough = .1f, map = Kit.texture(Tex.iris(), "hatchIris"))
    private val hatchlings = List(2) { val g = Kit.group(table, "hatchling")
        val body = Geo.sphere(.0095f, 12, 8).scale(1f, .8f, 1.3f).translate(0f, .009f, 0f)
        for (i in 0 until 9) body.add(Geo.sphere(lerp(.0072f, .0016f, i / 8f), 8, 6).translate(0f, lerp(.0072f, .0016f, i / 8f), -.008f - i * .0052f))
        Kit.node(body.mesh("hatchBody"), hatchM, g)
        val eyeG = Geo.sphere(.0062f, 12, 10); for (i in 0 until eyeG.count) { val p = eyeG.pos(i); eyeG.setUv(i, p.x / (.0062f * 1.44f) + .5f, .5f - p.y / (.0062f * 1.44f)) }
        Kit.node(eyeG.mesh("hatchEye"), hatchEyeM, g, shadow = false).pos(V(0f, .0125f, .009f))
        val cap = Kit.node(Geo.sphere(.011f, 10, 5, .4f, TAU * .55f, 0f, 1.1f).mesh("hatchShell"), Kit.pbr(0xe8a070, rough = .6f, doubleSided = true), g, shadow = false).pos(V(.002f, .013f, -.004f)).rot(Q.euler(-.9f, .4f, .5f))
        g.show(false); Hatchling(g, cap) }
    private var hx = 0
    fun hatchling(p: V) { val q = hatchlings[hx++ % 2]; q.from = p; q.t = 0f; q.g.show(true) }

    // ── teaching without words ──
    private val ringM = Kit.glow(0xffe2a8); private val trailM = Kit.glow(0xffd890)
    private val ring = Kit.node(Geo.ring(.0262f, .0282f, 64).mesh("ring"), ringM, table, shadow = false).also { it.show(false) }
    private val trailDyn = DynMesh("trail", Geo()); private val trail = Kit.node(trailDyn.mesh, trailM, table, "trail", shadow = false).also { it.show(false) }
    private val ghost = Kit.node(Geo.lathe(List(11) { i -> val a = i / 10f * PI; max(.0001f, sin(a) * .0188f * (1 + .17f * cos(a))) to -cos(a) * .0245f }, 12).mesh("ghost"), trailM, table, shadow = false).also { it.show(false) }
    private var teachOn = 0f; private var teachT = 0f; private var teachEgg = Int.MIN_VALUE; private val trailGeo = Geo()

    /** shown in the first nest until you have eaten one, and only while she sleeps */
    private fun teach(dt: Float, want: Boolean, eggs: List<EggView>, head: V, mouth: V, again: EggView?) {
        teachT += dt
        if (again != null) { // the end: one new egg turns up. Take it to go again
            val u = (teachT % 1.4f) / 1.4f; ring.show(true).pos(again.pos).rot(Q.look(head - again.pos)).scale(lerp(2.4f, 1f, sm(0f, .75f, u))); trail.show(false); ghost.show(false); return }
        teachOn = lerp(teachOn, if (want) 1f else 0f, ease(dt, if (want) 2.5f else 8f))
        val held = eggs.firstOrNull { it.state == EggState.HELD && it.id >= 0 && it.kind != EggKind.BIG }
        val e = held ?: eggs.firstOrNull { it.id == teachEgg && it.state == EggState.NEST } ?: eggs.filter { it.state == EggState.NEST && it.kind != EggKind.ROTTEN && it.born >= 1f && it.id >= 0 }.maxByOrNull { it.pos.z }
        if (teachOn < .02f || e == null) { ring.show(false); trail.show(false); ghost.show(false); return }
        teachEgg = e.id; val p0 = e.pos; val u = (teachT % 1.4f) / 1.4f // the ring: closes on the egg like a pinch, once a beat and a half
        val pulse = sm(0f, .3f, u) * sm(1f, .8f, u)
        ring.show(held == null && pulse * teachOn > .05f).pos(p0).rot(Q.look(head - p0)).scale(lerp(2.4f, 1f, sm(0f, .75f, u)))
        val p2 = mouth; val pm = lerp(p0, p2, .5f); val p1 = V(pm.x, max(p0.y, p2.y) + .12f, pm.z) // the trail: faint until the egg is in your fingers, then bright, always running toward your mouth
        val g = trailGeo; g.p.clear(); g.nrm.clear(); g.uv.clear(); g.idx.clear(); val n = 22
        for (i in 0 until n) { val s = (i + 1f) / (n + 1); val a = 1 - s; val c = p0 * (a * a) + p1 * (2 * a * s) + p2 * (s * s)
            val w = (.5f + .5f * cos((s - (teachT * .9f) % 1f) * TAU)).pow(6); val r = .0024f * teachOn * (.5f + .7f * w) * sm(1f, .82f, s) * (if (held != null) 1.25f else .8f) * (.45f + .55f * w)
            if (c.dist(head) < .1f) continue
            val b = g.count; g.v(c + V(0f, r, 0f), Y_AXIS, .5f, .5f); g.v(c + V(0f, -r, 0f), V(0f, -1f, 0f), .5f, .5f); g.v(c + V(r, 0f, 0f), X_AXIS, .5f, .5f); g.v(c + V(-r, 0f, 0f), V(-1f, 0f, 0f), .5f, .5f); g.v(c + V(0f, 0f, r), Z_AXIS, .5f, .5f); g.v(c + V(0f, 0f, -r), V(0f, 0f, -1f), .5f, .5f)
            g.idx.tri(b, b + 4, b + 2); g.idx.tri(b, b + 2, b + 5); g.idx.tri(b, b + 5, b + 3); g.idx.tri(b, b + 3, b + 4); g.idx.tri(b + 1, b + 2, b + 4); g.idx.tri(b + 1, b + 5, b + 2); g.idx.tri(b + 1, b + 3, b + 5); g.idx.tri(b + 1, b + 4, b + 3) }
        trail.show(true); trailDyn.update(g, trail)
        val gg = (teachT * .55f) % 1f // and once in a while a little egg of light makes the trip, to show what happens at the other end
        if (held == null) { val s = sm(.1f, .85f, gg) * .72f; val a = 1 - s; val vis = sm(.1f, .25f, gg) * sm(.86f, .7f, gg) * teachOn
            ghost.show(vis > .2f).pos(p0 * (a * a) + p1 * (2 * a * s) + p2 * (s * s)).rot(Q.euler(s * 3, s * 5, 0f)).scale(.55f * (1 - .5f * s) * vis) } else ghost.show(false)
    }

    fun update(dt: Float, head: V, mouth: V, eggs: List<EggView>, teachWanted: Boolean, again: EggView?) {
        bitsUpd(dt, head)
        for (s in splats) if (s.g.shown) { s.t -= dt; val k = if (s.t < 1) max(.001f, s.t) else 1f; s.w = lerp(s.w, .034f, ease(dt, 6f)); s.white.scale(s.w * k); s.yolk.scale(V(.016f * k, .009f * k, .016f * k)); if (s.t <= 0) s.g.show(false) }
        for (q in puffs) { if (q.t > q.life) { q.n.show(false); continue }; q.t += dt; q.p += q.v * dt; q.v = q.v * (1 - min(1f, dt * 1.5f)); val u = q.t / q.life
            q.n.show(q.p.dist(head) > .16f).pos(q.p).scale(q.size * (.4f + 1.2f * sm(0f, 1f, u)) * sm(1f, .7f, u)) }
        for (q in hatchlings) if (q.g.shown) { q.t += dt; val k = clamp(q.t / 1.3f, 0f, 1f); val to = V(0f, .05f, CFG.NZ - .13f); val p = lerp(q.from, to, k)
            val y = max(lerp(q.from.y, 0f, sm(0f, .3f, k)), 0f) + abs(sin(q.t * 17)) * .004f + sm(.7f, 1f, k) * .06f
            q.g.pos(V(p.x + sin(q.t * 15) * .004f, y, p.z)).rot(Q.axis(Y_AXIS, kotlin.math.atan2(to.x - q.from.x, to.z - q.from.z))).scale(max(.001f, 1 - sm(.85f, 1f, k))); if (k >= 1f) q.g.show(false) }
        teach(dt, teachWanted, eggs, head, mouth, again)
    }
    /** a level up: the nest throws up gold */
    fun levelUp(p: V) { shards(p, 40, 12, 1.6f, Y_AXIS, .004f); spray(p, 30, 1.4f, intArrayOf(12, 6, 5), size = .004f, life = 6f) }
    fun shellBits(p: V, n: Int, k: EggKind?, dir: V?) { shards(p, n, shellOf(k), 1.1f, dir); spray(p, n + 1, 1f, yolkOf(k), dir, .004f, 12f, .4f) }
    fun spew(p: V, dir: V) { spray(p, 60, 1.35f, intArrayOf(7, 15, 14, 9), dir, .0055f, 16f, .5f) }

    private companion object { val puffG by lazy { Geo.sphere(1f, 12, 8).mesh("puff") } }
}
