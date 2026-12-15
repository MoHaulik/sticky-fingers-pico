package com.nxtwebxr.stickyfingers.scene

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.nxtwebxr.stickyfingers.game.CFG
import com.nxtwebxr.stickyfingers.game.Cage
import com.nxtwebxr.stickyfingers.game.floorY
import com.nxtwebxr.stickyfingers.gfx.*
import com.pico.spatial.core.ecs.resource.Material
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * The nest: three hundred twigs woven round a bowl, a mat of dry grass and down for the eggs to lie on, what is left of the hens,
 * the tape across the table (your side of it is safe) and, over the second nest, the rib cage of the cow.
 * The twigs are the scanned dry branches of the original (assets/twigs.glb, Poly Haven, CC0): each is straightened, cut to
 * length and laid exactly as game.js lays them, then all of them are welded into a few meshes so the whole nest is three draw calls.
 */
class NestView(ctx: Context, table: Node) {
    private val nest = Kit.group(table, "nest").pos(CFG.NEST)
    private val look = Kit.group(nest, "nestLook")
    private val cage = Kit.group(table, "cage")
    private var slide = 0f; private var cageK = 0f

    init {
        val rnd = Rnd(1904)
        // where every twig goes: [L, r, x, y, z, rx, ry, rz]
        val tw = ArrayList<FloatArray>()
        for (i in 0 until 300) { val a = rnd.f(0f, TAU); val rr = rnd.f(.098f, .168f); val hmax = max(.006f, .064f * (1 - ((rr - .132f) / .04f).let { it * it }))
            tw.add(floatArrayOf(rnd.f(.07f, .16f), rnd.f(.0028f, .0055f), cos(a) * rr, rnd.f(.004f, hmax), sin(a) * rr, 0f, -(a + PI / 2) + rnd.f(-.45f, .45f), PI / 2 + rnd.f(-.22f, .22f))) }
        for (i in 0 until 26) { val a = rnd.f(0f, TAU); val rr = rnd.f(.14f, .178f) // the ones that stick out
            tw.add(floatArrayOf(rnd.f(.09f, .17f), rnd.f(.003f, .005f), cos(a) * rr, rnd.f(.02f, .05f), sin(a) * rr, 0f, -(a + PI / 2) + rnd.f(-1f, 1f), PI / 2 + rnd.f(-.6f, .6f))) }
        for (f in listOf(floatArrayOf(-.26f, .12f, .4f), floatArrayOf(.24f, .13f, -1.1f), floatArrayOf(-.31f, -.02f, 1.9f), floatArrayOf(.3f, .02f, .2f), floatArrayOf(-.2f, .2f, -.3f), floatArrayOf(.05f, .22f, 1.2f), floatArrayOf(.33f, -.3f, .7f))) // and the ones that fell off
            tw.add(floatArrayOf(rnd.f(.08f, .13f), .004f, f[0], .004f, f[1], 0f, f[2], PI / 2))

        var twigMat: Material = Kit.pbr(0x8a7458, rough = 1f)
        val scans = ArrayList<Geo>()
        try {
            val glb = Glb(ctx.assets.open("twigs.glb").use { it.readBytes() })
            for (m in glb.meshes) { val g = m.geo; val b = g.bounds(); val c = b.center; val h = b.halfExtent // straighten: centre it, lay its long side along y, make it one unit long
                g.translate(-c.x, -c.y, -c.z)
                val len = if (h.x > h.y && h.x > h.z) { g.rotZ(PI / 2); h.x * 2 } else if (h.y > h.z) h.y * 2 else { g.rotX(PI / 2); h.z * 2 }
                g.scale(1 / len, 1 / len, 1 / len); scans.add(g) }
            val base = glb.baseColor
            if (base != null) twigMat = Kit.pbr(0xb8a48c, rough = 1f, map = Kit.texture(base, "twig"), normalMap = glb.normal?.let { Kit.texture(it, "twigN", true) }, roughMap = glb.orm?.let { Kit.texture(green(it), "twigR", true) }, doubleSided = true) // the scan is a pale dry branch. Hers have been sat on
        } catch (e: Throwable) { Log.w(TAG, "twigs.glb could not be read; weaving the nest from drawn twigs", e) }

        if (scans.isNotEmpty()) {
            var chunk = Geo(); var n = 0
            fun flush() { if (chunk.count > 0) Kit.node(chunk.mesh("twigs${n++}", true), twigMat, look, "twigs"); chunk = Geo() }
            tw.forEachIndexed { i, t -> if (i < 300 && i % 3 == 2) return@forEachIndexed
                val w = t[0] * rnd.f(.5f, .75f); val g = scans[i % scans.size].copy().xf(V(t[2], t[3], t[4]), Q.euler(t[5], t[6], t[7]), V(w, t[0] * 1.15f, w))
                if (chunk.count + g.count > 60000) flush(); chunk.add(g) }
            flush()
        } else { // no scan: bent, tapered twigs, as the original draws until the scan arrives
            val gs = tw.map { t -> val l = t[0]; val r = t[1]; val b1 = rnd.f(-.18f, .18f) * l; val b2 = rnd.f(-.1f, .1f) * l
                Geo.tube(List(4) { k -> val u = k / 3f; V(b1 * u * u, (u - .5f) * l, b2 * sin(u * PI)) }, { u -> lerp(r, r * .55f, u) }, 5).xf(V(t[2], t[3], t[4]), Q.euler(t[5], t[6], t[7])) }
            Kit.node(Geo.merge(gs).mesh("twigs"), twigMat, look, "twigs")
        }

        Kit.node(Geo.disc(.124f, 40, 6) { r -> floorY(r) }.mesh("nestFloor"), Kit.pbr(rough = 1f, map = Kit.texture(Tex.nestFloor(), "nestFloor")), look, "nestFloor")

        // a hen's leg bone: flared, knuckled ends, not a cartoon dog bone. Wishbones (nobody got a wish). A hen's skull
        val boneProfile = listOf(.0001f to -.5f, .8f to -.495f, 1.35f to -.46f, 1.5f to -.41f, 1.05f to -.33f, .62f to -.2f, .52f to 0f, .58f to .2f, .95f to .34f, 1.4f to .43f, 1.2f to .48f, .6f to .5f, .0001f to .5f)
        fun bone(l: Float, r: Float) = Geo.lathe(boneProfile.map { (a, b) -> a * r to b * l }, 10).scale(1f, 1f, .78f)
        val bs = ArrayList<Geo>()
        for (b in listOf(floatArrayOf(.11f, .058f, .1f, .4f, .05f), floatArrayOf(-.13f, .05f, .06f, 2f, .042f), floatArrayOf(.02f, .062f, -.15f, 1.1f, .055f), floatArrayOf(-.33f, .005f, .1f, .3f, .05f), floatArrayOf(.36f, .005f, -.12f, 1.7f, .046f), floatArrayOf(.21f, .005f, .21f, 2.6f, .04f), floatArrayOf(-.1f, .004f, .23f, .9f, .036f)))
            bs.add(bone(b[4], .0034f).moved(b[0], b[1], b[2], 0f, b[3], PI / 2 + rnd.f(-.15f, .15f)))
        fun wishbone(r: Float, t: Float, arc: Float) = Geo.tube(List(15) { val a = it / 14f * arc; V(cos(a) * r, sin(a) * r, 0f) }, { t }, 5)
        bs.add(wishbone(.017f, .0019f, PI * 1.15f).moved(-.02f, .062f, .15f, -PI / 2 + .2f, 0f, 2.4f)); bs.add(wishbone(.016f, .0018f, PI * 1.1f).moved(.29f, .004f, .12f, -PI / 2, 0f, .8f))
        bs.add(Geo.sphere(.012f, 12, 8).moved(-.3f, .01f, .18f, 0f, .5f, 0f, 1f, .85f, 1.25f)); bs.add(Geo.cyl(0f, .0052f, .016f, 6).moved(-.289f, .008f, .199f, PI / 2 + .25f, .5f, 0f))
        val boneTex = Kit.texture(Tex.bone(), "bone")
        Kit.node(Geo.merge(bs).mesh("bones"), Kit.pbr(0xd8ccb0, rough = .62f, map = boneTex, repeat = true), look, "bones")

        // cloth tape across the table: your side of it is safe
        Kit.node(Geo.quad(.66f, .0206f).mesh("tape"), Kit.pbr(rough = .85f, map = Kit.texture(Tex.tape(), "tape")), table, "tape", shadow = false).pos(V(0f, .0012f, CFG.LINE + .0103f))

        // the cow from the shadow story, what is left of it: a spine over the nest, ribs down to the table on both sides, one of them snapped
        val cg = ArrayList<Geo>(); val spineY = .21f
        val vert = listOf(.0001f to -.011f, .012f to -.011f, .014f to -.007f, .008f to -.004f, .008f to .004f, .014f to .007f, .012f to .011f, .0001f to .011f)
        for (k in 0 until 13) { val x = -.27f + k * .045f; val y = spineY + sin(k / 12f * PI) * .015f
            cg.add(Geo.lathe(vert, 12).moved(x, y, CFG.NZ, 0f, 0f, PI / 2)); cg.add(Geo.cyl(0f, .006f, .034f, 5).moved(x, y + .03f, CFG.NZ, 0f, 0f, .3f)) }
        for (rib in Cage.ribs) { val pts = rib.filterIndexed { i, _ -> i % 3 == 0 }; cg.add(Geo.tube(pts, { .0056f }, 7)); cg.add(Geo.sphere(.009f, 8, 6).translate(rib[0].x, rib[0].y, rib[0].z)) }
        Kit.node(Geo.merge(cg).mesh("cage"), Kit.pbr(0xcbbb94, rough = .66f, map = boneTex, repeat = true), cage, "cage"); cage.show(false)
    }

    /** the scan keeps roughness in the green channel; make a plain grey map of it so any sampler reads it right */
    private fun green(src: Bitmap): Bitmap { val w = src.width; val h = src.height; val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) { val g = px[i] shr 8 and 255; px[i] = Color.rgb(g, g, g) }; val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); b.setPixels(px, 0, w, 0, 0, w, h); return b }

    /** Between nests her tail drags the old set into the dark and the new one comes out of it. */
    fun update(dt: Float, nestVisible: Boolean, cageUp: Boolean) {
        slide = lerp(slide, if (nestVisible) 0f else 1f, ease(dt, 2.2f)); look.show(slide < .97f); if (abs(slide) > .001f || look.shown) look.pos(V(0f, 0f, -.55f * slide))
        cageK = lerp(cageK, if (cageUp) 1f else 0f, ease(dt, 2.2f)); cage.show(cageK > .03f); cageShake = max(0f, cageShake - dt); cage.pos(V(if (cageShake > .14f) .004f else if (cageShake > .07f) -.003f else 0f, 0f, -.55f * (1 - cageK)))
    }
    /** a rib was touched: the whole cage clacks */
    fun clack() { cageShake = .21f }
    private var cageShake = 0f
}
