package com.nxtwebxr.stickyfingers.scene

import com.nxtwebxr.stickyfingers.game.GameEvent
import com.nxtwebxr.stickyfingers.game.HeadState
import com.nxtwebxr.stickyfingers.game.HeadView
import com.nxtwebxr.stickyfingers.game.MomView
import com.nxtwebxr.stickyfingers.game.Phase
import com.nxtwebxr.stickyfingers.gfx.*
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Her. A heap of coils behind the nest, a tail round the front of it, one neck (later two) that moves like something alive.
 * A port of mother.js: the body, the necks and the tail are tubes round a spine; the skull, jaw, teeth, tongue, horns and
 * three eyes are sculpted in code exactly as there. The rules (:game) say what mood each head is in, how far its eyes are
 * open and where it looks; where the head is, how the neck follows and what the tail does is worked out here.
 */
class MotherView(private val table: Node) {
    companion object {
        const val HS = 1.22f // how big her head is, against the 12 cm it is modelled at
        private val BP = floatArrayOf(.179f, .034f, -.186f, .212f, .04f, -.262f, .236f, .05f, -.36f, .215f, .05f, -.47f, .12f, .05f, -.565f, 0f, .05f, -.59f, -.12f, .05f, -.565f, -.215f, .05f, -.47f, -.232f, .05f, -.39f, -.17f, .05f, -.335f,
            -.06f, .05f, -.318f, .05f, .052f, -.325f, .13f, .07f, -.36f, .14f, .095f, -.43f, .08f, .1f, -.5f, 0f, .1f, -.515f, -.09f, .1f, -.49f, -.12f, .105f, -.43f, -.085f, .115f, -.39f, -.05f, .128f, -.388f)
        private class Eye(val p: V, val d: V, val r: Float, val third: Boolean = false)
        private val EYES = listOf(Eye(V(-.0212f, .0096f, .03f), V(-.55f, .25f, .8f), .0088f), Eye(V(.0212f, .0096f, .03f), V(.55f, .25f, .8f), .0088f), Eye(V(0f, .0262f, .012f), V(0f, .4f, .92f), .0108f, true)) // the third one stands up out of the top of her skull
        private const val TN = 24; private const val K0 = 5.4f; private const val K1 = 3.25f

        /** Three's CatmullRomCurve3 ('catmullrom', tension .5) sampled at n points evenly spaced along its length. */
        fun catmullSpaced(pts: List<V>, n: Int): List<V> {
            val l = pts.size
            fun at(t: Float): V { val p = (l - 1) * t; var i = p.toInt(); var w = p - i; if (i >= l - 1) { i = l - 2; w = 1f }
                val p0 = if (i > 0) pts[i - 1] else pts[0] + (pts[0] - pts[1]); val p1 = pts[i]; val p2 = pts[i + 1]; val p3 = if (i + 2 < l) pts[i + 2] else pts[l - 1] + (pts[l - 1] - pts[l - 2])
                fun c(x0: Float, x1: Float, x2: Float, x3: Float): Float { val t0 = .5f * (x2 - x0); val t1 = .5f * (x3 - x1); return x1 + t0 * w + (-3 * x1 + 3 * x2 - 2 * t0 - t1) * w * w + (2 * x1 - 2 * x2 + t0 + t1) * w * w * w }
                return V(c(p0.x, p1.x, p2.x, p3.x), c(p0.y, p1.y, p2.y, p3.y), c(p0.z, p1.z, p2.z, p3.z)) }
            val dense = List(601) { at(it / 600f) }; val cum = FloatArray(601); for (i in 1..600) cum[i] = cum[i - 1] + dense[i].dist(dense[i - 1])
            var j = 0
            return List(n) { k -> val want = cum[600] * k / (n - 1); while (j < 599 && cum[j + 1] < want) j++; val seg = cum[j + 1] - cum[j]; lerp(dense[j], dense[j + 1], if (seg > 0) clamp((want - cum[j]) / seg, 0f, 1f) else 0f) }
        }
        private fun sphereZ(a: Int, b: Int) = Geo.sphere(1f, a, b).rotY(-PI / 2) // the seam goes to the back of the skull
        private fun planar(g: Geo): Geo { for (i in 0 until g.count) { val p = g.pos(i); g.setUv(i, p.x / .05f + .5f, p.z / .05f + .5f) }; return g }
        private fun skw(zs: Float) = .038f * (1 - .52f * sm(0f, 1f, zs)) * (1 + .1f * sm(-.2f, -.9f, zs)) * (1 + .22f * exp(-((zs + .15f).pow(2)) / .06f))
        /** a point on the underside of her skull: e 0 the middle, 1 her lip */
        private fun upP(e: Float, zs: Float, out: Float = .0004f): V { val r = sqrt(max(0f, 1 - zs * zs)); return V(e * r * skw(zs), -.007f * r * sqrt(max(0f, 1 - e * e)) - out, if (zs > 0) zs * .08f else zs * .044f) }
        /** and on the top of her jaw */
        private fun loP(e: Float, zs: Float, out: Float = .0007f): V { val r = sqrt(max(0f, 1 - zs * zs)); return V(e * r * .0335f * (1 - .5f * sm(0f, 1f, zs)), .0035f * r * sqrt(max(0f, 1 - e * e)) - .003f + out, (if (zs > 0) zs * .076f else zs * .034f) + .02f) }
        private fun tooth(x: Float, y: Float, z: Float, hgt: Float, r: Float, down: Boolean, curl: Float = .35f) = Geo.horn(hgt, r, curl, 6, 5).moved(x, y, z, 0f, 0f, if (down) PI else 0f)
        /** the wet inside of her mouth: ridged, a groove down the middle */
        private fun lining(pf: (Float, Float) -> V, z0: Float, z1: Float, eM: Float, up: Boolean): Geo { val nx = 12; val nz = 24; val g = Geo()
            for (j in 0..nz) for (i in 0..nx) { val e = (i.toFloat() / nx * 2 - 1) * eM; val ae = abs(e); val zs = lerp(z0, z1, j.toFloat() / nz); var p = pf(ae, zs); if (e < 0) p = V(-p.x, p.y, p.z)
                val rid = max(0f, sin(p.z * 330)).pow(3) * (1 - ae / eM) * sm(z0, z0 + .3f, zs) * (1 - sm(z1 - .3f, z1, zs)); val gr = exp(-(e * e) / .012f)
                g.v(p.x, p.y + (if (up) -.0006f else .0004f) * rid + (if (up) .0003f else -.0003f) * gr, p.z, 0f, 1f, 0f, i.toFloat() / nx, j.toFloat() / nz) }
            for (j in 0 until nz) for (i in 0 until nx) { val q = j * (nx + 1) + i; g.idx.tri(q, q + nx + 1, q + 1); g.idx.tri(q + 1, q + nx + 1, q + nx + 2) }
            g.computeNormals(); var ny = 0f; for (i in 0 until g.count) ny += g.nrm.a[i * 3 + 1]
            if ((ny > 0) == up) { g.flip(); g.computeNormals() } // the roof of her mouth faces down, the floor of it up
            return g }
    }

    // ── what she is made of ──
    private val hm = Tex.hide(); private val hh = Tex.hide(16, 16, false)
    private val hide: Material = Kit.pbr(rough = 1f, map = Kit.texture(hm.color, "hide"), normalMap = Kit.texture(hm.normal, "hideN", true), roughMap = Kit.texture(hm.rough, "hideR", true), repeat = true, normalScale = .9f)
    private val hideH: Material = Kit.pbr(rough = .92f, map = Kit.texture(hh.color, "hideH"), normalMap = Kit.texture(hh.normal, "hideHN", true), roughMap = Kit.texture(hh.rough, "hideHR", true), repeat = true, normalScale = .8f)
    private val hornM: Material = Kit.pbr(0x191915, rough = .32f)
    private val eyeM: PhysicallyBasedMaterial = Kit.pbr(rough = .1f, map = Kit.texture(Tex.iris(), "iris"), emissiveMap = Kit.texture(Tex.irisGlow(), "irisGlow"), emissive = 0x000001)
    private val mouthM: Material = Kit.pbr(0x5a141c, rough = .38f, emissive = 0x120305, doubleSided = true) // wet
    private val ivoryM: Material = Kit.pbr(0xe6dcc0, rough = .3f)
    private val tongueM: Material = Kit.pbr(0xb04866, rough = .35f, emissive = 0x10040a)
    private val rimM: Material = Kit.pbr(0x070806, rough = .8f)
    private val rattleM: Material = Kit.pbr(0x8a7a5c, rough = .5f)

    // ── meshes sculpted once ──
    private val skullG: MeshResource; private val jawG: MeshResource; private val crestG: MeshResource; private val teethUpG: MeshResource; private val teethLoG: MeshResource
    private val liningUpG: MeshResource; private val liningLoG: MeshResource; private val tongueG: MeshResource; private val ballG: List<MeshResource>; private val lidG: List<MeshResource>
    init {
        val sk = sphereZ(28, 18)
        for (i in 0 until sk.count) { val p = sk.pos(i); val x = p.x; var y = p.y; val z = p.z; val f = sm(0f, 1f, z); val ax = abs(x)
            if (y > 0) y += .36f * exp(-((z - .13f).pow(2) / .018f + x * x / .022f)) + .12f * exp(-((z - .2f).pow(2) / .14f + (ax - .66f).pow(2) / .025f)) - .06f * exp(-((z - .45f).pow(2) / .08f + ax * ax / .05f)) + .08f * exp(-((z - .88f).pow(2) / .006f + (ax - .28f).pow(2) / .015f)) // a long hard brow ridge over each eye, a groove down the snout between them, small nostrils
            sk.setPos(i, x * .038f * (1 - .52f * f) * (1 + .1f * sm(-.2f, -.9f, z)) * (1 + .22f * exp(-((z + .15f).pow(2) / .06f))), if (y > 0) y * .027f * (1 - .42f * sm(.15f, 1f, z)) else y * .007f, if (z > 0) z * .08f else z * .044f) }
        sk.computeNormals()
        for (e in EYES) sk.add(Geo.sphere(e.r * 1.01f, 14, 7, 0f, TAU, PI / 2, PI / 2).rotX(.3f).xf(e.p, Q.fromTo(Z_AXIS, e.d.norm()))) // lower lids
        skullG = planar(sk).mesh("skull", true)
        val jw = sphereZ(22, 12)
        for (i in 0 until jw.count) { val p = jw.pos(i); val f = sm(0f, 1f, p.z); jw.setPos(i, p.x * .0335f * (1 - .5f * f), (if (p.y < 0) p.y * .0155f * (1 - .35f * f) else p.y * .0035f) - .003f, (if (p.z > 0) p.z * .076f else p.z * .034f) + .02f) }
        jawG = planar(jw.computeNormals()).mesh("jaw", true)
        crestG = Geo.merge(listOf(floatArrayOf(0f, .026f, -.004f, .016f, -.5f, 0f), floatArrayOf(0f, .025f, -.02f, .022f, -.75f, 0f), floatArrayOf(0f, .021f, -.034f, .018f, -1f, 0f), floatArrayOf(-.024f, .013f, -.03f, .034f, -1.15f, .5f), floatArrayOf(.024f, .013f, -.03f, .034f, -1.15f, -.5f),
            floatArrayOf(-.03f, .019f, .02f, .009f, -.2f, .7f), floatArrayOf(.03f, .019f, .02f, .009f, -.2f, -.7f)).map { c -> val x = c[0]; val y = c[1]; val z = c[2]; val hgt = c[3]; val rx = c[4]; val rz = c[5]; Geo.horn(hgt * 1.25f, hgt * .17f, if (hgt > .03f) .75f else .45f).moved(x, y, z, rx, 0f, rz) }).mesh("crest") // crest, two horns, a spike over each eye
        val tu = ArrayList<Geo>(); val tl = ArrayList<Geo>()
        for (s in floatArrayOf(-1f, 1f)) {
            for (i in 0 until 11) { val zs = lerp(-.4f, .86f, i / 10f); val r = sqrt(1 - zs * zs); val p = upP(.8f, zs, .0006f); tu.add(tooth(s * p.x, p.y, p.z, (.0062f + .0016f * sin(i * 2.1f)) * (.55f + .5f * r), .0024f * (.6f + .4f * r), true)) }
            run { val p = upP(.58f, .66f, .0008f); tu.add(tooth(s * p.x, p.y, p.z, .0105f, .0028f, true, .5f)) } // a fang each side
            for (i in 0 until 6) { val zs = lerp(-.25f, .55f, i / 5f); val p = upP(.42f, zs, .0006f); tu.add(tooth(s * p.x, p.y, p.z, .0042f + .001f * sin(i * 2.7f), .0017f, true, .6f)) } // and the inner row, hooked back, as a snake has
            for (i in 0 until 10) { val zs = lerp(-.3f, .86f, i / 9f); val r = sqrt(1 - zs * zs); val p = loP(.8f, zs, .0006f); tl.add(tooth(s * p.x, p.y, p.z, (.0052f + .0014f * sin(i * 1.7f + 1)) * (.55f + .5f * r), .0022f * (.6f + .4f * r), false)) }
        }
        teethUpG = Geo.merge(tu).mesh("teethUp"); teethLoG = Geo.merge(tl).mesh("teethLo")
        liningUpG = lining({ e, zs -> upP(e, zs) }, -.6f, .96f, .84f, true).mesh("palate"); liningLoG = lining({ e, zs -> loP(e, zs) }, -.5f, .96f, .84f, false).mesh("mouthFloor")
        fun fl(g: Geo) = g.scale(1f, 1f, .8f).rotX(PI / 2)
        tongueG = Geo.merge(listOf(fl(Geo.horn(.07f, .0036f, .02f, 10, 14)), fl(Geo.horn(.021f, .0016f, .1f, 6, 8).rotZ(-.34f).translate(-.001f, .066f, 0f)), fl(Geo.horn(.021f, .0016f, .1f, 6, 8).rotZ(.34f).translate(.001f, .066f, 0f)))).mesh("tongue") // a snake's tongue: long, thin, forked
        ballG = EYES.map { e -> val g = Geo.sphere(e.r, 16, 12); for (i in 0 until g.count) { val p = g.pos(i); g.setUv(i, p.x / (e.r * 1.44f) + .5f, .5f - p.y / (e.r * 1.44f)) }; g.mesh("eyeball") }
        lidG = EYES.map { e -> val g = planar(Geo.sphere(e.r * 1.01f, 18, 8, 0f, TAU, 0f, PI / 2)); g.add(Geo.tube(List(29) { val a = it / 28f * TAU; V(cos(a) * e.r, 0f, sin(a) * e.r) }, { e.r * .07f }, 6)); g.mesh("lid", true) }
    }

    // ── the heap: one long body, round the back of the nest twice, a ridge of hooked spines down her back ──
    private val bodyTube = Tube(112, 10); private val bodyR = FloatArray(112); private val bodyDyn: DynMesh; private val bodyNode: Node
    val bodyC get() = bodyTube.c; val bodyRadius get() = bodyR
    init {
        catmullSpaced(List(BP.size / 3) { V(BP[it * 3], BP[it * 3 + 1], BP[it * 3 + 2]) }, 112).forEachIndexed { i, p -> bodyTube.c[i] = p; val s = i / 111f; bodyR[i] = lerp(.034f, .052f, sm(0f, .12f, s)) - .008f * sm(.6f, 1f, s); bodyTube.r[i] = bodyR[i] }
        bodyDyn = DynMesh("body", bodyTube.build(Y_AXIS), true); bodyNode = Kit.node(bodyDyn.mesh, hide, table, "body")
        val spines = Geo.merge(List(55) { k -> val i = k * 2 + 1; val s = i / 111f; val hgt = lerp(.012f, .03f, sm(.05f, .45f, s)) * (.7f + .6f * abs(sin(k * 12.9898f)))
            val up = (bodyTube.nrmAt[i] - (bodyTube.c[i + 1] - bodyTube.c[i]).norm() * .5f).norm()
            Geo.horn(hgt * 1.1f, .0052f, .55f, 6, 8).translate(0f, -.003f, 0f).xf(bodyTube.c[i] + bodyTube.nrmAt[i] * bodyTube.r[i], Q.fromTo(Y_AXIS, up)) })
        Kit.node(spines.mesh("spines"), hornM, table, "spines")
        Kit.node(Geo.sphere(.037f, 18, 12).mesh("tailRoot", true), hide, table, "tailRoot").pos(V(.181f, .034f, -.19f)) // where the tail leaves the heap: no seam to see through
    }

    // ── her tail: round the front of the nest, a rattle on the end. Now and then it sweeps the table ──
    private enum class TailSt { REST, LAY, RATTLE, WHIP, BACK }
    private val tailTube = Tube(TN, 9, .2f); private val tailDyn: DynMesh; private val tailNode: Node; private val rattle: Node
    private var tailSt = TailSt.REST; private var tailT = 0f; private var layFor = 0f; private var tailDirty = true; private val bulges = ArrayList<Float>()
    var tailEnd = V.ZERO; private set
    init {
        tailShape(0f, K0, 0f, 0f, 0f)
        tailDyn = DynMesh("tail", tailTube.build(Y_AXIS), true); tailNode = Kit.node(tailDyn.mesh, hide, table, "tail")
        rattle = Kit.node(Geo.merge(List(5) { i -> Geo.sphere(.0085f - i * .0011f, 10, 8).moved(0f, 0f, -.004f + i * .0068f, sz = .95f) }).mesh("rattle"), rattleM, table, "rattle")
    }
    private fun tailShape(lift: Float, k: Float, shake: Float, time: Float, idle: Float) {
        var x = .179f; var z = -.186f; var phi = 1.32f; val ds = .36f / (TN - 1)
        for (i in 0 until TN) { val u = i / (TN - 1f); var r = lerp(.034f, .0075f, u.pow(.8f)); for (b in bulges) r += .016f * exp(-(((u - b) / .055f).pow(2))); tailTube.r[i] = r
            tailTube.c[i] = V(x, r + lift * .07f * sm(.4f, 1f, u) + shake * sin(time * 58 + u * 9) * .006f * sm(.5f, 1f, u) + idle * .004f * sm(.8f, 1f, u), z)
            phi += lerp(K0, k, sm(.1f, .45f, u)) * ds; x += cos(phi) * ds; z += sin(phi) * ds }
    }
    private fun tailUpd(dt: Float, time: Float) {
        tailT += dt; var k = K0; var lift = 0f; var shake = 0f; val t = tailT
        for (j in bulges.indices.reversed()) { bulges[j] += dt * .95f; if (bulges[j] > 1.12f) bulges.removeAt(j) }
        when (tailSt) {
            TailSt.LAY -> { lift = sm(0f, .5f, t) * (1 - sm(layFor, layFor + .6f, t)) * 1.3f; shake = .12f; if (t > layFor + .6f) tailSt = TailSt.REST }
            TailSt.RATTLE -> { lift = sm(0f, .3f, t); shake = 1f; if (t > 1.3f) tailSt = TailSt.REST } // the rules send "whoosh" when it goes; if that never comes she puts it down again
            TailSt.WHIP -> { k = lerp(K0, K1, sm(0f, .16f, t)); lift = 1 - sm(0f, .1f, t); if (t > .2f) { tailSt = TailSt.BACK; tailT = 0f } }
            TailSt.BACK -> { k = lerp(K1, K0, sm(.05f, .55f, t)); if (t > .6f) tailSt = TailSt.REST }
            TailSt.REST -> {}
        }
        val moving = tailSt != TailSt.REST || bulges.isNotEmpty()
        if (moving || tailDirty) {
            tailShape(lift, k, shake, time, 0f); tailDyn.update(tailTube.build(Y_AXIS), tailNode); tailDirty = moving
            val a = tailTube.c[TN - 1]; val b = tailTube.c[TN - 2]; val dir = (a - b).norm(Z_AXIS); tailEnd = a + dir * .03f; rattle.pos(a).rot(Q.look(dir))
        }
    }

    // ── a head ──
    private inner class EyeNode(val e: Eye, head: Node) {
        val socket = Kit.group(head).pos(e.p).rot(Q.fromTo(Z_AXIS, e.d.norm())); val socketQ = Q.fromTo(Z_AXIS, e.d.norm())
        val ball = Kit.node(ballG[EYES.indexOf(e)], eyeM, socket, shadow = false); val lid = Kit.node(lidG[EYES.indexOf(e)], hideH, socket, shadow = false)
        var open = 0f; var q = Q.ID
    }
    private inner class Head(val index: Int, val side: Float) {
        val g = Kit.group(table, "head$index")
        val jaw = Kit.group(g).pos(V(0f, -.0075f, -.02f))
        val tongue: Node; val eyes: List<EyeNode>
        val neck = Tube(18, 10, .22f); val neckDyn: DynMesh; val neckNode: Node
        val rest = V(side * .205f, .034f * HS, -.085f); val up = V(side * .085f, .27f, -.2f)
        val root = if (side < 0) V(-.05f, .128f, -.388f) else V(.055f, .12f, -.4f); val rootDir = V(side * .15f, 1f, .35f).norm()
        var pos = rest; var vel = V.ZERO; var q = Q.look(V(side * .5f, -.012f, 1f)); var p1 = root + rootDir * .12f; var p2 = rest
        var st = HeadState.SLEEP; var t = 0f; var look0 = V.ZERO; var pos0 = rest; var biteAt: V? = null; var hit = false
        var jawA = 0f; var hood = 0f; var tongueK = .05f; var tongueT = 0f; var grow = 1f; var on = false; var bulge = -1f; var blink = 2f; var loom = 0f
        init {
            Kit.node(skullG, hideH, g, "skull"); Kit.node(crestG, hornM, g, shadow = false); Kit.node(teethUpG, ivoryM, g, shadow = false); Kit.node(liningUpG, mouthM, g, shadow = false)
            Kit.node(jawG, hideH, jaw, "jaw"); Kit.node(teethLoG, ivoryM, jaw, shadow = false); Kit.node(liningLoG, mouthM, jaw, shadow = false)
            tongue = Kit.node(tongueG, tongueM, jaw, shadow = false).pos(V(0f, .0032f, .045f)).scale(V(1f, 1f, .05f))
            eyes = EYES.map { EyeNode(it, g) }
            for (i in 0 until neck.n) neck.c[i] = lerp(root, rest, i / (neck.n - 1f))
            neckDyn = DynMesh("neck$index", neck.build(V(0f, 0f, -1f), true), true); neckNode = Kit.node(neckDyn.mesh, hide, table, "neck$index")
            g.pos(pos).rot(q).scale(HS); show(false)
        }
        fun show(v: Boolean) { if (v && !on) { pos = if (index == 0) rest else root; vel = V.ZERO; grow = if (index == 0) 1f else .01f }; on = v; g.show(v); neckNode.show(v) }
    }
    private val heads = listOf(Head(0, -1f), Head(1, 1f))
    private var time = 0f; private var bodyT = 0f; private var eyeGlow = 0f; private var eyeGlowSet = -1f

    /** Where a head's mouth is, for anything that comes out of it. */
    fun headPos(i: Int) = heads[i.coerceIn(0, 1)].pos
    fun nearestHead(p: V) = heads.filter { it.on }.minByOrNull { it.pos.dist(p) }?.index ?: 0

    fun event(ev: GameEvent) {
        when (ev.name) {
            "rattle" -> if (tailSt == TailSt.REST) { tailSt = TailSt.RATTLE; tailT = 0f }
            "whoosh" -> { tailSt = TailSt.WHIP; tailT = 0f }
            "heave" -> { tailSt = TailSt.LAY; tailT = 0f; layFor = 3.2f }
            "lay" -> { bulges.add(.3f); if (tailSt == TailSt.LAY) layFor = max(layFor, tailT + .9f) } // one more on its way down her tail
            "flick" -> heads[nearestHead(ev.pos)].tongueT = .3f
            "snap", "finger" -> { val h = heads.filter { it.on && it.st == HeadState.BITE }.minByOrNull { it.pos.dist(ev.pos) }; if (h != null && !h.hit) { h.biteAt = ev.pos; if (ev.name == "snap") { h.hit = true; h.pos = ev.pos; h.vel = V.ZERO } } }
            "hgulp" -> heads[nearestHead(ev.pos)].bulge = 1f
        }
    }

    fun update(dt: Float, mom: MomView, eye: V, phase: Phase) {
        time += dt
        for (h in heads) { val hv = mom.heads.firstOrNull { it.index == h.index }; h.show(mom.visible && hv != null); if (hv != null && h.on) head(h, hv, dt, eye, mom, phase) }
        // her eyes glow red while she is looking at you
        val want = if (mom.heads.any { it.state == HeadState.WATCH || it.state == HeadState.BITE }) 1f else 0f; eyeGlow = lerp(eyeGlow, want, ease(dt, 5f))
        if (abs(eyeGlow - eyeGlowSet) > .02f) { eyeGlowSet = eyeGlow; val v = (eyeGlow * 255).toInt().coerceIn(1, 255); soft("eye glow") { eyeM.setEmissiveColor(rgb((v shl 16) or (v shl 8) or v)) } }
        // she breathes; laying, she heaves
        bodyT -= dt
        if (mom.heave > 0f && bodyT < 0f) { bodyT = .09f; val amp = .03f + .1f * sm(0f, .5f, mom.heave) * abs(sin(mom.heave * 9))
            for (i in 0 until 112) bodyTube.r[i] = bodyR[i] * (1 + amp * sin(mom.breathing * TAU - i * .07f) * sm(0f, 12f, i.toFloat())); bodyDyn.update(bodyTube.build(Y_AXIS), bodyNode) }
        bodyNode.scale(V(1f, 1 + .022f * sin(mom.breathing * TAU), 1f))
        tailUpd(dt, time)
    }

    private fun head(h: Head, hv: HeadView, dt: Float, eye: V, mom: MomView, phase: Phase) {
        if (hv.state != h.st) { h.st = hv.state; h.t = 0f; h.look0 = hv.lookAt; h.pos0 = h.pos; h.biteAt = null; h.hit = false; h.loom = 0f }
        h.t += dt; if (h.grow < 1f) h.grow = minOf(1f, h.grow + dt / 1.7f)
        val t = time; val u = h.t; val br = (mom.breathing + (if (h.side > 0) .5f else 0f)) % 1f; val ex = sm(.46f, .6f, br) * sm(1f, .8f, br); val sus = hv.suspicion
        var tp = h.rest; var lk = hv.lookAt; var k = 55f; var c = 10f; var jaw = 0f; var hood = 0f; var tongue = 0f; var roll = 0f; var qr = 6f; var lid3 = -1f; var snap = false; var spin = false
        when (hv.state) {
            HeadState.SLEEP -> { tp = h.rest.up(sin(br * TAU) * .003f); lk = V(h.rest.x + h.side * .5f, h.rest.y - .012f, h.rest.z + 1); roll = h.side * .42f; jaw = .04f * ex; k = 30f } // asleep her mouth is shut: no teeth on show
            HeadState.STIR -> { tp = V(h.rest.x, h.rest.y + .05f + sin(t * 31) * .003f, h.rest.z - .02f); lk = eye; lid3 = .9f; hood = .45f; jaw = .14f; roll = h.side * .18f; k = 70f } // the third eye opens first
            HeadState.WATCH -> { tp = V(h.up.x + sin(t * 1.25f + h.side) * .06f, h.up.y + sin(t * 2.1f + h.side * 2) * .012f, h.up.z); if (sus > .25f) tp = lerp(tp, hv.lookAt, .5f * sm(.25f, 1f, sus)) // she leans toward the hand she does not trust
                hood = 1f; jaw = .1f + .3f * sm(.4f, 1f, sus); qr = 9f; c = 9f }
            HeadState.SETTLE -> { val dazed = hv.eyesOpen > .26f && u > .4f // after the big burp she lies there with her tongue out
                tp = if (dazed) V(h.rest.x, h.rest.y, h.rest.z + .035f) else h.rest.up(.02f); lk = V(h.rest.x + h.side * .5f, h.rest.y, h.rest.z + 1); hood = .12f; roll = h.side * (if (dazed) 1.3f else .3f); k = 26f; c = 9f
                if (dazed) { jaw = .4f; tongue = 1f; spin = true } }
            HeadState.YAWN -> { // a yawn, a roar, or the burp in her face: the rules call them all this; how wide her eyes are says which
                if (hv.eyesOpen > .7f) { val blown = hv.lookAt.y > h.pos.y + .2f && phase == Phase.BOSS
                    if (blown) { tp = V(h.up.x + h.side * .1f + sin(t * 29 + h.side) * .014f, h.up.y + .05f + sin(t * 37) * .012f, h.up.z - .2f); jaw = .75f; tongue = 1f; k = 80f; qr = 12f }
                    else { tp = V(h.up.x + sin(t * 43) * .004f, h.up.y + .03f, h.up.z + .08f); lk = eye; jaw = .92f + sin(t * 50) * .06f; k = 90f; qr = 10f }
                    hood = 1f }
                else { tp = V(h.rest.x, h.rest.y + .07f * sm(0f, .6f, u) * sm(2.6f, 1.8f, u) + .012f, h.rest.z + .02f); jaw = sm(.1f, .9f, u) * sm(2.3f, 1.5f, u); lid3 = .3f * sm(1f, .5f, u); tongue = sm(.4f, .9f, u) * sm(1.9f, 1.3f, u)
                    hood = .6f * sm(2.4f, 1.2f, u); roll = h.side * .3f * sm(1.6f, 2.4f, u); k = 24f; c = 8f; qr = 3f } }
            HeadState.RISE -> { // the intro: she comes up out of the dark and looks at you. In the finale: both heads come for your face
                if (phase == Phase.BOSS) { h.loom = minOf(1f, h.loom + dt / 6.5f); val d = lerp(.72f, .3f, sm(0f, 1f, h.loom)); val dir = (V(0f, .06f, -.14f) - eye).norm()
                    tp = eye + dir * d + V(h.side * lerp(.035f, .09f, sm(.1f, .5f, d)), lerp(-.01f, .06f, sm(.1f, .5f, d)), 0f); lk = eye; hood = 1f; lid3 = 1f; jaw = lerp(.04f, .7f, h.loom) + .04f * sin(t * 4 + h.side * 2); k = 22f; c = 7.5f; qr = 5f
                    if ((t * .9f + h.side) % 1f < .25f) tongue = 1f }
                else { tp = V(h.up.x, h.up.y + .02f + sin(t * 1.3f) * .004f, h.up.z - .04f); lk = eye; lid3 = sm(.5f, 1.1f, u); hood = sm(.9f, 2.2f, u); jaw = .04f + .08f * sm(2.2f, 2.6f, u) * sm(3.2f, 2.7f, u); k = 16f; c = 7f; qr = 3f
                    if (u > 2.4f && u < 2.75f) { tongue = 1f; jaw = max(jaw, .2f) } } }
            HeadState.LAY -> { tp = V(h.side * .1f, .22f, -.36f); lk = tailEnd; hood = .5f; jaw = .06f; k = 30f; c = 9f; qr = 4f }
            HeadState.BITE -> { // she draws back, comes, shuts her jaws on it and shakes; then head back, and down it goes
                // where she is going: the rules ease her gaze toward the finger, so the finger is where that gaze is heading
                val target = h.biteAt ?: run { val e = exp(-8f * u); if (u > .04f) (hv.lookAt - h.look0 * e) * (1 / (1 - e)) else hv.lookAt }
                hood = 1f; qr = 30f; lk = target
                if (u < .13f && !h.hit) { tp = (h.pos0 + (h.pos0 - target).norm() * .055f).up(.02f); jaw = 1f; k = 170f; c = 18f }
                else if (u < .235f && !h.hit) { snap = true; jaw = 1f; h.pos = lerp(h.pos0, target, sm(.13f, .225f, u)); h.vel = V.ZERO }
                else if (u < .56f) { jaw = 0f; tp = V(target.x + sin((u - .23f) * 75) * .016f * sm(.6f, .25f, u), target.y + .012f, target.z); k = 220f; c = 22f }
                else { val v = u - .56f; tp = V(h.up.x, h.up.y + .02f, h.up.z - .04f); lk = if (v > .7f && v < 1.5f) tp + V(h.side * .1f, .9f, .45f) else eye; hood = .8f; qr = 8f
                    jaw = if (v < .75f) max(0f, sin(v * 14.3f - .4f)) * .5f else if (v > 1.75f && v < 2.2f) .6f else .06f } }
        }
        if (h.tongueT > 0) { h.tongueT -= dt; tongue = 1f; jaw = max(jaw, .2f) }
        if (!snap) { val n = kotlin.math.ceil(dt / .012f).toInt().coerceAtLeast(1); val hstep = dt / n; repeat(n) { h.vel = (h.vel + (tp - h.pos) * (k * hstep)) * exp(-c * hstep); h.pos += h.vel * hstep } }
        var want = Q.look(lk - h.pos); if (roll != 0f) want *= Q.axis(Z_AXIS, roll); h.q = Q.slerp(h.q, want, ease(dt, qr))
        h.g.pos(h.pos).rot(h.q).scale(HS * lerp(.22f, 1f, sm(0f, 1f, h.grow)))
        h.jawA = lerp(h.jawA, jaw * .8f, ease(dt, 24f)); h.jaw.rot(Q.axis(X_AXIS, h.jawA))
        h.tongueK = lerp(h.tongueK, max(.05f, tongue * (if (spin) 1f else .72f + .28f * sin(t * 27))), ease(dt, 30f)); val tk = sm(.3f, .9f, h.tongueK)
        h.tongue.scale(V(1f, 1f, h.tongueK)).rot(Q.euler((.05f + sin(t * 52) * .15f) * tk, sin(t * 19 + h.side) * .16f * tk, 0f)); h.tongue.show(h.tongueK > .08f)
        h.hood = lerp(h.hood, hood, ease(dt, 9f))
        h.blink -= dt; if (h.blink < 0) h.blink = 1.8f + 2.7f * abs(sin(t * 7.7f + h.side)); val blink = if (h.blink < .11f && hv.state == HeadState.WATCH) 0f else 1f
        val qi = h.q.inv()
        for (e in h.eyes) {
            val lid = if (e.e.third && lid3 >= 0) max(lid3, hv.eyesOpen) else hv.eyesOpen
            e.open = lerp(e.open, lid * blink, ease(dt, 22f)); e.lid.rot(Q.axis(X_AXIS, lerp(.37f, -1.15f, e.open)))
            var d = if (spin) V(cos(t * 7 + (if (e.e.third) 2 else 0)) * .5f, sin(t * 7 + (if (e.e.third) 2 else 0)) * .5f, .8f)
                else e.socketQ.inv().rot(qi.rot(((if (e.e.third) eye else lk) - (h.pos + h.q.rot(e.e.p * HS))))).norm(Z_AXIS) // the third eye is always on you
            if (!spin && d.z < .9f) { val f = .44f / max(1e-5f, sqrt(d.x * d.x + d.y * d.y)); d = V(d.x * f, d.y * f, .9f) }
            e.q = Q.slerp(e.q, Q.fromTo(Z_AXIS, d.norm(Z_AXIS)), ease(dt, 18f)); e.ball.rot(e.q)
        }
        // the neck: from the heap to the back of her skull, the middle of it a beat behind both ends
        val fw = h.q.rot(Z_AXIS); val p3 = h.pos - fw * (.012f * HS); val len = h.root.dist(p3); val nk = h.neck; val n = nk.n
        h.p1 = lerp(h.p1, h.root + h.rootDir * (len * .42f), ease(dt, 7f)); h.p2 = lerp(h.p2, p3 - fw * (len * .36f), ease(dt, 11f)); if (h.bulge > -.3f) h.bulge -= dt * 1.7f
        for (i in 0 until n) { val uu = i / (n - 1f); val v = 1 - uu
            var p = h.root * (v * v * v) + h.p1 * (3 * v * v * uu) + h.p2 * (3 * v * uu * uu) + p3 * (uu * uu * uu)
            val r = lerp(.043f, .031f, uu) * (1 + .04f * sin(br * TAU - uu * 3)) + .016f * exp(-(((uu - h.bulge) / .12f).pow(2)))
            p = V(p.x + sin(uu * 6 - t * 2.6f + h.side) * .007f * h.hood * sin(uu * PI), max(p.y, r * .85f), p.z)
            nk.c[i] = p; nk.r[i] = r * lerp(.4f, 1f, sm(0f, 1f, h.grow)); nk.w[i] = 1 + h.hood * .95f * exp(-(((uu - .8f) / .13f).pow(2))) }
        h.neckDyn.update(nk.build(V(0f, 0f, -1f), true), h.neckNode)
    }
}
