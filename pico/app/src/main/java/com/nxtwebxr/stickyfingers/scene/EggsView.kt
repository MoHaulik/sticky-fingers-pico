package com.nxtwebxr.stickyfingers.scene

import com.nxtwebxr.stickyfingers.game.EggKind
import com.nxtwebxr.stickyfingers.game.EggState
import com.nxtwebxr.stickyfingers.game.EggView
import com.nxtwebxr.stickyfingers.gfx.*
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/*
 * Eggs. One shape (the profile of game.js eggG, turned on a lathe), five shells painted in Tex.egg.
 * Where each egg is, who holds it and how hard a warm one shakes comes from the rules every frame.
 */
class EggsView(private val table: Node) {
    private val eggG: MeshResource = Geo.lathe(List(17) { i -> val a = i / 16f * PI; max(.0001f, sin(a) * .0188f * (1 + .17f * cos(a))) to -cos(a) * .0245f }, 22).mesh("egg")
    private val mats: Map<EggKind, PhysicallyBasedMaterial> = EggKind.entries.associateWith { k -> val m = Tex.egg(k)
        Kit.pbr(rough = m.roughness, metal = m.metallic, map = Kit.texture(m.color, "egg$k"), roughMap = m.rough?.let { Kit.texture(it, "eggR$k", true) }, emissive = m.emissiveHex, emissiveMap = m.emissive?.let { Kit.texture(it, "eggE$k") }) }
    private class Slot(val node: Node, val q: Q, val phase: Float, val kind: EggKind) { var seen = false }
    private val slots = HashMap<Int, Slot>()
    private val flies = List(8) { Kit.node(flyG, flyM, table, shadow = false).also { it.show(false) } }
    private var time = 0f; private var pulseT = 0f

    fun update(dt: Float, eggs: List<EggView>) {
        time += dt
        for (s in slots.values) s.seen = false
        var fi = 0
        for (e in eggs) {
            val gone = e.state == EggState.EATEN || e.state == EggState.SPLAT || e.state == EggState.HATCHED || e.state == EggState.IN_MOUTH || e.born <= .001f
            slots[e.id]?.let { if (it.kind != e.kind) { drop(it); slots.remove(e.id) } } // a new game hands the numbers out again
            val s = slots.getOrPut(e.id) { val r = Rnd(e.id * 7919L + 13); Slot(Kit.node(eggG, mats.getValue(e.kind), table, "egg${e.id}"), Q.euler(r.f(-.3f, .3f), r.f(0f, TAU), r.f(-.3f, .3f)), r.f(0f, TAU), e.kind) }
            s.seen = true; s.node.show(!gone); if (gone) continue
            val big = if (e.kind == EggKind.BIG) 2.7f else 1f
            // out of the end of her tail: squeezed, then over into its place
            val k = clamp(e.born, 0f, 1f); val sq = if (k < .55f) sin(k * 38) * .035f * (1 - sm(0f, .55f, k)) else 0f; val sz = if (k < 1f) .5f + sm(0f, .55f, k) * .5f else 1f
            s.node.pos(e.pos).scale(V((sz + sq) * big, (sz - sq) * big, (sz + sq) * big))
            // a warmed hatcher is in a hurry; before that something only turns over inside now and then
            val wob = when { e.wobble > .1f -> sin(time * 34) * (.08f + .3f * e.wobble); e.kind == EggKind.HATCHER -> sin(time * 2.3f + s.phase) * .05f + (if (sin(time * .9f + s.phase * 2) > .93f) sin(time * 40) * .12f else 0f); else -> 0f }
            val spin = if (e.kind == EggKind.BIG) Q.axis(Y_AXIS, time * .2f) else Q.ID
            s.node.rot(spin * s.q * Q.axis(Z_AXIS, wob))
            if (e.kind == EggKind.ROTTEN && e.state != EggState.FLYING) for (j in 0 until 2) if (fi < flies.size) { val a = time * (5 + j * 2.3f) + s.phase * 3 + j * 2
                flies[fi].show(true).pos(V(e.pos.x + cos(a) * .03f, e.pos.y + .02f + sin(a * 1.7f) * .012f, e.pos.z + sin(a) * .03f)); fi++ }
        }
        while (fi < flies.size) flies[fi++].show(false)
        val it = slots.entries.iterator(); while (it.hasNext()) { val en = it.next(); if (!en.value.seen) { drop(en.value); it.remove() } }
        // the veins on a bad egg glow, and the glow has a pulse
        pulseT -= dt; if (pulseT < 0) { pulseT = .07f
            pulse(EggKind.ROTTEN, .45f + .55f * max(0f, sin(time * 3.4f)).pow(3)); pulse(EggKind.HATCHER, .3f + .3f * max(0f, sin(time * 4.6f)).pow(2)); pulse(EggKind.BIG, .4f + .25f * sin(time * 1.7f)) }
    }
    private fun drop(s: Slot) { s.node.show(false); soft("drop egg") { s.node.e.removeFromParent(); s.node.e.destroy() } }
    private fun pulse(k: EggKind, v: Float) { val g = (clamp(v, 0f, 1f) * 255).toInt(); val hex = if (k == EggKind.HATCHER) ((g shl 16) or ((g * 138 / 255) shl 8) or (g * 68 / 255)) else ((g shl 16) or (g shl 8) or g); soft("egg glow") { mats.getValue(k).setEmissiveColor(rgb(hex)) } }

    private companion object {
        val flyG: MeshResource by lazy { Geo.sphere(.0017f, 6, 4).mesh("fly") }
        val flyM by lazy { Kit.pbr(0x050505, rough = .4f) }
    }
}
